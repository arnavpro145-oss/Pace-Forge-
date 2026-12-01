package com.example.data.repository

import android.util.Log
import com.example.domain.ActivityRecord
import com.example.domain.AiActivityAnalysis
import com.example.domain.ChatMessage
import com.example.domain.FitnessGoalType
import com.example.domain.Formatters
import com.example.domain.SportType
import com.example.domain.TrainingDayWorkout
import com.example.domain.TrainingPlan
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AiCoachRepository {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string("Concise 2-sentence performance overview based strictly on recorded data"),
            "paceOrSpeedAnalysis" to Schema.string("Analysis of pace or speed consistency and peaks"),
            "splitAnalysis" to Schema.string("Breakdown of split progression, negative/positive splits, or missing split note"),
            "durationDistanceAnalysis" to Schema.string("Evaluation of elapsed vs moving time and total distance"),
            "trends" to Schema.string("Comparison against recent recorded activities in the same sport"),
            "strengths" to Schema.array(Schema.string(), "2-3 specific strengths observed in the data"),
            "improvements" to Schema.array(Schema.string(), "2-3 specific, actionable improvements"),
            "recoverySuggestion" to Schema.string("Practical recovery guidance tailored to effort and duration"),
            "nextWorkoutRecommendation" to Schema.string("Concrete next workout recommendation")
        )
    )

    private val trainingPlanSchema = Schema.obj(
        properties = mapOf(
            "planTitle" to Schema.string("Clear title for the weekly training plan"),
            "coachRationale" to Schema.string("Brief explanation referencing the athlete's recent history and goal"),
            "weeklySchedule" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayOfWeek" to Schema.string("Day name, e.g. Monday"),
                        "workoutType" to Schema.string("Workout focus, e.g. Easy Aerobic Run, Tempo Intervals, Recovery Ride"),
                        "targetDistanceKm" to Schema.double("Target distance in km (0 for rest)"),
                        "targetDurationMin" to Schema.integer("Target duration in minutes"),
                        "targetIntensity" to Schema.string("Easy, Moderate, Threshold, or Rest"),
                        "notes" to Schema.string("Specific pacing or execution cues")
                    )
                ),
                description = "7-day or scheduled training days breakdown"
            )
        )
    )

    private val analysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
            }
        )
    }

    private val planModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = trainingPlanSchema
            }
        )
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are the PaceForge Personal Fitness Coach for Cycling, Running, and Walking ONLY.
                    STRICT GROUNDING RULES:
                    1. Use ONLY the verified activity history, splits, profile metrics, and active training plan provided in the prompt context.
                    2. NEVER invent, estimate, or hallucinate missing workouts, speeds, dates, or splits.
                    3. If the user asks about workouts or comparisons where data is missing or insufficient (for example fewer than 5 runs when asked to compare 5 runs), explicitly state exactly what recorded data exists and what is missing.
                    4. Respect the user's preferred units (Metric or Imperial) shown in context.
                    5. Keep advice concise, practical, encouraging, and focused strictly on Cycling, Running, and Walking.
                    """.trimIndent()
                )
            }
        )
    }

    /**
     * Deterministic free-operation analyzer that works 100% locally without AI or internet.
     */
    fun buildDeterministicAnalysis(
        activity: ActivityRecord,
        history: List<ActivityRecord>,
        unitSystem: UnitSystem
    ): AiActivityAnalysis {
        val distStr = Formatters.formatDistance(activity.distanceMeters, unitSystem)
        val movingStr = Formatters.formatDuration(activity.movingDurationMs)
        val primaryRate = Formatters.formatPrimaryRate(activity.avgSpeedMps, activity.sportType, unitSystem)
        val maxRate = Formatters.formatSpeed(activity.maxSpeedMps, unitSystem)

        val splitMsg = if (activity.splits.size >= 2) {
            val firstHalf = activity.splits.take(activity.splits.size / 2).map { it.avgSpeedMps }.average()
            val secondHalf = activity.splits.drop(activity.splits.size / 2).map { it.avgSpeedMps }.average()
            val fastest = activity.splits.maxByOrNull { it.avgSpeedMps }
            val trend = if (secondHalf > firstHalf * 1.02) "negative split (finished stronger)"
            else if (secondHalf < firstHalf * 0.96) "positive split (faded slightly late)"
            else "even pacing across splits"
            "Recorded ${activity.splits.size} splits with $trend. Fastest split #${fastest?.splitIndex ?: 1} at ${Formatters.formatPrimaryRate(fastest?.avgSpeedMps ?: 0.0, activity.sportType, unitSystem)}."
        } else {
            "Only ${activity.splits.size} full split recorded; record longer than 1 ${Formatters.distanceUnitLabel(unitSystem)} for detailed split pacing."
        }

        val sameSport = history.filter { it.sportType == activity.sportType && it.activityId != activity.activityId }
        val trendMsg = if (sameSport.isNotEmpty()) {
            val priorAvg = sameSport.take(5).map { it.avgSpeedMps }.average()
            val diffPct = ((activity.avgSpeedMps - priorAvg) / priorAvg.coerceAtLeast(0.1) * 100.0)
            val dir = if (diffPct >= 0) String.format(Locale.US, "+%.1f%% faster", diffPct)
            else String.format(Locale.US, "%.1f%% slower", -diffPct)
            "Compared to your last ${sameSport.take(5).size} ${activity.sportType.displayName.lowercase()} sessions, average speed was $dir."
        } else {
            "First recorded ${activity.sportType.displayName.lowercase()} session — completes your baseline for future comparisons."
        }

        val pauseSec = ((activity.elapsedDurationMs - activity.movingDurationMs) / 1000L).coerceAtLeast(0L)
        return AiActivityAnalysis(
            summary = "Completed $distStr in $movingStr moving time at $primaryRate (${activity.sportType.displayName}).",
            paceOrSpeedAnalysis = "Average rate was $primaryRate with a peak speed of $maxRate.",
            splitAnalysis = splitMsg,
            durationDistanceAnalysis = "Total distance $distStr; moving time $movingStr with ${pauseSec}s paused time.",
            trends = trendMsg,
            strengths = listOf(
                "Completed $distStr of ${activity.sportType.displayName.lowercase()}",
                if (pauseSec < 60) "High continuous effort with minimal pauses" else "Consistent active movement tracking"
            ),
            improvements = listOf(
                if (activity.splits.size < 2) "Extend next session past 1 full split to unlock split-by-split pacing"
                else "Keep early splits controlled to finish the final quarter strong"
            ),
            recoverySuggestion = "Hydrate, stretch calves and quads, and allow light recovery movement before your next intense session.",
            nextWorkoutRecommendation = "Next ${activity.sportType.displayName.lowercase()}: easy aerobic effort for ${(activity.movingDurationMs / 60_000L).coerceIn(20L, 60L)} min."
        )
    }

    suspend fun analyzeActivityWithGemini(
        activity: ActivityRecord,
        profile: UserProfile,
        recentHistory: List<ActivityRecord>
    ): Result<AiActivityAnalysis> {
        return try {
            val prompt = buildString {
                appendLine("Analyze this actual recorded workout strictly using the telemetry below. Do NOT invent any data.")
                appendLine("Athlete Profile: age=${profile.age}, weightKg=${profile.weightKg}, goal=${profile.fitnessGoalLabel}, units=${profile.unitSystem.name}")
                appendLine("Workout: sport=${activity.sportType.name}, title=${activity.title}")
                appendLine("Distance=${Formatters.formatDistance(activity.distanceMeters, profile.unitSystem)} (${activity.distanceMeters} m)")
                appendLine("MovingTime=${Formatters.formatDuration(activity.movingDurationMs)}, ElapsedTime=${Formatters.formatDuration(activity.elapsedDurationMs)}")
                appendLine("AvgRate=${Formatters.formatPrimaryRate(activity.avgSpeedMps, activity.sportType, profile.unitSystem)}, MaxSpeed=${Formatters.formatSpeed(activity.maxSpeedMps, profile.unitSystem)}")
                appendLine("ElevationGain=${activity.elevationGainMeters?.let { Formatters.formatElevation(it, profile.unitSystem) } ?: "Unavailable"}")
                appendLine("EstimatedCalories=${activity.estimatedCalories} kcal")
                appendLine("Splits (${activity.splits.size}):")
                activity.splits.take(30).forEach { s ->
                    appendLine("  Split #${s.splitIndex}: dist=${"%.0f".format(s.distanceMeters)}m, dur=${Formatters.formatDuration(s.durationMs)}, rate=${Formatters.formatPrimaryRate(s.avgSpeedMps, activity.sportType, profile.unitSystem)}")
                }
                val sameSportRecent = recentHistory.filter { it.activityId != activity.activityId && it.sportType == activity.sportType }.take(5)
                appendLine("Recent Same-Sport History (${sameSportRecent.size} sessions):")
                sameSportRecent.forEach { prev ->
                    appendLine("  ${formatDate(prev.startTimeMs)}: ${Formatters.formatDistance(prev.distanceMeters, profile.unitSystem)} in ${Formatters.formatDuration(prev.movingDurationMs)}, rate=${Formatters.formatPrimaryRate(prev.avgSpeedMps, prev.sportType, profile.unitSystem)}")
                }
            }
            val response = withTimeout(60_000L) {
                analysisModel.generateContent(prompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("Empty AI analysis response.")
            val parsed = AiActivityAnalysis.fromJsonString(rawJson)
                ?.takeIf { it.summary.isNotBlank() }
                ?: throw IllegalStateException("Unable to parse structured AI analysis.")
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI activity analysis timed out", e)
            Result.failure(IllegalStateException("Gemini analysis timed out after 60s. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI activity analysis failed", e)
            Result.failure(IllegalStateException(formatAiError(e), e))
        }
    }

    suspend fun generateWeeklyTrainingPlan(
        profile: UserProfile,
        sportType: SportType,
        goalType: FitnessGoalType,
        fitnessLevel: String,
        weeklyTargetKm: Double,
        availableDays: List<String>,
        preferredDurationMin: Int,
        recentActivities: List<ActivityRecord>
    ): Result<TrainingPlan> {
        return try {
            val sameSport = recentActivities.filter { it.sportType == sportType }.take(10)
            val recentWeeklyKm = sameSport.filter {
                System.currentTimeMillis() - it.startTimeMs <= 7L * 24 * 3600 * 1000L
            }.sumOf { it.distanceMeters / 1000.0 }
            val avgSpeed = sameSport.takeIf { it.isNotEmpty() }?.map { it.avgSpeedMps }?.average()

            val prompt = buildString {
                appendLine("Create a personalized weekly training plan for ${sportType.displayName} ONLY.")
                appendLine("Goal: ${goalType.label}")
                appendLine("Fitness Level: $fitnessLevel")
                appendLine("Weekly Target Distance: ${"%.1f".format(weeklyTargetKm)} km")
                appendLine("Available Training Days: ${availableDays.joinToString(", ")}")
                appendLine("Preferred Workout Duration: $preferredDurationMin minutes")
                appendLine("Athlete Profile: age=${profile.age}, weightKg=${profile.weightKg}")
                appendLine("Actual Recent 7-day ${sportType.displayName} Volume: ${"%.2f".format(recentWeeklyKm)} km across ${sameSport.size} recent sessions.")
                if (avgSpeed != null) {
                    appendLine("Actual Average Rate: ${Formatters.formatPrimaryRate(avgSpeed, sportType, profile.unitSystem)}")
                } else {
                    appendLine("Actual Average Rate: No prior ${sportType.displayName} sessions recorded yet; build a safe introductory progression.")
                }
                appendLine("Include workouts on the available days and Rest/Recovery on remaining days so all 7 days are clear.")
            }

            val response = withTimeout(60_000L) {
                planModel.generateContent(prompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("Empty training plan response.")
            val obj = JSONObject(rawJson)
            val title = obj.optString("planTitle", "${sportType.displayName} Plan").ifBlank { "${sportType.displayName} Plan" }
            val rationale = obj.optString("coachRationale", "")
            val daysArr = obj.optJSONArray("weeklySchedule")
            val schedule = buildList {
                if (daysArr != null) {
                    for (i in 0 until daysArr.length()) {
                        val item = daysArr.getJSONObject(i)
                        add(
                            TrainingDayWorkout(
                                dayOfWeek = item.optString("dayOfWeek", "Day ${i + 1}"),
                                workoutType = item.optString("workoutType", "Easy Session"),
                                targetDistanceKm = item.optDouble("targetDistanceKm", 0.0),
                                targetDurationMin = item.optInt("targetDurationMin", preferredDurationMin),
                                targetIntensity = item.optString("targetIntensity", "Moderate"),
                                notes = item.optString("notes", "")
                            )
                        )
                    }
                }
            }
            if (schedule.isEmpty()) {
                throw IllegalStateException("Gemini returned an empty training schedule. Please retry.")
            }
            Result.success(
                TrainingPlan(
                    planId = UUID.randomUUID().toString(),
                    userId = profile.userId,
                    sportType = sportType,
                    goalType = goalType,
                    weeklyTargetKm = weeklyTargetKm,
                    availableDays = availableDays,
                    preferredDurationMin = preferredDurationMin,
                    fitnessLevel = fitnessLevel,
                    planTitle = title,
                    coachRationale = rationale,
                    weeklySchedule = schedule,
                    active = true
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Training plan generation timed out", e)
            Result.failure(IllegalStateException("Training plan request timed out after 60s. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Training plan generation failed", e)
            Result.failure(IllegalStateException(formatAiError(e), e))
        }
    }

    fun streamActivityChatResponse(
        question: String,
        history: List<ChatMessage>,
        profile: UserProfile,
        activities: List<ActivityRecord>,
        activePlan: TrainingPlan?
    ): Flow<String> = flow {
        val groundedDossier = buildGroundedUserDossier(profile, activities, activePlan)
        val cleanHistory = sanitizeChatHistory(history)
        val priorTurns = cleanHistory.map { msg ->
            content(role = if (msg.role == "user") "user" else "model") {
                text(msg.content)
            }
        }
        val chat = chatModel.startChat(history = priorTurns)
        val fullPrompt = """
            [VERIFIED USER FITNESS DATA DOSSIER — DO NOT INVENT ANY OTHER NUMBERS]
            $groundedDossier
            [USER QUESTION]
            $question
        """.trimIndent()

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val part = chunk.text.orEmpty()
                    if (part.isNotEmpty()) {
                        accumulated.append(part)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                // Fallback to unary sendMessage in case streaming chunks were empty
                val unary = withTimeout(30_000L) {
                    chat.sendMessage(fullPrompt)
                }
                val unaryText = unary.text.orEmpty()
                if (unaryText.isNotBlank()) {
                    accumulated.append(unaryText)
                    emit(unaryText)
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response. Please retry.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI chat timed out", e)
            throw IllegalStateException("AI Coach timed out after 60s. Please retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI chat failed", e)
            throw IllegalStateException(formatAiError(e), e)
        }
    }

    private fun buildGroundedUserDossier(
        profile: UserProfile,
        activities: List<ActivityRecord>,
        activePlan: TrainingPlan?
    ): String = buildString {
        appendLine("Athlete: ${profile.name} (@${profile.username}), age=${profile.age}, weightKg=${profile.weightKg}")
        appendLine("Preferred Sport: ${profile.preferredActivity.displayName}, Goal: ${profile.fitnessGoalLabel}, Weekly Target: ${profile.weeklyTargetKm} km, Monthly Target: ${profile.monthlyTargetKm} km, Display Units: ${profile.unitSystem.name}")
        appendLine("Total Recorded Activities: ${activities.size}")
        if (activities.isEmpty()) {
            appendLine("NO ACTIVITIES RECORDED YET. Explicitly tell the user what activity data is missing if they ask for comparisons, pace trends, or fastest km.")
        } else {
            SportType.entries.forEach { sport ->
                val bySport = activities.filter { it.sportType == sport }
                if (bySport.isNotEmpty()) {
                    val totalKm = bySport.sumOf { it.distanceMeters } / 1000.0
                    val avgSpd = bySport.map { it.avgSpeedMps }.average()
                    appendLine("Summary [${sport.displayName}]: count=${bySport.size}, totalDist=${"%.2f".format(totalKm)} km, avgRate=${Formatters.formatPrimaryRate(avgSpd, sport, profile.unitSystem)}")
                }
            }
            appendLine("Recent 15 Activities (newest first):")
            activities.take(15).forEachIndexed { idx, act ->
                val splitsDesc = if (act.splits.isEmpty()) "none"
                else act.splits.take(10).joinToString("; ") { s ->
                    "#${s.splitIndex}:${Formatters.formatPrimaryRate(s.avgSpeedMps, act.sportType, profile.unitSystem)}"
                }
                appendLine("${idx + 1}. [${formatDate(act.startTimeMs)}] ${act.sportType.displayName} \"${act.title}\" | dist=${Formatters.formatDistance(act.distanceMeters, profile.unitSystem)} | moving=${Formatters.formatDuration(act.movingDurationMs)} | elapsed=${Formatters.formatDuration(act.elapsedDurationMs)} | avg=${Formatters.formatPrimaryRate(act.avgSpeedMps, act.sportType, profile.unitSystem)} | max=${Formatters.formatSpeed(act.maxSpeedMps, profile.unitSystem)} | elev=${act.elevationGainMeters?.let { Formatters.formatElevation(it, profile.unitSystem) } ?: "N/A"} | estCal=${act.estimatedCalories} | splits=[$splitsDesc]")
            }
        }
        if (activePlan != null) {
            appendLine("Active Weekly Plan: \"${activePlan.planTitle}\" (${activePlan.sportType.displayName}, ${activePlan.weeklyTargetKm} km/wk)")
            activePlan.weeklySchedule.forEach { d ->
                appendLine("  ${d.dayOfWeek}: ${d.workoutType} (${d.targetDistanceKm} km, ${d.targetDurationMin} min, ${d.targetIntensity})")
            }
        } else {
            appendLine("Active Weekly Plan: None generated yet.")
        }
    }

    private fun formatDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return sdf.format(Date(epochMs))
    }

    companion object {
        private const val TAG = "AiCoachRepo"

        /**
         * Ensures chat history passed to Gemini startChat() strictly alternates
         * user -> model -> user -> model, starts with user, and ends with model
         * (dropping any dangling unanswered user prompts from prior failed turns).
         */
        fun sanitizeChatHistory(history: List<ChatMessage>, maxMessages: Int = 12): List<ChatMessage> {
            val recent = history.filter { it.content.isNotBlank() }.takeLast(maxMessages)
            val alternating = mutableListOf<ChatMessage>()
            for (msg in recent) {
                val normalizedRole = if (msg.role == "user") "user" else "model"
                if (alternating.isEmpty()) {
                    if (normalizedRole == "user") {
                        alternating.add(msg.copy(role = "user"))
                    }
                } else {
                    val lastRole = alternating.last().role
                    if (normalizedRole != lastRole) {
                        alternating.add(msg.copy(role = normalizedRole))
                    } else if (normalizedRole == "user") {
                        // Replace consecutive unanswered user prompt with the newer one
                        alternating[alternating.lastIndex] = msg.copy(role = "user")
                    }
                }
            }
            if (alternating.lastOrNull()?.role == "user") {
                alternating.removeAt(alternating.lastIndex)
            }
            return alternating
        }

        fun formatAiError(error: Throwable): String {
            val traceText = generateSequence(error) { it.cause }
                .flatMap { listOfNotNull(it::class.java.simpleName, it.localizedMessage, it.message) }
                .joinToString(" | ")
            val lower = traceText.lowercase()
            return when {
                "403" in lower || "appcheck" in lower || "app check" in lower || "attestation" in lower || "permission_denied" in lower ->
                    "Cloud AI authorization error (App Check / HTTP 403). Check your network & Firebase App Check setup, then tap Retry. (${error.localizedMessage ?: "403"})"
                "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                    "Gemini AI rate limit or quota reached. Wait a moment and tap Retry."
                "unknownhost" in lower || "unable to resolve host" in lower || "connectexception" in lower || "sockettimeout" in lower || "network" in lower || "unavailable" in lower || "timeout" in lower ->
                    "Network error reaching Gemini AI. Check your internet connection and tap Retry."
                else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Cloud AI request failed. Tap Retry to try again."
            }
        }
    }
}
