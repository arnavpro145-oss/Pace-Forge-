package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ActivityRecord
import com.example.domain.Formatters
import com.example.domain.SportType
import com.example.domain.TrainingPlan
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.example.ui.components.ActivitySummaryCard
import com.example.ui.components.MetricMiniBlock
import com.example.ui.components.WeeklyVolumeBarChart
import com.example.ui.components.sportColor
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgedSlate
import com.example.ui.theme.ObsidianCarbon
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class DateRangeFilter(val label: String, val days: Int?) {
    DAYS_7("7D", 7),
    DAYS_30("30D", 30),
    DAYS_90("90D", 90),
    ALL("All", null)
}

@Composable
fun ProgressScreen(
    profile: UserProfile?,
    allActivities: List<ActivityRecord>,
    pagedActivities: List<ActivityRecord>,
    hasMorePaged: Boolean,
    activePlan: TrainingPlan?,
    onLoadMore: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenAiCoach: () -> Unit
) {
    val unitSystem = profile?.unitSystem ?: UnitSystem.METRIC
    var sportFilter by remember { mutableStateOf<SportType?>(null) }
    var dateFilter by remember { mutableStateOf(DateRangeFilter.DAYS_30) }

    val nowMs = System.currentTimeMillis()
    val filtered = remember(allActivities, sportFilter, dateFilter) {
        val cutoff = dateFilter.days?.let { nowMs - it.toLong() * 24 * 3600 * 1000L } ?: 0L
        allActivities.filter { act ->
            (sportFilter == null || act.sportType == sportFilter) && act.startTimeMs >= cutoff
        }
    }

    val totalDistanceMeters = remember(filtered) { filtered.sumOf { it.distanceMeters } }
    val totalMovingMs = remember(filtered) { filtered.sumOf { it.movingDurationMs } }
    val avgSpeed = remember(filtered) {
        if (totalMovingMs > 1000L) totalDistanceMeters / (totalMovingMs / 1000.0) else 0.0
    }

    val weeklyDistKm = remember(allActivities) {
        val cutoff7 = nowMs - 7L * 24 * 3600 * 1000L
        allActivities.filter { it.startTimeMs >= cutoff7 }.sumOf { it.distanceMeters } / 1000.0
    }
    val monthlyDistKm = remember(allActivities) {
        val cutoff30 = nowMs - 30L * 24 * 3600 * 1000L
        allActivities.filter { it.startTimeMs >= cutoff30 }.sumOf { it.distanceMeters } / 1000.0
    }

    // 7-day volume bars
    val dailyBars = remember(filtered) {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("EEE", Locale.US)
        (6 downTo 0).map { offset ->
            cal.timeInMillis = nowMs - offset.toLong() * 24 * 3600 * 1000L
            val dayKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(cal.time)
            val label = sdf.format(cal.time)
            val km = filtered.filter {
                SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(it.startTimeMs)) == dayKey
            }.sumOf { it.distanceMeters } / 1000.0
            label to km.toFloat()
        }
    }

    // Monthly training calendar days (current month)
    val activeDayNumbers = remember(allActivities) {
        val cal = Calendar.getInstance()
        val curMonth = cal.get(Calendar.MONTH)
        val curYear = cal.get(Calendar.YEAR)
        allActivities.mapNotNull { act ->
            val c = Calendar.getInstance().apply { timeInMillis = act.startTimeMs }
            if (c.get(Calendar.MONTH) == curMonth && c.get(Calendar.YEAR) == curYear) {
                c.get(Calendar.DAY_OF_MONTH)
            } else null
        }.toSet()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Training Dashboard", style = MaterialTheme.typography.headlineLarge)
        }

        // Sport & Date Range Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = sportFilter == null,
                            onClick = { sportFilter = null },
                            label = { Text("All Sports") },
                            modifier = Modifier.testTag("filter_sport_all")
                        )
                    }
                    items(SportType.entries) { sp ->
                        FilterChip(
                            selected = sportFilter == sp,
                            onClick = { sportFilter = sp },
                            label = { Text(sp.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = sportColor(sp).copy(alpha = 0.25f),
                                selectedLabelColor = sportColor(sp)
                            ),
                            modifier = Modifier.testTag("filter_sport_${sp.name.lowercase()}")
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateRangeFilter.entries.forEach { range ->
                        FilterChip(
                            selected = dateFilter == range,
                            onClick = { dateFilter = range },
                            label = { Text(range.label) },
                            modifier = Modifier.testTag("filter_range_${range.label.lowercase()}")
                        )
                    }
                }
            }
        }

        // Totals Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "${sportFilter?.displayName ?: "All Sports"} • ${dateFilter.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = sportFilter?.let { sportColor(it) } ?: ForgeEmber
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricMiniBlock("Distance", Formatters.formatDistance(totalDistanceMeters, unitSystem))
                        MetricMiniBlock("Time", Formatters.formatDuration(totalMovingMs))
                        MetricMiniBlock("Workouts", "${filtered.size}")
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Avg Speed: ${Formatters.formatSpeed(avgSpeed, unitSystem)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
            }
        }

        // Weekly & Monthly Goal Progress
        item {
            val wTarget = (profile?.weeklyTargetKm ?: 25.0).coerceAtLeast(1.0)
            val mTarget = (profile?.monthlyTargetKm ?: 100.0).coerceAtLeast(1.0)
            val wProg = (weeklyDistKm / wTarget).toFloat().coerceIn(0f, 1f)
            val mProg = (monthlyDistKm / mTarget).toFloat().coerceIn(0f, 1f)

            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Goal Progress", style = MaterialTheme.typography.titleLarge)
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Weekly Target", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${Formatters.formatDistance(weeklyDistKm * 1000.0, unitSystem)} / ${Formatters.formatDistance(wTarget * 1000.0, unitSystem)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ForgeEmber
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { wProg },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = ForgeEmber,
                            trackColor = SteelSurface
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Monthly Target", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${Formatters.formatDistance(monthlyDistKm * 1000.0, unitSystem)} / ${Formatters.formatDistance(mTarget * 1000.0, unitSystem)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricVolt
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { mProg },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = ElectricVolt,
                            trackColor = SteelSurface
                        )
                    }
                }
            }
        }

        // 7-Day Performance Bar Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Last 7 Days Distance Trend", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    WeeklyVolumeBarChart(
                        values = dailyBars,
                        accentColor = sportFilter?.let { sportColor(it) } ?: ForgeEmber,
                        modifier = Modifier.fillMaxWidth().height(120.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        dailyBars.forEach { (dayLabel, _) ->
                            Text(dayLabel, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                    }
                }
            }
        }

        // Per-Sport Breakdown (Cycling, Running, Walking)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sport Breakdown", style = MaterialTheme.typography.titleLarge)
                    SportType.entries.forEach { sp ->
                        val items = filtered.filter { it.sportType == sp }
                        val dist = items.sumOf { it.distanceMeters }
                        val dur = items.sumOf { it.movingDurationMs }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sp.displayName, style = MaterialTheme.typography.titleMedium, color = sportColor(sp))
                            Text(
                                text = "${items.size}x • ${Formatters.formatDistance(dist, unitSystem)} • ${Formatters.formatDuration(dur)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Personal Records (Real Recorded Data Only)
        item {
            val longest = allActivities.maxByOrNull { it.distanceMeters }
            val fastestPeak = allActivities.maxByOrNull { it.maxSpeedMps }
            val longestDur = allActivities.maxByOrNull { it.movingDurationMs }
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ElectricVolt)
                        Spacer(Modifier.width(8.dp))
                        Text("Personal Records", style = MaterialTheme.typography.titleLarge)
                    }
                    if (allActivities.isEmpty()) {
                        Text("Complete activities to unlock your real personal records.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    } else {
                        RecordRow("Longest Distance", longest?.let { "${Formatters.formatDistance(it.distanceMeters, unitSystem)} (${it.sportType.displayName})" } ?: "--")
                        RecordRow("Peak Speed", fastestPeak?.let { "${Formatters.formatSpeed(it.maxSpeedMps, unitSystem)} (${it.sportType.displayName})" } ?: "--")
                        RecordRow("Longest Duration", longestDur?.let { "${Formatters.formatDuration(it.movingDurationMs)} (${it.sportType.displayName})" } ?: "--")
                    }
                }
            }
        }

        // Monthly Training Calendar
        item {
            val cal = Calendar.getInstance()
            val monthName = SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Training Calendar • $monthName", style = MaterialTheme.typography.titleLarge)
                    val rows = (1..daysInMonth).chunked(7)
                    rows.forEach { weekDays ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            weekDays.forEach { day ->
                                val active = day in activeDayNumbers
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) EmeraldLock.copy(alpha = 0.25f) else SteelSurface)
                                        .border(1.dp, if (active) EmeraldLock else SteelBorder, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) EmeraldLock else SlateMuted
                                    )
                                }
                            }
                            repeat(7 - weekDays.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // AI Training Plan & Recommendations Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyanPulse.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanPulse)
                        Spacer(Modifier.width(8.dp))
                        Text(activePlan?.planTitle ?: "AI Training Plan & Recommendations", style = MaterialTheme.typography.titleLarge)
                    }
                    if (activePlan != null) {
                        Text(activePlan.coachRationale, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                        activePlan.weeklySchedule.take(3).forEach { day ->
                            Text(
                                text = "• ${day.dayOfWeek}: ${day.workoutType} (${day.targetDurationMin} min)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        Text(
                            text = "Generate a personalized Cycling, Running, or Walking plan powered by Gemini AI based on your recorded history.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                    Button(
                        onClick = onOpenAiCoach,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPulse, contentColor = ObsidianCarbon),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("progress_open_ai_coach_button")
                    ) {
                        Text(if (activePlan != null) "Open AI Coach & Full Plan" else "Generate Training Plan / Ask AI", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Paginated Activity History
        item {
            Text("Activity History", style = MaterialTheme.typography.titleLarge)
        }
        items(pagedActivities, key = { "page_${it.activityId}" }) { act ->
            ActivitySummaryCard(
                activity = act,
                unitSystem = unitSystem,
                onClick = { onOpenActivity(act.activityId) }
            )
        }
        if (hasMorePaged && pagedActivities.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = onLoadMore,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("load_more_activities_button")
                ) {
                    Text("Load More Activities")
                }
            }
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
