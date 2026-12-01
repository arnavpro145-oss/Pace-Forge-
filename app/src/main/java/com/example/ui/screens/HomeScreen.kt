package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.ActivityRecord
import com.example.domain.AutoPauseCalibration
import com.example.domain.Formatters
import com.example.domain.LiveTrackingState
import com.example.domain.SportType
import com.example.domain.SyncStatus
import com.example.domain.TrainingPlan
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.example.ui.components.ActivitySummaryCard
import com.example.ui.components.AutoPauseCalibrationBanner
import com.example.ui.components.sportColor
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.AmberCautionSoft
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface

@Composable
fun HomeScreen(
    profile: UserProfile?,
    activities: List<ActivityRecord>,
    activePlan: TrainingPlan?,
    liveState: LiveTrackingState,
    calibration: AutoPauseCalibration?,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onNavigateRecord: () -> Unit,
    onResumeRecovered: () -> Unit,
    onDiscardRecovered: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenAiCoach: () -> Unit,
    onOpenProfileSettings: () -> Unit
) {
    val unitSystem = profile?.unitSystem ?: UnitSystem.METRIC
    val nowMs = System.currentTimeMillis()
    val weekAgoMs = nowMs - 7L * 24 * 3600 * 1000L

    val weeklyActivities = remember(activities) {
        activities.filter { it.startTimeMs >= weekAgoMs }
    }
    val weeklyDistKm = remember(weeklyActivities) {
        weeklyActivities.sumOf { it.distanceMeters } / 1000.0
    }
    val weeklyTargetKm = profile?.weeklyTargetKm ?: 25.0
    val weeklyProgress = (weeklyDistKm / weeklyTargetKm.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    val pendingSyncCount = remember(activities) {
        activities.count { it.syncStatus != SyncStatus.SYNCED }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(SteelSurface)
                            .border(1.5.dp, ForgeEmber, CircleShape)
                            .clickable(onClick = onOpenProfileSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.photoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUri,
                                contentDescription = "Athlete avatar",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (profile?.name?.firstOrNull() ?: 'P').uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = ForgeEmber
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Ready to forge, ${profile?.name?.split(" ")?.firstOrNull() ?: "Athlete"}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = profile?.fitnessGoalLabel ?: "Set your fitness goal",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                }
                IconButton(
                    onClick = onSyncNow,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_sync_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = CyanPulse)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = "Sync workouts",
                            tint = if (pendingSyncCount > 0) AmberCaution else CyanPulse
                        )
                    }
                }
            }
        }

        if (liveState.hasRecoverableSession && !liveState.isRecording) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AmberCautionSoft),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberCaution)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Restore, contentDescription = "Recover session", tint = AmberCaution)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Unfinished ${liveState.sportType.displayName} Workout",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberCaution
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "PaceForge recovered your GPS checkpoint from an unexpected app close.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onResumeRecovered,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberCaution, contentColor = Color.Black),
                                modifier = Modifier.weight(1f).testTag("recover_resume_button")
                            ) {
                                Text("Resume")
                            }
                            OutlinedButton(
                                onClick = onDiscardRecovered,
                                modifier = Modifier.weight(1f).testTag("recover_discard_button")
                            ) {
                                Text("Discard")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ForgeEmber.copy(alpha = 0.16f), Color.Transparent)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("7-Day Volume", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                                Text(
                                    text = Formatters.formatDistance(weeklyDistKm * 1000.0, unitSystem),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Button(
                                onClick = onNavigateRecord,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                                modifier = Modifier.height(48.dp).testTag("home_quick_record_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (liveState.isRecording) "Live" else "Record")
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { weeklyProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = ForgeEmber,
                            trackColor = SteelSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${(weeklyProgress * 100).toInt()}% of weekly target (${Formatters.formatDistance(weeklyTargetKm * 1000.0, unitSystem)})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                            Text(
                                text = "${weeklyActivities.size} sessions",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricVolt
                            )
                        }
                    }
                }
            }
        }

        item {
            AutoPauseCalibrationBanner(
                calibration = calibration,
                enabled = profile?.autoPauseEnabled ?: true,
                unitSystem = unitSystem,
                onClick = onOpenProfileSettings,
                modifier = Modifier.testTag("home_autopause_banner")
            )
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenAiCoach)
                    .border(1.dp, ElectricVolt.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .testTag("home_ai_coach_card"),
                color = ForgedSlate
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricVolt.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Coach", tint = ElectricVolt)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activePlan?.planTitle ?: "AI Training Coach & Activity Chat",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (activePlan != null) {
                                "${activePlan.sportType.displayName} • ${activePlan.weeklySchedule.size} scheduled days • Ask Coach"
                            } else {
                                "Analyze splits, compare recent runs, or build a custom weekly plan"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Workouts", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                if (pendingSyncCount > 0) {
                    Text(
                        text = "$pendingSyncCount pending sync",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberCaution
                    )
                }
            }
        }

        if (activities.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No workouts recorded yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap Record to start tracking Cycling, Running, or Walking with live GPS. Your first 2 workouts per sport automatically calibrate Auto-Pause!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                }
            }
        } else {
            items(activities.take(10), key = { it.activityId }) { act ->
                ActivitySummaryCard(
                    activity = act,
                    unitSystem = unitSystem,
                    onClick = { onOpenActivity(act.activityId) }
                )
            }
        }
    }
}
