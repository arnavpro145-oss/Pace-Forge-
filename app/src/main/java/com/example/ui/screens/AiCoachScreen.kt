package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.domain.ChatMessage
import com.example.domain.FitnessGoalType
import com.example.domain.SportType
import com.example.domain.TrainingPlan
import com.example.domain.UserProfile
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
import com.example.ui.theme.SteelSurface
import com.example.ui.viewmodel.AiTaskState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCoachScreen(
    profile: UserProfile?,
    settings: AppSettings,
    messages: List<ChatMessage>,
    activePlan: TrainingPlan?,
    chatState: AiTaskState,
    planState: AiTaskState,
    onBack: () -> Unit,
    onSendChat: (String) -> Unit,
    onRetryChat: () -> Unit,
    onClearChat: () -> Unit,
    onEnableAi: () -> Unit,
    onRetryPlan: () -> Unit,
    onGeneratePlan: (
        sportType: SportType,
        goalType: FitnessGoalType,
        fitnessLevel: String,
        weeklyTargetKm: Double,
        availableDays: List<String>,
        preferredDurationMin: Int
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Chat, 1 = Training Plan

    Scaffold(
        containerColor = ObsidianCarbon,
        topBar = {
            TopAppBar(
                title = { Text("PaceForge AI Coach") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (selectedTab == 0 && messages.isNotEmpty()) {
                        IconButton(onClick = onClearChat, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear chat", tint = SlateMuted)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ForgedSlate)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab, containerColor = ForgedSlate, contentColor = ForgeEmber) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Activity Chat") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Training Plan") })
            }

            if (selectedTab == 0) {
                AiChatTab(
                    settings = settings,
                    messages = messages,
                    chatState = chatState,
                    onSendChat = onSendChat,
                    onRetryChat = onRetryChat,
                    onEnableAi = onEnableAi
                )
            } else {
                TrainingPlanTab(
                    profile = profile,
                    settings = settings,
                    activePlan = activePlan,
                    planState = planState,
                    onEnableAi = onEnableAi,
                    onRetryPlan = onRetryPlan,
                    onGeneratePlan = onGeneratePlan
                )
            }
        }
    }
}

@Composable
private fun AiChatTab(
    settings: AppSettings,
    messages: List<ChatMessage>,
    chatState: AiTaskState,
    onSendChat: (String) -> Unit,
    onRetryChat: () -> Unit,
    onEnableAi: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = chatState is AiTaskState.Loading || chatState is AiTaskState.Streaming
    val suggestedPrompts = remember {
        listOf(
            "Why was my pace slower today?",
            "Compare my last five runs.",
            "How has my cycling speed improved this month?",
            "What should my next workout be?",
            "Am I improving my endurance?",
            "Analyse my fastest kilometre."
        )
    }

    LaunchedEffect(messages.size, chatState) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!settings.aiAssistantEnabled) {
            Surface(
                color = ForgedSlate,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI Assistant is off (Free Offline Mode). Enable it to chat with Gemini AI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onEnableAi) {
                        Text("Enable AI", color = ForgeEmber)
                    }
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(suggestedPrompts) { prompt ->
                AssistChip(
                    onClick = { onSendChat(prompt) },
                    enabled = !isBusy,
                    label = { Text(prompt, maxLines = 1) }
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && chatState is AiTaskState.Idle) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricVolt)
                                Spacer(Modifier.width(8.dp))
                                Text("Grounded Activity Chat", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Ask anything about your Cycling, Running, or Walking sessions. Gemini retrieves your real workout records and never invents missing stats.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        color = if (isUser) ForgeEmber else ForgedSlate,
                        shape = RoundedCornerShape(16.dp),
                        border = if (isUser) null else androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Text(
                            text = msg.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (chatState is AiTaskState.Streaming) {
                item {
                    Surface(
                        color = ForgedSlate,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyanPulse.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Text(
                            text = chatState.text,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (chatState is AiTaskState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyanPulse)
                        Spacer(Modifier.width(8.dp))
                        Text("Retrieving your activity records…", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    }
                }
            }
        }

        if (chatState is AiTaskState.Error) {
            Surface(
                color = CrimsonAlertSoft,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chatState.message,
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onRetryChat,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(40.dp).testTag("ai_chat_retry_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry")
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForgedSlate)
                .border(1.dp, SteelBorder)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask about your workouts…") },
                modifier = Modifier.weight(1f).testTag("ai_chat_input"),
                maxLines = 3
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val q = input
                    input = ""
                    onSendChat(q)
                },
                enabled = input.isNotBlank() && !isBusy,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = ForgeEmber)
            }
        }
    }
}

@Composable
private fun TrainingPlanTab(
    profile: UserProfile?,
    settings: AppSettings,
    activePlan: TrainingPlan?,
    planState: AiTaskState,
    onEnableAi: () -> Unit,
    onRetryPlan: () -> Unit,
    onGeneratePlan: (
        sportType: SportType,
        goalType: FitnessGoalType,
        fitnessLevel: String,
        weeklyTargetKm: Double,
        availableDays: List<String>,
        preferredDurationMin: Int
    ) -> Unit
) {
    var sport by remember(profile?.userId) { mutableStateOf(profile?.preferredActivity ?: SportType.RUNNING) }
    var goal by remember(profile?.userId) { mutableStateOf(profile?.fitnessGoalType ?: FitnessGoalType.RUN_5K) }
    var level by remember { mutableStateOf("Intermediate") }
    var weeklyKm by remember(profile?.userId) { mutableFloatStateOf((profile?.weeklyTargetKm ?: 25.0).toFloat()) }
    var durationMin by remember { mutableFloatStateOf(40f) }
    val days = remember { mutableStateListOf("MON", "WED", "FRI", "SUN") }
    val allDays = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!settings.aiAssistantEnabled) {
            Surface(
                color = ForgedSlate,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gemini AI is disabled in Settings. Enable it to generate a personalized training plan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onEnableAi) {
                        Text("Enable AI", color = ForgeEmber)
                    }
                }
            }
        }

        if (planState is AiTaskState.Success) {
            Surface(color = EmeraldLockSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = planState.message,
                    color = EmeraldLock,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (activePlan != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ForgedSlate),
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, sportColor(activePlan.sportType))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Active Plan: ${activePlan.planTitle}", style = MaterialTheme.typography.titleLarge)
                    Text(activePlan.coachRationale, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    activePlan.weeklySchedule.forEach { d ->
                        Surface(color = SteelSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${d.dayOfWeek} • ${d.workoutType}", style = MaterialTheme.typography.titleMedium)
                                    Text("${d.targetDurationMin} min", style = MaterialTheme.typography.labelMedium, color = ElectricVolt)
                                }
                                if (d.notes.isNotBlank()) {
                                    Text(d.notes, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = ForgedSlate),
            shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Build Weekly Training Plan", style = MaterialTheme.typography.titleLarge)

                Text("Sport", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SportType.entries.forEach { sp ->
                        FilterChip(selected = sport == sp, onClick = { sport = sp }, label = { Text(sp.displayName) })
                    }
                }

                Text("Goal", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FitnessGoalType.entries) { g ->
                        FilterChip(selected = goal == g, onClick = { goal = g }, label = { Text(g.label) })
                    }
                }

                Text("Fitness Level", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Beginner", "Intermediate", "Advanced").forEach { lv ->
                        FilterChip(selected = level == lv, onClick = { level = lv }, label = { Text(lv) })
                    }
                }

                Text("Weekly Volume Target: ${weeklyKm.roundToInt()} km", style = MaterialTheme.typography.labelLarge)
                Slider(value = weeklyKm, onValueChange = { weeklyKm = it }, valueRange = 5f..250f)

                Text("Preferred Session Duration: ${durationMin.roundToInt()} min", style = MaterialTheme.typography.labelLarge)
                Slider(value = durationMin, onValueChange = { durationMin = it }, valueRange = 15f..120f)

                Text("Available Training Days", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allDays) { day ->
                        val selected = day in days
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected && days.size > 1) days.remove(day)
                                else if (!selected) days.add(day)
                            },
                            label = { Text(day) }
                        )
                    }
                }

                if (planState is AiTaskState.Error) {
                    Surface(color = CrimsonAlertSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(planState.message, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                            Button(
                                onClick = onRetryPlan,
                                enabled = settings.aiAssistantEnabled,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = Color.White),
                                modifier = Modifier.height(40.dp).testTag("retry_training_plan_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry Plan")
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onGeneratePlan(sport, goal, level, weeklyKm.toDouble(), days.toList(), durationMin.roundToInt())
                    },
                    enabled = settings.aiAssistantEnabled && planState !is AiTaskState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("generate_training_plan_button")
                ) {
                    if (planState is AiTaskState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Generate Personalized Plan")
                    }
                }
            }
        }
    }
}
