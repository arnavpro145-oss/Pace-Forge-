package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AppSettings
import com.example.domain.AutoPauseCalibration
import com.example.domain.FitnessGoalType
import com.example.domain.Formatters
import com.example.domain.MapEnginePreference
import com.example.domain.MapVisualStyle
import com.example.domain.SportType
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.example.ui.components.hasConfiguredMapsKey
import com.example.ui.components.sportColor
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonAlertSoft
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.ObsidianCarbon
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    settings: AppSettings,
    runningCalibration: AutoPauseCalibration?,
    cyclingCalibration: AutoPauseCalibration?,
    walkingCalibration: AutoPauseCalibration?,
    isSyncing: Boolean,
    onSaveProfile: (UserProfile) -> Unit,
    onUpdateAutoPauseSettings: (enabled: Boolean, sensitivity: Double, manualRun: Double, manualCycle: Double, manualWalk: Double) -> Unit,
    onUpdateUnitSystem: (UnitSystem) -> Unit,
    onSetAudioCues: (Boolean) -> Unit,
    onSetMapStyle: (MapVisualStyle) -> Unit,
    onSetMapEngine: (MapEnginePreference) -> Unit,
    onSetAiEnabled: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: suspend () -> Result<Unit>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val unitSystem = profile?.unitSystem ?: UnitSystem.METRIC

    var nameInput by remember(profile?.userId, profile?.name) {
        mutableStateOf(profile?.name ?: "")
    }
    var usernameInput by remember(profile?.userId, profile?.username) {
        mutableStateOf(profile?.username ?: "")
    }
    var photoUriInput by remember(profile?.userId, profile?.photoUri) {
        mutableStateOf(profile?.photoUri)
    }
    var ageInput by remember(profile?.userId, profile?.age) {
        mutableStateOf((profile?.age ?: 28).toString())
    }
    var weightInput by remember(profile?.userId, profile?.weightKg, unitSystem) {
        val w = profile?.weightKg ?: 70.0
        val displayW = if (unitSystem == UnitSystem.METRIC) w else w * 2.20462
        mutableStateOf(String.format(Locale.US, "%.1f", displayW))
    }
    var preferredSport by remember(profile?.userId, profile?.preferredActivity) {
        mutableStateOf(profile?.preferredActivity ?: SportType.RUNNING)
    }
    var selectedGoalType by remember(profile?.userId, profile?.fitnessGoalType) {
        mutableStateOf(profile?.fitnessGoalType ?: FitnessGoalType.RUN_5K)
    }
    var customGoalLabel by remember(profile?.userId, profile?.fitnessGoalLabel) {
        mutableStateOf(profile?.fitnessGoalLabel ?: FitnessGoalType.RUN_5K.label)
    }
    var weeklyTargetInput by remember(profile?.userId, profile?.weeklyTargetKm, unitSystem) {
        val km = profile?.weeklyTargetKm ?: 25.0
        val displayVal = if (unitSystem == UnitSystem.METRIC) km else km / 1.609344
        mutableStateOf(String.format(Locale.US, "%.1f", displayVal))
    }
    var monthlyTargetInput by remember(profile?.userId, profile?.monthlyTargetKm, unitSystem) {
        val km = profile?.monthlyTargetKm ?: 100.0
        val displayVal = if (unitSystem == UnitSystem.METRIC) km else km / 1.609344
        mutableStateOf(String.format(Locale.US, "%.1f", displayVal))
    }

    // Auto-Pause State
    var autoPauseEnabled by remember(profile?.userId, profile?.autoPauseEnabled) {
        mutableStateOf(profile?.autoPauseEnabled ?: true)
    }
    var autoPauseSensitivity by remember(profile?.userId, profile?.autoPauseSensitivity) {
        mutableFloatStateOf((profile?.autoPauseSensitivity ?: 0.40).toFloat())
    }
    var manualRunMps by remember(profile?.userId, profile?.manualAutoPauseRunningMps) {
        mutableFloatStateOf((profile?.manualAutoPauseRunningMps ?: 0.0).toFloat())
    }
    var manualCycleMps by remember(profile?.userId, profile?.manualAutoPauseCyclingMps) {
        mutableFloatStateOf((profile?.manualAutoPauseCyclingMps ?: 0.0).toFloat())
    }
    var manualWalkMps by remember(profile?.userId, profile?.manualAutoPauseWalkingMps) {
        mutableFloatStateOf((profile?.manualAutoPauseWalkingMps ?: 0.0).toFloat())
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri: Uri? ->
        if (pickedUri != null && profile != null) {
            scope.launch {
                val localUri = copyAvatarToInternalStorage(context, pickedUri, profile.userId)
                if (localUri != null && localUri.length <= 500) {
                    photoUriInput = localUri
                    onSaveProfile(profile.copy(photoUri = localUri))
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Athlete Profile & Settings", style = MaterialTheme.typography.headlineLarge)
        }

        // Avatar & Athlete Identity Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(SteelSurface)
                                .border(2.dp, ForgeEmber, CircleShape)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("profile_avatar_picker"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!photoUriInput.isNullOrBlank()) {
                                AsyncImage(
                                    model = photoUriInput,
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Choose profile photo",
                                    tint = ForgeEmber,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.name?.ifBlank { "PaceForge Athlete" } ?: "PaceForge Athlete",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "@${profile?.username?.ifBlank { "athlete" } ?: "athlete"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tap photo to update via Photo Picker",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanPulse
                            )
                        }
                    }

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(80) },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                    )

                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it.lowercase().replace(Regex("[^a-z0-9_]"), "").take(40) },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_username_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = ageInput,
                            onValueChange = { ageInput = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Age") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("profile_age_input")
                        )
                        OutlinedTextField(
                            value = weightInput,
                            onValueChange = { weightInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                            label = { Text(if (unitSystem == UnitSystem.METRIC) "Weight (kg)" else "Weight (lbs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("profile_weight_input")
                        )
                    }

                    Text("Preferred Activity", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SportType.entries.forEach { sp ->
                            FilterChip(
                                selected = preferredSport == sp,
                                onClick = { preferredSport = sp },
                                label = { Text(sp.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = sportColor(sp).copy(alpha = 0.22f),
                                    selectedLabelColor = sportColor(sp)
                                ),
                                modifier = Modifier.testTag("profile_sport_${sp.name.lowercase()}")
                            )
                        }
                    }

                    Text("Fitness Goal", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FitnessGoalType.entries) { goal ->
                            FilterChip(
                                selected = selectedGoalType == goal,
                                onClick = {
                                    selectedGoalType = goal
                                    customGoalLabel = goal.label
                                },
                                label = { Text(goal.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customGoalLabel,
                        onValueChange = { customGoalLabel = it.take(120) },
                        label = { Text("Goal Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_goal_label_input")
                    )

                    val distLabel = Formatters.distanceUnitLabel(unitSystem)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = weeklyTargetInput,
                            onValueChange = { weeklyTargetInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                            label = { Text("Weekly ($distLabel)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("profile_weekly_target_input")
                        )
                        OutlinedTextField(
                            value = monthlyTargetInput,
                            onValueChange = { monthlyTargetInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                            label = { Text("Monthly ($distLabel)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("profile_monthly_target_input")
                        )
                    }

                    Button(
                        onClick = {
                            val current = profile ?: return@Button
                            val safeName = nameInput.trim().take(80).ifBlank { "PaceForge Athlete" }
                            val safeUsername = usernameInput.trim().take(40).let {
                                if (it.length >= 2) it else "athlete_${current.userId.take(4)}"
                            }
                            val parsedAge = (ageInput.toIntOrNull() ?: current.age).coerceIn(10, 120)
                            val rawWeight = weightInput.toDoubleOrNull() ?: if (unitSystem == UnitSystem.METRIC) current.weightKg else current.weightKg * 2.20462
                            val weightKg = (if (unitSystem == UnitSystem.METRIC) rawWeight else rawWeight / 2.20462).coerceIn(25.0, 300.0)
                            val rawWeekly = weeklyTargetInput.toDoubleOrNull() ?: 25.0
                            val weeklyKm = (if (unitSystem == UnitSystem.METRIC) rawWeekly else rawWeekly * 1.609344).coerceIn(1.0, 1000.0)
                            val rawMonthly = monthlyTargetInput.toDoubleOrNull() ?: (weeklyKm * 4.0)
                            val monthlyKm = (if (unitSystem == UnitSystem.METRIC) rawMonthly else rawMonthly * 1.609344).coerceIn(4.0, 4000.0)
                            val safeGoalLabel = customGoalLabel.trim().take(120).ifBlank { selectedGoalType.label }

                            onSaveProfile(
                                current.copy(
                                    name = safeName,
                                    username = safeUsername,
                                    photoUri = photoUriInput?.takeIf { it.isNotBlank() && it.length <= 500 },
                                    age = parsedAge,
                                    weightKg = weightKg,
                                    preferredActivity = preferredSport,
                                    fitnessGoalType = selectedGoalType,
                                    fitnessGoalLabel = safeGoalLabel,
                                    weeklyTargetKm = weeklyKm,
                                    monthlyTargetKm = monthlyKm
                                )
                            )
                        },
                        enabled = profile != null,
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_profile_button")
                    ) {
                        Text("Save Profile & Goals", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Auto-Pause Threshold Sensitivity Section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberCaution.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("GPS Auto-Pause Threshold Sensitivity", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Adaptive thresholds automatically calibrate from your last 2 completed activities per sport and scale by the sensitivity multiplier below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Auto-Pause", style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = autoPauseEnabled,
                            onCheckedChange = { autoPauseEnabled = it },
                            modifier = Modifier.testTag("profile_autopause_switch")
                        )
                    }

                    if (autoPauseEnabled) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                listOf(
                                    "Relaxed 25%" to 0.25f,
                                    "Balanced 40%" to 0.40f,
                                    "Responsive 55%" to 0.55f,
                                    "Strict 70%" to 0.70f
                                )
                            ) { (label, ratio) ->
                                FilterChip(
                                    selected = abs(autoPauseSensitivity - ratio) < 0.03f,
                                    onClick = { autoPauseSensitivity = ratio },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberCaution.copy(alpha = 0.22f),
                                        selectedLabelColor = AmberCaution
                                    )
                                )
                            }
                        }

                        Text(
                            text = "Adaptive Sensitivity: ${(autoPauseSensitivity * 100).roundToInt()}% of last-2 avg speed",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberCaution
                        )
                        Slider(
                            value = autoPauseSensitivity,
                            onValueChange = { autoPauseSensitivity = it },
                            valueRange = 0.20f..0.75f,
                            colors = SliderDefaults.colors(thumbColor = AmberCaution, activeTrackColor = AmberCaution),
                            modifier = Modifier.testTag("profile_autopause_sensitivity_slider")
                        )

                        SportCalibrationRow(
                            sportType = SportType.RUNNING,
                            calibration = runningCalibration,
                            manualMps = manualRunMps,
                            maxManualMps = 8f,
                            unitSystem = unitSystem,
                            onManualMpsChange = { manualRunMps = it }
                        )
                        SportCalibrationRow(
                            sportType = SportType.CYCLING,
                            calibration = cyclingCalibration,
                            manualMps = manualCycleMps,
                            maxManualMps = 14f,
                            unitSystem = unitSystem,
                            onManualMpsChange = { manualCycleMps = it }
                        )
                        SportCalibrationRow(
                            sportType = SportType.WALKING,
                            calibration = walkingCalibration,
                            manualMps = manualWalkMps,
                            maxManualMps = 4f,
                            unitSystem = unitSystem,
                            onManualMpsChange = { manualWalkMps = it }
                        )
                    }

                    Button(
                        onClick = {
                            onUpdateAutoPauseSettings(
                                autoPauseEnabled,
                                autoPauseSensitivity.toDouble(),
                                manualRunMps.toDouble(),
                                manualCycleMps.toDouble(),
                                manualWalkMps.toDouble()
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberCaution, contentColor = ObsidianCarbon),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_autopause_profile_button")
                    ) {
                        Text("Apply Auto-Pause Calibration", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // App Preferences & Cloud Sync
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Units, Map & Coaching Settings", style = MaterialTheme.typography.titleLarge)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Measurement Units", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (unitSystem == UnitSystem.METRIC) "Metric (km, min/km, km/h)" else "Imperial (mi, min/mi, mph)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                        }
                        Switch(
                            checked = unitSystem == UnitSystem.IMPERIAL,
                            onCheckedChange = { isImperial ->
                                onUpdateUnitSystem(if (isImperial) UnitSystem.IMPERIAL else UnitSystem.METRIC)
                            },
                            modifier = Modifier.testTag("toggle_unit_system")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Audio Split Announcements", style = MaterialTheme.typography.titleMedium)
                            Text("Spoken distance & pace cues per km/mi", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                        }
                        Switch(
                            checked = settings.audioCuesEnabled,
                            onCheckedChange = onSetAudioCues,
                            modifier = Modifier.testTag("toggle_audio_cues")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gemini AI Assistant", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (settings.aiAssistantEnabled) "Enabled (AI coaching & activity chat)" else "Free Offline Mode (local stats & splits only)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                        }
                        Switch(
                            checked = settings.aiAssistantEnabled,
                            onCheckedChange = onSetAiEnabled,
                            modifier = Modifier.testTag("toggle_ai_assistant")
                        )
                    }

                    Text("Default Map Visual Style", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MapVisualStyle.entries) { style ->
                            FilterChip(
                                selected = settings.mapStyle == style,
                                onClick = { onSetMapStyle(style) },
                                label = { Text(style.displayName) }
                            )
                        }
                    }

                    Text("Map Provider", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MapEnginePreference.entries) { engine ->
                            FilterChip(
                                selected = settings.mapEngine == engine,
                                onClick = { onSetMapEngine(engine) },
                                label = { Text(engine.displayName) },
                                modifier = Modifier.testTag("profile_map_engine_${engine.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = if (hasConfiguredMapsKey()) {
                            "Google Maps API key detected via Secrets."
                        } else {
                            "Using free OpenStreetMap tiles (no API key required). Add MAPS_API_KEY in Secrets anytime to unlock Google Maps."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )

                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_sync_now_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyanPulse)
                            Spacer(Modifier.width(8.dp))
                            Text("Synchronizing…")
                        } else {
                            Icon(Icons.Filled.CloudSync, contentDescription = null, tint = CyanPulse)
                            Spacer(Modifier.width(8.dp))
                            Text("Sync Offline Workouts & Routes Now")
                        }
                    }
                }
            }
        }

        // Free-Tier Info Card
        item {
            Surface(
                color = SteelSurface,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = CyanPulse, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "PaceForge Free Mode works fully offline via Room SQLite for GPS tracking, splits, and local performance summaries. Cloud sync and Gemini AI coaching run within Firebase free-tier limits.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
            }
        }

        // Account Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }

                OutlinedButton(
                    onClick = {
                        deleteError = null
                        showDeleteDialog = true
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_account_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete Account & All Data")
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteDialog = false },
            containerColor = ForgedSlate,
            title = { Text("Delete PaceForge Account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This permanently deletes your Google-linked Firebase account, profile, saved routes, training plans, and all recorded GPS workouts from both this device and the cloud.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (deleteError != null) {
                        Surface(color = CrimsonAlertSoft, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = deleteError!!,
                                color = CrimsonAlert,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isDeletingAccount = true
                        deleteError = null
                        scope.launch {
                            val res = onDeleteAccount()
                            isDeletingAccount = false
                            if (res.isSuccess) {
                                showDeleteDialog = false
                            } else {
                                deleteError = res.exceptionOrNull()?.localizedMessage
                                    ?: "Could not complete account deletion. Please try again."
                            }
                        }
                    },
                    enabled = !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Permanently Delete")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    enabled = !isDeletingAccount
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SportCalibrationRow(
    sportType: SportType,
    calibration: AutoPauseCalibration?,
    manualMps: Float,
    maxManualMps: Float,
    unitSystem: UnitSystem,
    onManualMpsChange: (Float) -> Unit
) {
    val accent = sportColor(sportType)
    val isManual = manualMps > 0.05f
    Surface(
        color = SteelSurface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(sportType.displayName, style = MaterialTheme.typography.titleMedium, color = accent)
                Text(
                    text = calibration?.let { "Active: ${Formatters.formatSpeed(it.thresholdMps, unitSystem)}" } ?: "--",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = when {
                    isManual -> "Manual speed override active"
                    calibration?.isAdaptiveFromLastTwo == true ->
                        "Adaptive from last 2 ${sportType.displayName.lowercase()} sessions (avg ${Formatters.formatSpeed(calibration.recentAverageSpeedMps ?: 0.0, unitSystem)})"
                    else -> "Baseline default (${calibration?.basedOnActivityCount ?: 0}/2 completed)"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMuted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isManual) "Manual Override: ${Formatters.formatSpeed(manualMps.toDouble(), unitSystem)}" else "Use Adaptive (Last 2 Workouts)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isManual) CyanPulse else SlateMuted
                )
                Switch(
                    checked = isManual,
                    onCheckedChange = { enableManual ->
                        if (enableManual) {
                            onManualMpsChange((calibration?.thresholdMps ?: 1.15).toFloat().coerceIn(0.4f, maxManualMps))
                        } else {
                            onManualMpsChange(0f)
                        }
                    }
                )
            }
            if (isManual) {
                Slider(
                    value = manualMps.coerceIn(0.35f, maxManualMps),
                    onValueChange = onManualMpsChange,
                    valueRange = 0.35f..maxManualMps,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )
            }
        }
    }
}

private suspend fun copyAvatarToInternalStorage(
    context: Context,
    sourceUri: Uri,
    userId: String
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val safeUser = userId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24).ifBlank { "user" }
        val destFile = File(context.filesDir, "avatar_${safeUser}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return@withContext null
        "file://${destFile.absolutePath}"
    }.getOrNull()
}
