package com.example.tracking

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ActiveSessionEntity
import com.example.data.local.TrackPointEntity
import com.example.data.repository.PaceForgeRepository
import com.example.domain.AutoPauseStateMachine
import com.example.domain.Formatters
import com.example.domain.GeoMath
import com.example.domain.GpsSignalQuality
import com.example.domain.SportType
import com.example.domain.TrackPoint
import com.example.domain.UnitSystem
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class TrackingForegroundService : Service(), TextToSpeech.OnInitListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var repository: PaceForgeRepository
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeLock: PowerManager.WakeLock? = null

    private var timerJob: Job? = null
    private var autoPauseMachine: AutoPauseStateMachine? = null
    private var locationCallback: LocationCallback? = null

    private var activeUserId: String = ""
    private var activeActivityId: String = ""
    private var activeSportType: SportType = SportType.RUNNING
    private var startTimeMs: Long = 0L
    private var movingDurationMs: Long = 0L
    private var lastTickMs: Long = 0L
    private var isManuallyPaused: Boolean = false
    private var autoPauseEnabled: Boolean = true
    private var audioCuesEnabled: Boolean = true
    private var unitSystem: UnitSystem = UnitSystem.METRIC
    private var userWeightKg: Double = 70.0

    private val points = mutableListOf<TrackPoint>()
    private var distanceMeters: Double = 0.0
    private var maxSpeedMps: Double = 0.0
    private var smoothedAltitude: Double? = null
    private var elevationGainMeters: Double = 0.0
    private var hasReliableElevation: Boolean = false
    private var lastAnnouncedSplitIndex: Int = 0
    private var checkpointCounter: Int = 0

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        repository = PaceForgeRepository(applicationContext)
        tts = TextToSpeech(applicationContext, this)
        createNotificationChannel()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale.US)
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val userId = intent.getStringExtra(EXTRA_USER_ID).orEmpty()
                val sport = SportType.fromRaw(intent.getStringExtra(EXTRA_SPORT_TYPE))
                val resumeExisting = intent.getBooleanExtra(EXTRA_RESUME_RECOVERY, false)
                if (userId.isNotBlank()) {
                    startTracking(userId, sport, resumeExisting)
                }
            }
            ACTION_PAUSE -> {
                isManuallyPaused = true
                autoPauseMachine?.reset()
                TrackingStateHolder.update { it.copy(isManuallyPaused = true, isAutoPaused = false) }
                persistCheckpoint()
                updateNotification()
            }
            ACTION_RESUME -> {
                isManuallyPaused = false
                lastTickMs = System.currentTimeMillis()
                TrackingStateHolder.update { it.copy(isManuallyPaused = false, isAutoPaused = false) }
                persistCheckpoint()
                updateNotification()
            }
            ACTION_STOP -> {
                stopTrackingService(clearCheckpoint = false)
            }
        }
        return START_STICKY
    }

    private fun startTracking(userId: String, sport: SportType, resumeExisting: Boolean) {
        activeUserId = userId
        activeSportType = sport

        val notification = buildNotification("Initializing GPS…", "00:00 • 0.00 km")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        serviceScope.launch {
            val profile = repository.ensureInitialProfile(userId)
            val settings = repository.appSettings.first()
            unitSystem = profile.unitSystem
            userWeightKg = profile.weightKg
            autoPauseEnabled = profile.autoPauseEnabled
            audioCuesEnabled = settings.audioCuesEnabled

            val calibration = repository.getAutoPauseCalibration(userId, sport)
            TrackingStateHolder.updateCalibration(calibration)
            autoPauseMachine = AutoPauseStateMachine(thresholdMps = calibration.thresholdMps)

            if (resumeExisting) {
                val recovered = repository.getActiveSession(userId)
                if (recovered != null) {
                    activeActivityId = recovered.activityId
                    activeSportType = SportType.fromRaw(recovered.sportType)
                    startTimeMs = recovered.startTimeMs
                    movingDurationMs = recovered.movingDurationMs
                    distanceMeters = recovered.distanceMeters
                    maxSpeedMps = recovered.maxSpeedMps
                    elevationGainMeters = recovered.elevationGainMeters
                    hasReliableElevation = recovered.hasReliableElevation
                    isManuallyPaused = recovered.isManuallyPaused
                    lastAnnouncedSplitIndex = recovered.lastAnnouncedSplitIndex

                    val savedPoints = repository.getTrackPointsForActivity(userId, activeActivityId).map {
                        TrackPoint(
                            latitude = it.latitude,
                            longitude = it.longitude,
                            altitudeMeters = it.altitudeMeters,
                            speedMps = it.speedMps,
                            accuracyMeters = it.accuracyMeters,
                            timestampMs = it.timestampMs,
                            isPausedPoint = it.isPausedPoint
                        )
                    }
                    points.clear()
                    points.addAll(savedPoints)
                    smoothedAltitude = points.lastOrNull { it.altitudeMeters != null }?.altitudeMeters
                } else {
                    initializeFreshSession(sport)
                }
            } else {
                initializeFreshSession(sport)
            }

            if (settings.screenWakeLockEnabled) {
                acquireWakeLock()
            }

            lastTickMs = System.currentTimeMillis()
            publishState()
            persistCheckpoint()
            startLocationUpdates()
            startTimerLoop()
        }
    }

    private fun initializeFreshSession(sport: SportType) {
        activeActivityId = UUID.randomUUID().toString()
        startTimeMs = System.currentTimeMillis()
        movingDurationMs = 0L
        distanceMeters = 0.0
        maxSpeedMps = 0.0
        elevationGainMeters = 0.0
        hasReliableElevation = false
        smoothedAltitude = null
        isManuallyPaused = false
        lastAnnouncedSplitIndex = 0
        points.clear()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
            .setMinUpdateIntervalMillis(1000L)
            .setMinUpdateDistanceMeters(1.5f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (location in result.locations) {
                    handleNewLocation(location)
                }
            }
        }
        locationCallback = callback
        try {
            fusedLocationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (se: SecurityException) {
            Log.e(TAG, "Location permission missing while starting updates", se)
            TrackingStateHolder.update { it.copy(gpsQuality = GpsSignalQuality.SEARCHING) }
        }
    }

    private fun handleNewLocation(location: Location) {
        val nowMs = System.currentTimeMillis()
        val accuracy = if (location.hasAccuracy()) location.accuracy else 50f
        val quality = when {
            accuracy <= 10f -> GpsSignalQuality.STRONG
            accuracy <= 25f -> GpsSignalQuality.FAIR
            else -> GpsSignalQuality.POOR
        }

        // Reject wildly inaccurate GPS jumps
        if (accuracy > 40f) {
            TrackingStateHolder.update { it.copy(gpsAccuracyMeters = accuracy, gpsQuality = quality) }
            return
        }

        val lastPoint = points.lastOrNull()
        val segDistance = if (lastPoint != null) {
            GeoMath.haversineMeters(
                lastPoint.latitude, lastPoint.longitude,
                location.latitude, location.longitude
            )
        } else 0.0

        val dtSec = if (lastPoint != null) {
            ((nowMs - lastPoint.timestampMs).coerceAtLeast(500L)) / 1000.0
        } else 1.0

        val rawSpeedMps = if (location.hasSpeed() && location.speed >= 0f) {
            location.speed.toDouble()
        } else if (lastPoint != null) {
            segDistance / dtSec
        } else 0.0

        // Reject impossible GPS teleport spikes
        val maxPlausibleMps = if (activeSportType == SportType.CYCLING) 42.0 else 15.0
        if (lastPoint != null && segDistance > 8.0 && (segDistance / dtSec) > maxPlausibleMps) {
            return
        }

        val autoPaused = if (!isManuallyPaused) {
            autoPauseMachine?.evaluate(rawSpeedMps, nowMs, autoPauseEnabled) ?: false
        } else false

        val isPausedNow = isManuallyPaused || autoPaused

        val reliableAlt = if (location.hasAltitude()) {
            val vertOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                !location.hasVerticalAccuracy() ||
                location.verticalAccuracyMeters <= 25f
            if (vertOk) location.altitude else null
        } else null

        if (!isPausedNow && lastPoint != null && segDistance >= 1.2) {
            distanceMeters += segDistance
            if (rawSpeedMps > maxSpeedMps && rawSpeedMps <= maxPlausibleMps) {
                maxSpeedMps = rawSpeedMps
            }
            if (reliableAlt != null) {
                val prevAlt = smoothedAltitude
                if (prevAlt == null) {
                    smoothedAltitude = reliableAlt
                } else {
                    val delta = reliableAlt - prevAlt
                    if (delta > 2.2 && delta < 35.0) {
                        elevationGainMeters += delta
                        smoothedAltitude = reliableAlt
                        hasReliableElevation = true
                    } else if (delta < -2.2 && delta > -35.0) {
                        smoothedAltitude = reliableAlt
                        hasReliableElevation = true
                    }
                }
            }
        }

        val newPoint = TrackPoint(
            latitude = location.latitude,
            longitude = location.longitude,
            altitudeMeters = reliableAlt,
            speedMps = rawSpeedMps,
            accuracyMeters = accuracy,
            timestampMs = nowMs,
            isPausedPoint = isPausedNow
        )

        if (lastPoint == null || segDistance >= 1.5 || (nowMs - lastPoint.timestampMs) >= 4000L) {
            val seqIdx = points.size
            points.add(newPoint)
            serviceScope.launch {
                repository.insertTrackPoint(
                    TrackPointEntity(
                        activityId = activeActivityId,
                        userId = activeUserId,
                        sequenceIndex = seqIdx,
                        latitude = newPoint.latitude,
                        longitude = newPoint.longitude,
                        altitudeMeters = newPoint.altitudeMeters,
                        speedMps = newPoint.speedMps,
                        accuracyMeters = newPoint.accuracyMeters,
                        timestampMs = newPoint.timestampMs,
                        isPausedPoint = newPoint.isPausedPoint
                    )
                )
            }
            checkSplitAnnouncement()
        }

        TrackingStateHolder.update {
            it.copy(
                currentLocation = newPoint,
                currentSpeedMps = if (isPausedNow) 0.0 else rawSpeedMps,
                gpsAccuracyMeters = accuracy,
                gpsQuality = quality,
                isAutoPaused = autoPaused
            )
        }
        publishState()
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val dt = (now - lastTickMs).coerceIn(0L, 5000L)
                lastTickMs = now

                val stateNow = TrackingStateHolder.state.value
                if (!stateNow.isPaused) {
                    movingDurationMs += dt
                }
                publishState()
                checkpointCounter++
                if (checkpointCounter % 4 == 0) {
                    persistCheckpoint()
                    updateNotification()
                }
            }
        }
    }

    private fun checkSplitAnnouncement() {
        if (!audioCuesEnabled || !ttsReady) return
        val splitUnitMeters = if (unitSystem == UnitSystem.METRIC) 1000.0 else 1609.344
        val completedSplits = (distanceMeters / splitUnitMeters).toInt()
        if (completedSplits > lastAnnouncedSplitIndex) {
            lastAnnouncedSplitIndex = completedSplits
            val splits = GeoMath.computeSplits(points, splitUnitMeters)
            val latest = splits.lastOrNull()
            val unitWord = if (unitSystem == UnitSystem.METRIC) "kilometers" else "miles"
            val ratePhrase = if (latest != null) {
                if (activeSportType == SportType.CYCLING) {
                    "Split speed ${Formatters.formatSpeed(latest.avgSpeedMps, unitSystem)}"
                } else {
                    "Split pace ${Formatters.formatPace(latest.avgSpeedMps, unitSystem)}"
                }
            } else ""
            val announcement = "$completedSplits $unitWord completed. $ratePhrase"
            tts?.speak(announcement, TextToSpeech.QUEUE_ADD, null, "split_$completedSplits")
        }
    }

    private fun publishState() {
        val now = System.currentTimeMillis()
        val elapsed = (now - startTimeMs).coerceAtLeast(0L)
        val avgSpeed = if (movingDurationMs > 1000L) {
            distanceMeters / (movingDurationMs / 1000.0)
        } else 0.0
        val calories = GeoMath.estimateCalories(activeSportType, movingDurationMs, avgSpeed, userWeightKg)
        val splitUnitMeters = if (unitSystem == UnitSystem.METRIC) 1000.0 else 1609.344
        val splits = GeoMath.computeSplits(points, splitUnitMeters)

        TrackingStateHolder.update {
            it.copy(
                activityId = activeActivityId,
                sportType = activeSportType,
                isRecording = true,
                hasRecoverableSession = false,
                isManuallyPaused = isManuallyPaused,
                isAutoPaused = !isManuallyPaused && (autoPauseMachine?.isAutoPaused == true),
                distanceMeters = distanceMeters,
                elapsedDurationMs = elapsed,
                movingDurationMs = movingDurationMs,
                avgSpeedMps = avgSpeed,
                maxSpeedMps = maxSpeedMps,
                elevationGainMeters = if (hasReliableElevation) elevationGainMeters else null,
                estimatedCalories = calories,
                trackPoints = points.toList(),
                splits = splits
            )
        }
    }

    private fun persistCheckpoint() {
        if (activeUserId.isBlank() || activeActivityId.isBlank()) return
        serviceScope.launch {
            repository.upsertActiveSession(
                ActiveSessionEntity(
                    userId = activeUserId,
                    activityId = activeActivityId,
                    sportType = activeSportType.name,
                    startTimeMs = startTimeMs,
                    movingDurationMs = movingDurationMs,
                    lastTickMs = System.currentTimeMillis(),
                    distanceMeters = distanceMeters,
                    maxSpeedMps = maxSpeedMps,
                    elevationGainMeters = elevationGainMeters,
                    hasReliableElevation = hasReliableElevation,
                    isManuallyPaused = isManuallyPaused,
                    lastAnnouncedSplitIndex = lastAnnouncedSplitIndex
                )
            )
        }
    }

    private fun stopTrackingService(clearCheckpoint: Boolean) {
        timerJob?.cancel()
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
        releaseWakeLock()
        if (clearCheckpoint && activeUserId.isNotBlank()) {
            serviceScope.launch { repository.clearActiveSession(activeUserId) }
        }
        TrackingStateHolder.update { it.copy(isRecording = false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PaceForge::GpsTrackingWakeLock")
        }
        if (wakeLock?.isHeld == false) {
            wakeLock?.acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.tracking_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        val st = TrackingStateHolder.state.value
        val statusText = when {
            st.isManuallyPaused -> "${activeSportType.displayName} • Paused"
            st.isAutoPaused -> "${activeSportType.displayName} • Auto-Paused"
            else -> "${activeSportType.displayName} • Recording"
        }
        val bodyText = "${Formatters.formatDuration(st.movingDurationMs)} • ${Formatters.formatDistance(st.distanceMeters, unitSystem)}"
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(statusText, bodyText))
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (isManuallyPaused) {
            val resumeIntent = Intent(this, TrackingForegroundService::class.java).apply { action = ACTION_RESUME }
            val pending = PendingIntent.getService(this, 1, resumeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            NotificationCompat.Action(0, getString(R.string.record_resume), pending)
        } else {
            val pauseIntent = Intent(this, TrackingForegroundService::class.java).apply { action = ACTION_PAUSE }
            val pending = PendingIntent.getService(this, 2, pauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            NotificationCompat.Action(0, getString(R.string.record_pause), pending)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPending)
            .addAction(toggleAction)
            .build()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
        releaseWakeLock()
        tts?.stop()
        tts?.shutdown()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "TrackingService"
        private const val CHANNEL_ID = "paceforge_tracking_channel"
        private const val NOTIFICATION_ID = 4041

        const val ACTION_START = "com.example.tracking.ACTION_START"
        const val ACTION_PAUSE = "com.example.tracking.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.tracking.ACTION_RESUME"
        const val ACTION_STOP = "com.example.tracking.ACTION_STOP"

        const val EXTRA_USER_ID = "extra_user_id"
        const val EXTRA_SPORT_TYPE = "extra_sport_type"
        const val EXTRA_RESUME_RECOVERY = "extra_resume_recovery"
    }
}
