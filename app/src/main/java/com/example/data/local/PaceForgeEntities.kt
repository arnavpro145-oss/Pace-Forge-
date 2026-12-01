package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val name: String,
    val username: String,
    val photoUri: String?,
    val age: Int,
    val weightKg: Double,
    val preferredActivity: String,
    val fitnessGoalType: String,
    val fitnessGoalLabel: String,
    val weeklyTargetKm: Double,
    val monthlyTargetKm: Double,
    val unitSystem: String,
    val autoPauseEnabled: Boolean,
    val autoPauseSensitivity: Double,
    val manualAutoPauseRunningMps: Double,
    val manualAutoPauseCyclingMps: Double,
    val manualAutoPauseWalkingMps: Double,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(
    tableName = "activities",
    indices = [Index(value = ["userId", "startTimeMs"]), Index(value = ["userId", "sportType", "startTimeMs"])]
)
data class ActivityEntity(
    @PrimaryKey val activityId: String,
    val userId: String,
    val sportType: String,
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
    val encodedPolyline: String,
    val splitsJson: String,
    val aiAnalysisSummary: String?,
    val aiAnalysisJson: String?,
    val syncStatus: String
)

@Entity(
    tableName = "track_points",
    indices = [Index(value = ["activityId", "sequenceIndex"])]
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: String,
    val userId: String,
    val sequenceIndex: Int,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val speedMps: Double,
    val accuracyMeters: Float,
    val timestampMs: Long,
    val isPausedPoint: Boolean
)

@Entity(tableName = "active_sessions")
data class ActiveSessionEntity(
    @PrimaryKey val userId: String,
    val activityId: String,
    val sportType: String,
    val startTimeMs: Long,
    val movingDurationMs: Long,
    val lastTickMs: Long,
    val distanceMeters: Double,
    val maxSpeedMps: Double,
    val elevationGainMeters: Double,
    val hasReliableElevation: Boolean,
    val isManuallyPaused: Boolean,
    val lastAnnouncedSplitIndex: Int
)

@Entity(
    tableName = "saved_routes",
    indices = [Index(value = ["userId", "createdAtMs"])]
)
data class SavedRouteEntity(
    @PrimaryKey val routeId: String,
    val userId: String,
    val name: String,
    val sportType: String,
    val distanceMeters: Double,
    val waypointsJson: String,
    val elevationProfileJson: String?,
    val favorite: Boolean,
    val sourceActivityId: String?,
    val syncStatus: String,
    val createdAtMs: Long
)

@Entity(
    tableName = "training_plans",
    indices = [Index(value = ["userId", "createdAtMs"])]
)
data class TrainingPlanEntity(
    @PrimaryKey val planId: String,
    val userId: String,
    val sportType: String,
    val goalType: String,
    val weeklyTargetKm: Double,
    val availableDaysCsv: String,
    val preferredDurationMin: Int,
    val fitnessLevel: String,
    val planTitle: String,
    val planJson: String,
    val active: Boolean,
    val syncStatus: String,
    val createdAtMs: Long
)

@Entity(
    tableName = "ai_chat_messages",
    indices = [Index(value = ["userId", "timestampMs"])]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val role: String,
    val content: String,
    val timestampMs: Long
)
