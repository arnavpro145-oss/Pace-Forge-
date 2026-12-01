package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.repository.AiCoachRepository
import com.example.data.repository.PaceForgeRepository
import com.example.domain.ActivityRecord
import com.example.domain.AutoPauseCalibration
import com.example.domain.ChatMessage
import com.example.domain.ElevationPoint
import com.example.domain.FitnessGoalType
import com.example.domain.GeoMath
import com.example.domain.LiveTrackingState
import com.example.domain.MapEnginePreference
import com.example.domain.MapVisualStyle
import com.example.domain.SavedRoute
import com.example.domain.SportType
import com.example.domain.TrackPoint
import com.example.domain.TrainingPlan
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.example.tracking.TrackingForegroundService
import com.example.tracking.TrackingStateHolder
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Success(val message: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

@OptIn(ExperimentalCoroutinesApi::class)
class PaceForgeViewModel(
    private val repository: PaceForgeRepository,
    private val aiCoach: AiCoachRepository,
    val currentUserId: String
) : ViewModel() {

    val profile: StateFlow<UserProfile?> = repository.observeProfile(currentUserId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val activities: StateFlow<List<ActivityRecord>> = repository.observeActivities(currentUserId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val routes: StateFlow<List<SavedRoute>> = repository.observeRoutes(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeTrainingPlan: StateFlow<TrainingPlan?> = repository.observeActiveTrainingPlan(currentUserId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val trainingPlans: StateFlow<List<TrainingPlan>> = repository.observeTrainingPlans(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatMessages: StateFlow<List<ChatMessage>> = repository.observeChatMessages(currentUserId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val appSettings: StateFlow<AppSettings> = repository.appSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val liveTrackingState: StateFlow<LiveTrackingState> = TrackingStateHolder.state

    private val _selectedSport = MutableStateFlow(SportType.RUNNING)
    val selectedSport: StateFlow<SportType> = _selectedSport.asStateFlow()

    val selectedSportCalibration: StateFlow<AutoPauseCalibration?> = _selectedSport
        .flatMapLatest { sport -> repository.observeAutoPauseCalibration(currentUserId, sport) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val runningCalibration: StateFlow<AutoPauseCalibration?> =
        repository.observeAutoPauseCalibration(currentUserId, SportType.RUNNING)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val cyclingCalibration: StateFlow<AutoPauseCalibration?> =
        repository.observeAutoPauseCalibration(currentUserId, SportType.CYCLING)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val walkingCalibration: StateFlow<AutoPauseCalibration?> =
        repository.observeAutoPauseCalibration(currentUserId, SportType.WALKING)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _aiChatState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiChatState: StateFlow<AiTaskState> = _aiChatState.asStateFlow()

    private val _aiPlanState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiPlanState: StateFlow<AiTaskState> = _aiPlanState.asStateFlow()

    private val _aiActivityAnalysisState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiActivityAnalysisState: StateFlow<AiTaskState> = _aiActivityAnalysisState.asStateFlow()

    private val _pendingFinishReview = MutableStateFlow(false)
    val pendingFinishReview: StateFlow<Boolean> = _pendingFinishReview.asStateFlow()

    private val _pagedActivities = MutableStateFlow<List<ActivityRecord>>(emptyList())
    val pagedActivities: StateFlow<List<ActivityRecord>> = _pagedActivities.asStateFlow()

    private val _hasMorePaged = MutableStateFlow(true)
    val hasMorePaged: StateFlow<Boolean> = _hasMorePaged.asStateFlow()

    private var passiveLocationCallback: LocationCallback? = null
    private var lastFailedChatQuestion: String? = null
    private var lastPlanRequest: PlanRequest? = null

    private data class PlanRequest(
        val sportType: SportType,
        val goalType: FitnessGoalType,
        val fitnessLevel: String,
        val weeklyTargetKm: Double,
        val availableDays: List<String>,
        val preferredDurationMin: Int
    )

    private suspend fun resolveProfile(): UserProfile =
        profile.value ?: repository.ensureInitialProfile(currentUserId)

    init {
        viewModelScope.launch {
            val prof = repository.ensureInitialProfile(currentUserId)
            _selectedSport.value = prof.preferredActivity
            checkRecoverableSession()
            syncNow(silent = true)
            loadMoreHistory(reset = true)
        }
    }

    fun observeActivity(activityId: String): Flow<ActivityRecord?> =
        repository.observeActivityById(currentUserId, activityId)

    fun selectSport(sport: SportType) {
        if (liveTrackingState.value.isRecording) return
        _selectedSport.value = sport
        TrackingStateHolder.update { it.copy(sportType = sport) }
    }

    suspend fun checkRecoverableSession() {
        if (!liveTrackingState.value.isRecording) {
            val active = repository.getActiveSession(currentUserId)
            if (active != null) {
                TrackingStateHolder.setRecoverableSession(
                    hasRecoverable = true,
                    sportType = SportType.fromRaw(active.sportType)
                )
            }
        }
    }

    fun startPassiveGpsWarmup(context: Context) {
        val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        if (passiveLocationCallback != null) return
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000L)
            .setMinUpdateIntervalMillis(2500L)
            .build()
        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc: Location = result.lastLocation ?: return
                TrackingStateHolder.updatePassiveLocation(
                    point = TrackPoint(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        altitudeMeters = if (loc.hasAltitude()) loc.altitude else null,
                        speedMps = if (loc.hasSpeed()) loc.speed.toDouble() else 0.0,
                        accuracyMeters = loc.accuracy,
                        timestampMs = System.currentTimeMillis()
                    ),
                    accuracy = loc.accuracy
                )
            }
        }
        passiveLocationCallback = cb
        try {
            client.requestLocationUpdates(req, cb, Looper.getMainLooper())
        } catch (_: SecurityException) {
            passiveLocationCallback = null
        }
    }

    fun stopPassiveGpsWarmup(context: Context) {
        val cb = passiveLocationCallback ?: return
        LocationServices.getFusedLocationProviderClient(context.applicationContext).removeLocationUpdates(cb)
        passiveLocationCallback = null
    }

    fun startRecording(context: Context, resumeRecovered: Boolean = false) {
        stopPassiveGpsWarmup(context)
        val sport = if (resumeRecovered) liveTrackingState.value.sportType else _selectedSport.value
        val intent = Intent(context, TrackingForegroundService::class.java).apply {
            action = TrackingForegroundService.ACTION_START
            putExtra(TrackingForegroundService.EXTRA_USER_ID, currentUserId)
            putExtra(TrackingForegroundService.EXTRA_SPORT_TYPE, sport.name)
            putExtra(TrackingForegroundService.EXTRA_RESUME_RECOVERY, resumeRecovered)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun pauseRecording(context: Context) {
        context.startService(
            Intent(context, TrackingForegroundService::class.java).apply {
                action = TrackingForegroundService.ACTION_PAUSE
            }
        )
    }

    fun resumeRecording(context: Context) {
        context.startService(
            Intent(context, TrackingForegroundService::class.java).apply {
                action = TrackingForegroundService.ACTION_RESUME
            }
        )
    }

    fun requestFinishRecording(context: Context) {
        context.startService(
            Intent(context, TrackingForegroundService::class.java).apply {
                action = TrackingForegroundService.ACTION_STOP
            }
        )
        _pendingFinishReview.value = true
    }

    fun saveFinishedWorkout(customTitle: String, onSaved: (String) -> Unit) {
        val snapshot = liveTrackingState.value
        val actId = snapshot.activityId ?: UUID.randomUUID().toString()
        val endMs = System.currentTimeMillis()
        val startMs = if (snapshot.trackPoints.isNotEmpty()) {
            snapshot.trackPoints.first().timestampMs
        } else {
            (endMs - snapshot.elapsedDurationMs).coerceAtLeast(1L)
        }
        val safeTitle = customTitle.trim().ifBlank { "${snapshot.sportType.displayName} Workout" }
        val record = ActivityRecord(
            activityId = actId,
            userId = currentUserId,
            sportType = snapshot.sportType,
            title = safeTitle,
            startTimeMs = startMs,
            endTimeMs = endMs.coerceAtLeast(startMs),
            distanceMeters = snapshot.distanceMeters,
            elapsedDurationMs = snapshot.elapsedDurationMs,
            movingDurationMs = snapshot.movingDurationMs.coerceAtMost(snapshot.elapsedDurationMs),
            avgSpeedMps = snapshot.avgSpeedMps,
            maxSpeedMps = snapshot.maxSpeedMps,
            elevationGainMeters = snapshot.elevationGainMeters,
            estimatedCalories = snapshot.estimatedCalories,
            trackPoints = snapshot.trackPoints,
            splits = snapshot.splits
        )
        viewModelScope.launch {
            val res = repository.saveCompletedActivity(record)
            repository.clearActiveSession(currentUserId)
            TrackingStateHolder.reset()
            _pendingFinishReview.value = false
            loadMoreHistory(reset = true)
            _syncMessage.value = if (res.isSuccess) "Workout saved & synced to cloud" else "Saved offline — will sync when online"
            onSaved(actId)
        }
    }

    fun discardFinishedWorkout() {
        val actId = liveTrackingState.value.activityId
        viewModelScope.launch {
            if (!actId.isNullOrBlank()) {
                repository.discardActiveSessionData(currentUserId, actId)
            } else {
                repository.clearActiveSession(currentUserId)
            }
            TrackingStateHolder.reset()
            _pendingFinishReview.value = false
        }
    }

    fun discardRecoverableSession() {
        viewModelScope.launch {
            val active = repository.getActiveSession(currentUserId)
            if (active != null) {
                repository.discardActiveSessionData(currentUserId, active.activityId)
            }
            TrackingStateHolder.setRecoverableSession(false)
        }
    }

    fun saveProfile(updated: UserProfile) {
        viewModelScope.launch {
            val res = repository.saveProfile(updated)
            _syncMessage.value = if (res.isSuccess) "Profile & settings saved" else "Saved locally — cloud sync pending"
        }
    }

    fun updateUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch {
            val current = resolveProfile()
            saveProfile(current.copy(unitSystem = unitSystem))
        }
    }

    fun updateAutoPauseSettings(
        enabled: Boolean,
        sensitivity: Double,
        manualRunningMps: Double,
        manualCyclingMps: Double,
        manualWalkingMps: Double
    ) {
        viewModelScope.launch {
            val current = resolveProfile()
            saveProfile(
                current.copy(
                    autoPauseEnabled = enabled,
                    autoPauseSensitivity = sensitivity.coerceIn(0.20, 0.75),
                    manualAutoPauseRunningMps = manualRunningMps.coerceIn(0.0, 10.0),
                    manualAutoPauseCyclingMps = manualCyclingMps.coerceIn(0.0, 15.0),
                    manualAutoPauseWalkingMps = manualWalkingMps.coerceIn(0.0, 5.0)
                )
            )
        }
    }

    fun setMapStyle(style: MapVisualStyle) {
        viewModelScope.launch { repository.setMapStyle(style) }
    }

    fun setMapEngine(engine: MapEnginePreference) {
        viewModelScope.launch { repository.setMapEngine(engine) }
    }

    fun setAudioCues(enabled: Boolean) {
        viewModelScope.launch { repository.setAudioCues(enabled) }
    }

    fun setAiEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAiAssistantEnabled(enabled) }
    }

    fun syncNow(silent: Boolean = false) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.syncAll(currentUserId)
            _isSyncing.value = false
            if (!silent) {
                _syncMessage.value = res.fold(
                    onSuccess = { count -> if (count > 0) "Synced $count pending items" else "All activities up to date" },
                    onFailure = { "Offline or sync failed: ${it.localizedMessage}" }
                )
            }
            loadMoreHistory(reset = true)
        }
    }

    fun loadMoreHistory(reset: Boolean = false) {
        viewModelScope.launch {
            val offset = if (reset) 0 else _pagedActivities.value.size
            val pageSize = 15
            val page = repository.getActivitiesPaged(currentUserId, pageSize, offset)
            if (reset) {
                _pagedActivities.value = page
            } else {
                val existingIds = _pagedActivities.value.map { it.activityId }.toSet()
                _pagedActivities.value = _pagedActivities.value + page.filterNot { it.activityId in existingIds }
            }
            _hasMorePaged.value = page.size == pageSize
        }
    }

    fun saveCustomRoute(name: String, sportType: SportType, waypoints: List<TrackPoint>, sourceActivityId: String? = null) {
        if (waypoints.size < 2) return
        val dist = GeoMath.totalDistanceMeters(waypoints)
        val elevProfile = buildList {
            var cumDist = 0.0
            for (i in waypoints.indices) {
                if (i > 0) {
                    cumDist += GeoMath.haversineMeters(
                        waypoints[i - 1].latitude, waypoints[i - 1].longitude,
                        waypoints[i].latitude, waypoints[i].longitude
                    )
                }
                waypoints[i].altitudeMeters?.let { alt ->
                    add(ElevationPoint(cumDist, alt))
                }
            }
        }
        val route = SavedRoute(
            routeId = UUID.randomUUID().toString(),
            userId = currentUserId,
            name = name.trim().ifBlank { "${sportType.displayName} Route" },
            sportType = sportType,
            distanceMeters = dist,
            waypoints = waypoints,
            elevationProfile = elevProfile,
            favorite = false,
            sourceActivityId = sourceActivityId
        )
        viewModelScope.launch {
            val res = repository.saveRoute(route)
            _syncMessage.value = if (res.isSuccess) "Route saved" else "Route saved locally"
        }
    }

    fun toggleRouteFavorite(route: SavedRoute) {
        viewModelScope.launch { repository.toggleRouteFavorite(currentUserId, route) }
    }

    fun deleteRoute(routeId: String) {
        viewModelScope.launch { repository.deleteRoute(currentUserId, routeId) }
    }

    fun deleteActivity(activityId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteActivity(currentUserId, activityId)
            loadMoreHistory(reset = true)
            onDeleted()
        }
    }

    fun analyzeActivity(activity: ActivityRecord, useAi: Boolean) {
        viewModelScope.launch {
            _aiActivityAnalysisState.value = AiTaskState.Loading
            try {
                val currentProfile = resolveProfile()
                val allHistory = activities.value
                if (!useAi || !appSettings.value.aiAssistantEnabled) {
                    val localAnalysis = aiCoach.buildDeterministicAnalysis(activity, allHistory, currentProfile.unitSystem)
                    repository.updateActivityAiAnalysis(currentUserId, activity.activityId, localAnalysis)
                    _aiActivityAnalysisState.value = AiTaskState.Success("Local analysis generated (Free offline mode)")
                    return@launch
                }
                val result = aiCoach.analyzeActivityWithGemini(activity, currentProfile, allHistory)
                result.fold(
                    onSuccess = { analysis ->
                        repository.updateActivityAiAnalysis(currentUserId, activity.activityId, analysis)
                        _aiActivityAnalysisState.value = AiTaskState.Success("Gemini AI analysis saved")
                    },
                    onFailure = { error ->
                        _aiActivityAnalysisState.value = AiTaskState.Error(
                            error.localizedMessage ?: "Gemini analysis failed. Tap Retry to try again."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiActivityAnalysisState.value = AiTaskState.Error(AiCoachRepository.formatAiError(e))
            }
        }
    }

    fun generateTrainingPlan(
        sportType: SportType,
        goalType: FitnessGoalType,
        fitnessLevel: String,
        weeklyTargetKm: Double,
        availableDays: List<String>,
        preferredDurationMin: Int
    ) {
        val req = PlanRequest(sportType, goalType, fitnessLevel, weeklyTargetKm, availableDays, preferredDurationMin)
        lastPlanRequest = req
        viewModelScope.launch {
            _aiPlanState.value = AiTaskState.Loading
            try {
                val currentProfile = resolveProfile()
                val res = aiCoach.generateWeeklyTrainingPlan(
                    profile = currentProfile,
                    sportType = sportType,
                    goalType = goalType,
                    fitnessLevel = fitnessLevel,
                    weeklyTargetKm = weeklyTargetKm,
                    availableDays = availableDays,
                    preferredDurationMin = preferredDurationMin,
                    recentActivities = activities.value
                )
                res.fold(
                    onSuccess = { plan ->
                        repository.saveTrainingPlan(plan)
                        _aiPlanState.value = AiTaskState.Success("New ${sportType.displayName} training plan ready!")
                    },
                    onFailure = { err ->
                        _aiPlanState.value = AiTaskState.Error(err.localizedMessage ?: "Failed to generate training plan. Tap Retry.")
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiPlanState.value = AiTaskState.Error(AiCoachRepository.formatAiError(e))
            }
        }
    }

    fun retryTrainingPlan() {
        val req = lastPlanRequest ?: return
        generateTrainingPlan(
            sportType = req.sportType,
            goalType = req.goalType,
            fitnessLevel = req.fitnessLevel,
            weeklyTargetKm = req.weeklyTargetKm,
            availableDays = req.availableDays,
            preferredDurationMin = req.preferredDurationMin
        )
    }

    fun sendChatMessage(question: String, isRetry: Boolean = false) {
        val trimmed = question.trim()
        if (trimmed.isBlank()) return
        if (_aiChatState.value is AiTaskState.Loading || _aiChatState.value is AiTaskState.Streaming) return

        lastFailedChatQuestion = trimmed
        val historyBeforeSend = chatMessages.value
        viewModelScope.launch {
            _aiChatState.value = AiTaskState.Loading
            try {
                val currentProfile = resolveProfile()
                val lastExisting = historyBeforeSend.lastOrNull()
                val alreadyInsertedAsTrailingUser =
                    isRetry && lastExisting?.role == "user" && lastExisting.content == trimmed

                if (!alreadyInsertedAsTrailingUser) {
                    val userMsg = ChatMessage(id = UUID.randomUUID().toString(), role = "user", content = trimmed)
                    repository.insertChatMessage(currentUserId, userMsg)
                }

                if (!appSettings.value.aiAssistantEnabled) {
                    val offlineMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "model",
                        content = "Gemini AI Assistant is currently disabled in Settings (Free Offline Mode). Enable AI Assistant above or in Profile to chat with Gemini about your recorded workouts."
                    )
                    repository.insertChatMessage(currentUserId, offlineMsg)
                    lastFailedChatQuestion = null
                    _aiChatState.value = AiTaskState.Idle
                    return@launch
                }

                val priorHistory = if (alreadyInsertedAsTrailingUser) {
                    historyBeforeSend.dropLast(1)
                } else {
                    historyBeforeSend
                }

                val finalReply = StringBuilder()
                var streamErrored = false
                aiCoach.streamActivityChatResponse(
                    question = trimmed,
                    history = priorHistory,
                    profile = currentProfile,
                    activities = activities.value,
                    activePlan = activeTrainingPlan.value
                ).catch { err ->
                    if (err is CancellationException) throw err
                    streamErrored = true
                    _aiChatState.value = AiTaskState.Error(AiCoachRepository.formatAiError(err))
                }.collect { partial ->
                    finalReply.clear()
                    finalReply.append(partial)
                    _aiChatState.value = AiTaskState.Streaming(partial)
                }

                if (!streamErrored && finalReply.isNotBlank()) {
                    repository.insertChatMessage(
                        currentUserId,
                        ChatMessage(id = UUID.randomUUID().toString(), role = "model", content = finalReply.toString())
                    )
                    lastFailedChatQuestion = null
                    _aiChatState.value = AiTaskState.Idle
                } else if (!streamErrored) {
                    _aiChatState.value = AiTaskState.Error("Gemini returned an empty response. Tap Retry.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiChatState.value = AiTaskState.Error(AiCoachRepository.formatAiError(e))
            }
        }
    }

    fun retryLastChatMessage() {
        val candidate = lastFailedChatQuestion
            ?: chatMessages.value.lastOrNull { it.role == "user" }?.content
            ?: return
        sendChatMessage(candidate, isRetry = true)
    }

    fun clearChatHistory() {
        lastFailedChatQuestion = null
        _aiChatState.value = AiTaskState.Idle
        viewModelScope.launch { repository.clearChatHistory(currentUserId) }
    }

    fun clearSyncBanner() {
        _syncMessage.value = null
    }

    fun clearAiTaskStates() {
        _aiChatState.value = AiTaskState.Idle
        _aiPlanState.value = AiTaskState.Idle
        _aiActivityAnalysisState.value = AiTaskState.Idle
    }

    suspend fun deleteAllUserDataBeforeAuthDelete(): Result<Unit> {
        val cloudRes = repository.deleteCloudUserData()
        repository.deleteLocalUserData(currentUserId)
        return cloudRes
    }
}
