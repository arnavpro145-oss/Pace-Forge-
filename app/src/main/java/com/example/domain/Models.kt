package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

enum class SportType(val displayName: String) {
    CYCLING("Cycling"),
    RUNNING("Running"),
    WALKING("Walking");

    companion object {
        fun fromRaw(raw: String?): SportType =
            entries.firstOrNull { it.name == raw } ?: RUNNING
    }
}

enum class UnitSystem(val displayName: String) {
    METRIC("Metric (km)"),
    IMPERIAL("Imperial (mi)");

    companion object {
        fun fromRaw(raw: String?): UnitSystem =
            entries.firstOrNull { it.name == raw } ?: METRIC
    }
}

enum class FitnessGoalType(val label: String, val defaultSport: SportType) {
    RUN_5K("Run 5 km", SportType.RUNNING),
    RUN_10K("Run 10 km", SportType.RUNNING),
    IMPROVE_RUN_PACE("Improve Running Pace", SportType.RUNNING),
    CYCLE_DISTANCE("Cycle Target Distance", SportType.CYCLING),
    IMPROVE_CYCLE_SPEED("Improve Cycling Speed", SportType.CYCLING),
    WEEKLY_WALK_DISTANCE("Weekly Walking Distance", SportType.WALKING),
    GENERAL_ENDURANCE("Build General Endurance", SportType.RUNNING);

    companion object {
        fun fromRaw(raw: String?): FitnessGoalType =
            entries.firstOrNull { it.name == raw } ?: GENERAL_ENDURANCE
    }
}

enum class MapVisualStyle(val displayName: String) {
    DARK_ATHLETIC("Dark Athletic"),
    NORMAL("Standard"),
    TERRAIN("Terrain"),
    SATELLITE("Satellite");

    companion object {
        fun fromRaw(raw: String?): MapVisualStyle =
            entries.firstOrNull { it.name == raw } ?: DARK_ATHLETIC
    }
}

enum class MapEnginePreference(val displayName: String) {
    AUTO("Auto (Recommended)"),
    OPENSTREETMAP("OpenStreetMap (Free)"),
    GOOGLE_MAPS("Google Maps (API Key)");

    companion object {
        fun fromRaw(raw: String?): MapEnginePreference =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): SyncStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class GpsSignalQuality(val label: String) {
    SEARCHING("Searching GPS"),
    POOR("Weak Signal"),
    FAIR("Fair Signal"),
    STRONG("Strong GPS")
}

data class UserProfile(
    val userId: String = "",
    val name: String = "",
    val username: String = "",
    val photoUri: String? = null,
    val age: Int = 28,
    val weightKg: Double = 70.0,
    val preferredActivity: SportType = SportType.RUNNING,
    val fitnessGoalType: FitnessGoalType = FitnessGoalType.RUN_5K,
    val fitnessGoalLabel: String = FitnessGoalType.RUN_5K.label,
    val weeklyTargetKm: Double = 25.0,
    val monthlyTargetKm: Double = 100.0,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val autoPauseEnabled: Boolean = true,
    val autoPauseSensitivity: Double = 0.40,
    val manualAutoPauseRunningMps: Double = 0.0,
    val manualAutoPauseCyclingMps: Double = 0.0,
    val manualAutoPauseWalkingMps: Double = 0.0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class TrackPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double? = null,
    val speedMps: Double = 0.0,
    val accuracyMeters: Float = 0f,
    val timestampMs: Long = 0L,
    val isPausedPoint: Boolean = false
)

data class SplitMetric(
    val splitIndex: Int,
    val distanceMeters: Double,
    val durationMs: Long,
    val avgSpeedMps: Double,
    val elevationDeltaMeters: Double = 0.0
)

data class ActivityRecord(
    val activityId: String,
    val userId: String,
    val sportType: SportType,
    val title: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val distanceMeters: Double,
    val elapsedDurationMs: Long,
    val movingDurationMs: Long,
    val avgSpeedMps: Double,
    val maxSpeedMps: Double,
    val elevationGainMeters: Double?,
    val estimatedCalories: Int,
    val trackPoints: List<TrackPoint>,
    val splits: List<SplitMetric>,
    val aiAnalysisSummary: String? = null,
    val aiAnalysis: AiActivityAnalysis? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

data class AiActivityAnalysis(
    val summary: String,
    val paceOrSpeedAnalysis: String,
    val splitAnalysis: String,
    val durationDistanceAnalysis: String,
    val trends: String,
    val strengths: List<String>,
    val improvements: List<String>,
    val recoverySuggestion: String,
    val nextWorkoutRecommendation: String
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("summary", summary)
        obj.put("paceOrSpeedAnalysis", paceOrSpeedAnalysis)
        obj.put("splitAnalysis", splitAnalysis)
        obj.put("durationDistanceAnalysis", durationDistanceAnalysis)
        obj.put("trends", trends)
        obj.put("strengths", JSONArray(strengths))
        obj.put("improvements", JSONArray(improvements))
        obj.put("recoverySuggestion", recoverySuggestion)
        obj.put("nextWorkoutRecommendation", nextWorkoutRecommendation)
        return obj.toString()
    }

    companion object {
        fun fromJsonString(raw: String?): AiActivityAnalysis? {
            if (raw.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(raw)
                val strengthsArr = obj.optJSONArray("strengths") ?: JSONArray()
                val improvementsArr = obj.optJSONArray("improvements") ?: JSONArray()
                AiActivityAnalysis(
                    summary = obj.optString("summary", ""),
                    paceOrSpeedAnalysis = obj.optString("paceOrSpeedAnalysis", ""),
                    splitAnalysis = obj.optString("splitAnalysis", ""),
                    durationDistanceAnalysis = obj.optString("durationDistanceAnalysis", ""),
                    trends = obj.optString("trends", ""),
                    strengths = (0 until strengthsArr.length()).map { strengthsArr.getString(it) },
                    improvements = (0 until improvementsArr.length()).map { improvementsArr.getString(it) },
                    recoverySuggestion = obj.optString("recoverySuggestion", ""),
                    nextWorkoutRecommendation = obj.optString("nextWorkoutRecommendation", "")
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class ElevationPoint(
    val distanceMeters: Double,
    val elevationMeters: Double
)

data class SavedRoute(
    val routeId: String,
    val userId: String,
    val name: String,
    val sportType: SportType,
    val distanceMeters: Double,
    val waypoints: List<TrackPoint>,
    val elevationProfile: List<ElevationPoint> = emptyList(),
    val favorite: Boolean = false,
    val sourceActivityId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class TrainingDayWorkout(
    val dayOfWeek: String,
    val workoutType: String,
    val targetDistanceKm: Double,
    val targetDurationMin: Int,
    val targetIntensity: String,
    val notes: String
)

data class TrainingPlan(
    val planId: String,
    val userId: String,
    val sportType: SportType,
    val goalType: FitnessGoalType,
    val weeklyTargetKm: Double,
    val availableDays: List<String>,
    val preferredDurationMin: Int,
    val fitnessLevel: String,
    val planTitle: String,
    val coachRationale: String,
    val weeklySchedule: List<TrainingDayWorkout>,
    val active: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" or "model"
    val content: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AutoPauseCalibration(
    val sportType: SportType,
    val thresholdMps: Double,
    val isAdaptiveFromLastTwo: Boolean,
    val basedOnActivityCount: Int,
    val recentAverageSpeedMps: Double?,
    val sensitivityRatio: Double,
    val isManualOverride: Boolean
)

data class LiveTrackingState(
    val activityId: String? = null,
    val sportType: SportType = SportType.RUNNING,
    val isRecording: Boolean = false,
    val isManuallyPaused: Boolean = false,
    val isAutoPaused: Boolean = false,
    val hasRecoverableSession: Boolean = false,
    val distanceMeters: Double = 0.0,
    val elapsedDurationMs: Long = 0L,
    val movingDurationMs: Long = 0L,
    val currentSpeedMps: Double = 0.0,
    val avgSpeedMps: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val elevationGainMeters: Double? = null,
    val estimatedCalories: Int = 0,
    val gpsAccuracyMeters: Float? = null,
    val gpsQuality: GpsSignalQuality = GpsSignalQuality.SEARCHING,
    val currentLocation: TrackPoint? = null,
    val trackPoints: List<TrackPoint> = emptyList(),
    val splits: List<SplitMetric> = emptyList(),
    val autoPauseCalibration: AutoPauseCalibration? = null
) {
    val isPaused: Boolean get() = isManuallyPaused || isAutoPaused
}
