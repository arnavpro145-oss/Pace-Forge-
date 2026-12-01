package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.domain.ActivityRecord
import com.example.domain.ElevationPoint
import com.example.domain.Formatters
import com.example.domain.GeoMath
import com.example.domain.SportType
import com.example.domain.TrackPoint
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.example.ui.components.ElevationProfileCanvas
import com.example.ui.components.MetricMiniBlock
import com.example.ui.components.PaceForgeMapView
import com.example.ui.components.SportBadge
import com.example.ui.components.sportColor
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonAlertSoft
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.EmeraldLockSoft
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.ObsidianCarbon
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SteelBorder
import com.example.ui.viewmodel.AiTaskState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityDetailScreen(
    activity: ActivityRecord?,
    profile: UserProfile?,
    settings: AppSettings,
    aiState: AiTaskState,
    onBack: () -> Unit,
    onAnalyze: (ActivityRecord, Boolean) -> Unit,
    onEnableAi: () -> Unit,
    onSaveAsRoute: (String, SportType, List<TrackPoint>, String) -> Unit,
    onDeleteActivity: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val unitSystem = profile?.unitSystem ?: UnitSystem.METRIC
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianCarbon,
        topBar = {
            TopAppBar(
                title = { Text(activity?.title ?: "Workout Details") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (activity != null) {
                        if (activity.trackPoints.size >= 2) {
                            IconButton(
                                onClick = {
                                    onSaveAsRoute(activity.title, activity.sportType, activity.trackPoints, activity.activityId)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save as route", tint = CyanPulse)
                            }
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete activity", tint = CrimsonAlert)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ForgedSlate)
            )
        }
    ) { padding ->
        if (activity == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Activity not found", style = MaterialTheme.typography.titleLarge)
            }
            return@Scaffold
        }

        val elevProfile = remember(activity.trackPoints) {
            var cum = 0.0
            buildList {
                activity.trackPoints.forEachIndexed { idx, pt ->
                    if (idx > 0) {
                        cum += GeoMath.haversineMeters(
                            activity.trackPoints[idx - 1].latitude,
                            activity.trackPoints[idx - 1].longitude,
                            pt.latitude,
                            pt.longitude
                        )
                    }
                    pt.altitudeMeters?.let { add(ElevationPoint(cum, it)) }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SportBadge(activity.sportType)
                    Text(
                        text = SimpleDateFormat("EEE, MMM d • HH:mm", Locale.US).format(Date(activity.startTimeMs)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
            }

            item {
                PaceForgeMapView(
                    points = activity.trackPoints,
                    currentLocation = null,
                    mapStyle = settings.mapStyle,
                    sportType = activity.sportType,
                    mapEngine = settings.mapEngine,
                    showStartEndPins = true,
                    modifier = Modifier.fillMaxWidth().height(230.dp)
                )
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricMiniBlock("Distance", Formatters.formatDistance(activity.distanceMeters, unitSystem))
                            MetricMiniBlock("Moving Time", Formatters.formatDuration(activity.movingDurationMs))
                            MetricMiniBlock("Elapsed", Formatters.formatDuration(activity.elapsedDurationMs))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricMiniBlock(
                                if (activity.sportType == SportType.CYCLING) "Avg Speed" else "Avg Pace",
                                Formatters.formatPrimaryRate(activity.avgSpeedMps, activity.sportType, unitSystem)
                            )
                            MetricMiniBlock("Max Speed", Formatters.formatSpeed(activity.maxSpeedMps, unitSystem))
                            MetricMiniBlock("Elev Gain", Formatters.formatElevation(activity.elevationGainMeters, unitSystem))
                        }
                        Text(
                            text = "${stringResource(R.string.calories_estimated_label)}: ${activity.estimatedCalories} kcal (estimated from MET & body weight)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                }
            }

            if (elevProfile.size >= 2) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Elevation Profile", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            ElevationProfileCanvas(
                                profile = elevProfile,
                                accentColor = sportColor(activity.sportType),
                                modifier = Modifier.fillMaxWidth().height(90.dp)
                            )
                        }
                    }
                }
            }

            if (activity.splits.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Splits (${Formatters.distanceUnitLabel(unitSystem)})", style = MaterialTheme.typography.titleLarge)
                            activity.splits.forEach { split ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Split ${split.splitIndex}", style = MaterialTheme.typography.labelLarge)
                                    Text(Formatters.formatDuration(split.durationMs), style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                                    Text(
                                        Formatters.formatPrimaryRate(split.avgSpeedMps, activity.sportType, unitSystem),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = sportColor(activity.sportType)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // AI & Free-Mode Activity Analysis Section
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricVolt.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricVolt)
                            Spacer(Modifier.width(8.dp))
                            Text("Performance & Split Analysis", style = MaterialTheme.typography.titleLarge)
                        }

                        if (!settings.aiAssistantEnabled) {
                            Surface(color = ObsidianCarbon, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Gemini AI is turned off (Free Offline Mode).",
                                        color = SlateMuted,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onEnableAi) {
                                        Text("Enable AI", color = ForgeEmber)
                                    }
                                }
                            }
                        }

                        if (aiState is AiTaskState.Success) {
                            Surface(color = EmeraldLockSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = aiState.message,
                                    color = EmeraldLock,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (aiState is AiTaskState.Error) {
                            Surface(color = CrimsonAlertSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = aiState.message,
                                        color = CrimsonAlert,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Button(
                                        onClick = { onAnalyze(activity, true) },
                                        enabled = settings.aiAssistantEnabled,
                                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = Color.White),
                                        modifier = Modifier.height(40.dp).testTag("retry_ai_analysis_button")
                                    ) {
                                        Text("Retry AI Analysis")
                                    }
                                }
                            }
                        }

                        val analysis = activity.aiAnalysis
                        if (analysis != null) {
                            AnalysisBlock("Summary", analysis.summary)
                            AnalysisBlock("Pace / Speed", analysis.paceOrSpeedAnalysis)
                            AnalysisBlock("Splits", analysis.splitAnalysis)
                            AnalysisBlock("Distance & Duration", analysis.durationDistanceAnalysis)
                            AnalysisBlock("Trends", analysis.trends)
                            if (analysis.strengths.isNotEmpty()) {
                                AnalysisBlock("Strengths", analysis.strengths.joinToString("\n• ", prefix = "• "))
                            }
                            if (analysis.improvements.isNotEmpty()) {
                                AnalysisBlock("Improvements", analysis.improvements.joinToString("\n• ", prefix = "• "))
                            }
                            AnalysisBlock("Recovery", analysis.recoverySuggestion)
                            AnalysisBlock("Next Workout", analysis.nextWorkoutRecommendation)
                        } else {
                            Text(
                                text = "Run deep Gemini AI analysis using your actual history, or generate an instant local offline summary.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onAnalyze(activity, false) },
                                enabled = aiState !is AiTaskState.Loading,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("local_analyze_button")
                            ) {
                                Text("Local (Free)")
                            }
                            Button(
                                onClick = { onAnalyze(activity, true) },
                                enabled = aiState !is AiTaskState.Loading && settings.aiAssistantEnabled,
                                colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                                modifier = Modifier.weight(1.3f).height(48.dp).testTag("gemini_analyze_button")
                            ) {
                                if (aiState is AiTaskState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text(if (analysis == null) "Analyze with AI" else "Refresh AI", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && activity != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = ForgedSlate,
            title = { Text("Delete Workout?") },
            text = { Text("This permanently removes \"${activity.title}\" from your local database and cloud sync.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteActivity(activity.activityId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = Color.White)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AnalysisBlock(title: String, body: String) {
    if (body.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = CyanPulse)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
