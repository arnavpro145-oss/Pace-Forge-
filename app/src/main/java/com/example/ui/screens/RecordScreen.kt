package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.AppSettings
import com.example.domain.AutoPauseCalibration
import com.example.domain.Formatters
import com.example.domain.GpsSignalQuality
import com.example.domain.LiveTrackingState
import com.example.domain.SportType
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.example.ui.components.AutoPauseCalibrationBanner
import com.example.ui.components.PaceForgeMapView
import com.example.ui.components.sportColor
import com.example.ui.components.sportIcon
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.AmberCautionSoft
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.EmeraldLockSoft
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.ObsidianCarbon
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(
    profile: UserProfile?,
    settings: AppSettings,
    selectedSport: SportType,
    calibration: AutoPauseCalibration?,
    liveState: LiveTrackingState,
    pendingFinishReview: Boolean,
    onSelectSport: (SportType) -> Unit,
    onWarmupGps: () -> Unit,
    onStopWarmupGps: () -> Unit,
    onStartRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onFinishRecording: () -> Unit,
    onSaveFinishedWorkout: (String) -> Unit,
    onDiscardFinishedWorkout: () -> Unit,
    onToggleAudioCues: (Boolean) -> Unit,
    onUpdateAutoPauseSettings: (enabled: Boolean, sensitivity: Double, manualRun: Double, manualCycle: Double, manualWalk: Double) -> Unit
) {
    val context = LocalContext.current
    val unitSystem = profile?.unitSystem ?: UnitSystem.METRIC

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var locationGranted by remember { mutableStateOf(hasLocationPermission()) }
    var showAutoPauseSheet by remember { mutableStateOf(false) }
    var workoutTitleInput by remember(liveState.sportType, liveState.isRecording) {
        mutableStateOf("${liveState.sportType.displayName} Session")
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fine = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationGranted = fine || coarse
        if (locationGranted) {
            onWarmupGps()
        }
    }

    DisposableEffect(locationGranted, liveState.isRecording) {
        if (locationGranted && !liveState.isRecording) {
            onWarmupGps()
        }
        onDispose {
            onStopWarmupGps()
        }
    }

    val activeSport = if (liveState.isRecording) liveState.sportType else selectedSport
    val accentColor = sportColor(activeSport)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row: GPS Signal + Audio Cue Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val gpsColor = when (liveState.gpsQuality) {
                GpsSignalQuality.STRONG -> EmeraldLock
                GpsSignalQuality.FAIR -> CyanPulse
                GpsSignalQuality.POOR -> AmberCaution
                GpsSignalQuality.SEARCHING -> SlateMuted
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (liveState.gpsQuality == GpsSignalQuality.STRONG) EmeraldLockSoft else SteelSurface)
                    .border(1.dp, gpsColor.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.GpsFixed, contentDescription = "GPS status", tint = gpsColor, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                val accText = liveState.gpsAccuracyMeters?.let { " ±${it.roundToInt()}m" }.orEmpty()
                Text(
                    text = "${liveState.gpsQuality.label}$accText",
                    style = MaterialTheme.typography.labelSmall,
                    color = gpsColor
                )
            }

            IconButton(
                onClick = { onToggleAudioCues(!settings.audioCuesEnabled) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("record_audio_toggle")
            ) {
                Icon(
                    imageVector = if (settings.audioCuesEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = if (settings.audioCuesEnabled) "Audio cues enabled" else "Audio cues muted",
                    tint = if (settings.audioCuesEnabled) accentColor else SlateMuted
                )
            }
        }

        // Sport Selector (Cycling, Running, Walking only)
        AnimatedVisibility(visible = !liveState.isRecording) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SportType.entries.forEach { sport ->
                    val selected = sport == selectedSport
                    val sColor = sportColor(sport)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSport(sport) }
                            .testTag("sport_selector_${sport.name.lowercase()}"),
                        color = if (selected) sColor.copy(alpha = 0.18f) else ForgedSlate,
                        border = androidx.compose.foundation.BorderStroke(
                            1.5.dp,
                            if (selected) sColor else SteelBorder
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(sportIcon(sport), contentDescription = sport.displayName, tint = if (selected) sColor else SlateMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = sport.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) sColor else SlateMuted
                            )
                        }
                    }
                }
            }
        }

        // Adaptive Auto-Pause Threshold Banner
        AutoPauseCalibrationBanner(
            calibration = calibration,
            enabled = profile?.autoPauseEnabled ?: true,
            unitSystem = unitSystem,
            onClick = { showAutoPauseSheet = true },
            modifier = Modifier.testTag("record_autopause_banner")
        )

        // Live Pause State Pill
        AnimatedVisibility(visible = liveState.isRecording && liveState.isPaused) {
            Surface(
                color = AmberCautionSoft,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberCaution),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (liveState.isAutoPaused) "AUTO-PAUSED — Movement dropped below threshold" else "PAUSED — Tap Resume to continue",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberCaution,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Permission Prompt or Live Google Map
        if (!locationGranted) {
            Surface(
                color = ForgedSlate,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ForgeEmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "GPS Location Permission Required",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "PaceForge uses your device's real GPS hardware to track routes, pace, elevation, and auto-pause thresholds.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val perms = buildList {
                                add(Manifest.permission.ACCESS_FINE_LOCATION)
                                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }.toTypedArray()
                            permissionLauncher.launch(perms)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                        modifier = Modifier.height(48.dp).testTag("grant_location_button")
                    ) {
                        Text("Enable Location & Notifications")
                    }
                }
            }
        } else {
            PaceForgeMapView(
                points = liveState.trackPoints,
                currentLocation = liveState.currentLocation,
                mapStyle = settings.mapStyle,
                sportType = activeSport,
                mapEngine = settings.mapEngine,
                isMyLocationEnabled = locationGranted,
                showStartEndPins = liveState.trackPoints.size >= 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )
        }

        // Primary Large Telemetry Readouts
        Surface(
            color = ForgedSlate,
            shape = RoundedCornerShape(22.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("DISTANCE", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        Text(
                            text = Formatters.formatDistanceValueOnly(liveState.distanceMeters, unitSystem),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = Formatters.distanceUnitLabel(unitSystem),
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (activeSport == SportType.CYCLING) "CURRENT SPEED" else "CURRENT PACE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted
                        )
                        Text(
                            text = Formatters.formatPrimaryRate(liveState.currentSpeedMps, activeSport, unitSystem),
                            style = MaterialTheme.typography.displayMedium,
                            color = accentColor
                        )
                        Text(
                            text = "Moving ${Formatters.formatDuration(liveState.movingDurationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SteelBorder))
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TelemetryCell("ELAPSED", Formatters.formatDuration(liveState.elapsedDurationMs))
                    TelemetryCell(
                        if (activeSport == SportType.CYCLING) "AVG SPEED" else "AVG PACE",
                        Formatters.formatPrimaryRate(liveState.avgSpeedMps, activeSport, unitSystem)
                    )
                    TelemetryCell("MAX SPEED", Formatters.formatSpeed(liveState.maxSpeedMps, unitSystem))
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TelemetryCell("ELEV GAIN", Formatters.formatElevation(liveState.elevationGainMeters, unitSystem))
                    TelemetryCell(stringResource(R.string.calories_estimated_label), "${liveState.estimatedCalories} kcal")
                    TelemetryCell("SPLITS", "${liveState.splits.size}")
                }
            }
        }

        // Control Buttons
        if (!liveState.isRecording) {
            Button(
                onClick = {
                    if (!locationGranted) {
                        val perms = buildList {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }.toTypedArray()
                        permissionLauncher.launch(perms)
                    } else {
                        onStartRecording()
                    }
                },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = if (activeSport == SportType.CYCLING) ObsidianCarbon else Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("start_recording_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start ${activeSport.displayName}", style = MaterialTheme.typography.titleLarge)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { if (liveState.isManuallyPaused) onResumeRecording() else onPauseRecording() },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (liveState.isManuallyPaused) EmeraldLock else AmberCaution,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("pause_resume_recording_button")
                ) {
                    Icon(
                        if (liveState.isManuallyPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (liveState.isManuallyPaused) "Resume" else "Pause", style = MaterialTheme.typography.titleMedium)
                }

                Button(
                    onClick = onFinishRecording,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("finish_recording_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Finish", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (pendingFinishReview) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = ForgedSlate,
            title = { Text("Save ${liveState.sportType.displayName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${Formatters.formatDistance(liveState.distanceMeters, unitSystem)} • ${Formatters.formatDuration(liveState.movingDurationMs)} • ${liveState.estimatedCalories} est. kcal",
                        style = MaterialTheme.typography.bodyLarge,
                        color = accentColor
                    )
                    OutlinedTextField(
                        value = workoutTitleInput,
                        onValueChange = { workoutTitleInput = it },
                        label = { Text("Workout Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("finish_workout_title_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveFinishedWorkout(workoutTitleInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                    modifier = Modifier.testTag("save_workout_confirm_button")
                ) {
                    Text(stringResource(R.string.save_activity))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDiscardFinishedWorkout,
                    modifier = Modifier.testTag("discard_workout_button")
                ) {
                    Text(stringResource(R.string.discard_activity), color = CrimsonAlert)
                }
            }
        )
    }

    if (showAutoPauseSheet && profile != null) {
        var enabled by remember(profile) { mutableStateOf(profile.autoPauseEnabled) }
        var sensitivity by remember(profile) { mutableFloatStateOf(profile.autoPauseSensitivity.toFloat()) }
        val currentManualMps = when (activeSport) {
            SportType.RUNNING -> profile.manualAutoPauseRunningMps
            SportType.CYCLING -> profile.manualAutoPauseCyclingMps
            SportType.WALKING -> profile.manualAutoPauseWalkingMps
        }
        var useManualOverride by remember(profile) { mutableStateOf(currentManualMps > 0.05) }
        var manualSpeedDisplay by remember(profile, unitSystem) {
            val speedInUnits = if (currentManualMps > 0.05) {
                if (unitSystem == UnitSystem.METRIC) currentManualMps * 3.6 else currentManualMps * 2.236936
            } else {
                val baseMps = calibration?.thresholdMps ?: 1.15
                if (unitSystem == UnitSystem.METRIC) baseMps * 3.6 else baseMps * 2.236936
            }
            mutableFloatStateOf(speedInUnits.toFloat())
        }

        ModalBottomSheet(
            onDismissRequest = { showAutoPauseSheet = false },
            containerColor = ForgedSlate
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Auto-Pause Threshold Sensitivity", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Derived from your last 2 completed ${activeSport.displayName.lowercase()} workouts when adaptive mode is active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Auto-Pause", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                if (enabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Relaxed 25%" to 0.25f, "Balanced 40%" to 0.40f, "Quick 55%" to 0.55f).forEach { (label, valRatio) ->
                            FilterChip(
                                selected = !useManualOverride && kotlin.math.abs(sensitivity - valRatio) < 0.03f,
                                onClick = {
                                    useManualOverride = false
                                    sensitivity = valRatio
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ForgeEmber.copy(alpha = 0.25f))
                            )
                        }
                    }

                    if (!useManualOverride) {
                        Text(
                            text = "Sensitivity Multiplier: ${(sensitivity * 100).roundToInt()}% of last-2 avg speed",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberCaution
                        )
                        Slider(
                            value = sensitivity,
                            onValueChange = { sensitivity = it },
                            valueRange = 0.20f..0.75f,
                            colors = SliderDefaults.colors(thumbColor = ForgeEmber, activeTrackColor = ForgeEmber)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Manual Speed Override (${Formatters.speedUnitLabel(unitSystem)})", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = useManualOverride, onCheckedChange = { useManualOverride = it })
                    }

                    if (useManualOverride) {
                        val maxRange = if (activeSport == SportType.CYCLING) 18f else 10f
                        Text(
                            text = "Pause below ${String.format("%.1f", manualSpeedDisplay)} ${Formatters.speedUnitLabel(unitSystem)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanPulse
                        )
                        Slider(
                            value = manualSpeedDisplay,
                            onValueChange = { manualSpeedDisplay = it },
                            valueRange = 1.0f..maxRange,
                            colors = SliderDefaults.colors(thumbColor = CyanPulse, activeTrackColor = CyanPulse)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAutoPauseSheet = false },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val overrideMps = if (useManualOverride) {
                                if (unitSystem == UnitSystem.METRIC) manualSpeedDisplay / 3.6 else manualSpeedDisplay / 2.236936
                            } else 0.0
                            onUpdateAutoPauseSettings(
                                enabled,
                                sensitivity.toDouble(),
                                if (activeSport == SportType.RUNNING) overrideMps else profile.manualAutoPauseRunningMps,
                                if (activeSport == SportType.CYCLING) overrideMps else profile.manualAutoPauseCyclingMps,
                                if (activeSport == SportType.WALKING) overrideMps else profile.manualAutoPauseWalkingMps
                            )
                            showAutoPauseSheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_autopause_sheet_button")
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCell(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}
