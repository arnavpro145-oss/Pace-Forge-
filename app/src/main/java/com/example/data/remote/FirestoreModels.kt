package com.example.data.remote

import androidx.annotation.Keep
import com.example.domain.ActivityRecord
import com.example.domain.AiActivityAnalysis
import com.example.domain.FitnessGoalType
import com.example.domain.GeoMath
import com.example.domain.SavedRoute
import com.example.domain.SportType
import com.example.domain.SyncStatus
import com.example.domain.TrainingDayWorkout
import com.example.domain.TrainingPlan
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val username: String = "",
    val photoUri: String? = null,
    val age: Long = 28L,
    val weightKg: Double = 70.0,
    val preferredActivity: String = SportType.RUNNING.name,
    val fitnessGoalType: String = FitnessGoalType.RUN_5K.name,
    val fitnessGoalLabel: String = FitnessGoalType.RUN_5K.label,
    val weeklyTargetKm: Double = 25.0,
    val monthlyTargetKm: Double = 100.0,
    val unitSystem: String = UnitSystem.METRIC.name,
    val autoPauseEnabled: Boolean = true,
    val autoPauseSensitivity: Double = 0.40,
    val manualAutoPauseRunningMps: Double = 0.0,
    val manualAutoPauseCyclingMps: Double = 0.0,
    val manualAutoPauseWalkingMps: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): UserProfile = UserProfile(
        userId = userId.ifBlank { id },
        name = name,
        username = username,
        photoUri = photoUri,
        age = age.toInt().coerceIn(10, 120),
        weightKg = weightKg.coerceIn(25.0, 300.0),
        preferredActivity = SportType.fromRaw(preferredActivity),
        fitnessGoalType = FitnessGoalType.fromRaw(fitnessGoalType),
        fitnessGoalLabel = fitnessGoalLabel.ifBlank { FitnessGoalType.fromRaw(fitnessGoalType).label },
        weeklyTargetKm = weeklyTargetKm.coerceIn(1.0, 1000.0),
        monthlyTargetKm = monthlyTargetKm.coerceIn(4.0, 4000.0),
        unitSystem = UnitSystem.fromRaw(unitSystem),
        autoPauseEnabled = autoPauseEnabled,
        autoPauseSensitivity = autoPauseSensitivity.coerceIn(0.20, 0.75),
        manualAutoPauseRunningMps = manualAutoPauseRunningMps.coerceIn(0.0, 10.0),
        manualAutoPauseCyclingMps = manualAutoPauseCyclingMps.coerceIn(0.0, 15.0),
        manualAutoPauseWalkingMps = manualAutoPauseWalkingMps.coerceIn(0.0, 5.0),
        createdAtMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    companion object {
        fun toCreateMap(profile: UserProfile): Map<String, Any> {
            val safePhoto = profile.photoUri?.takeIf { it.isNotBlank() && it.length <= 500 }
            @Suppress("UNCHECKED_CAST")
            return mapOf(
                "userId" to profile.userId,
                "name" to profile.name.trim().take(80).ifBlank { "Athlete" },
                "username" to profile.username.trim().take(40).ifBlank { "pace_athlete" },
                "photoUri" to safePhoto,
                "age" to profile.age.coerceIn(10, 120),
                "weightKg" to profile.weightKg.coerceIn(25.0, 300.0),
                "preferredActivity" to profile.preferredActivity.name,
                "fitnessGoalType" to profile.fitnessGoalType.name,
                "fitnessGoalLabel" to profile.fitnessGoalLabel.trim().take(120).ifBlank { profile.fitnessGoalType.label },
                "weeklyTargetKm" to profile.weeklyTargetKm.coerceIn(1.0, 1000.0),
                "monthlyTargetKm" to profile.monthlyTargetKm.coerceIn(4.0, 4000.0),
                "unitSystem" to profile.unitSystem.name,
                "autoPauseEnabled" to profile.autoPauseEnabled,
                "autoPauseSensitivity" to profile.autoPauseSensitivity.coerceIn(0.20, 0.75),
                "manualAutoPauseRunningMps" to profile.manualAutoPauseRunningMps.coerceIn(0.0, 10.0),
                "manualAutoPauseCyclingMps" to profile.manualAutoPauseCyclingMps.coerceIn(0.0, 15.0),
                "manualAutoPauseWalkingMps" to profile.manualAutoPauseWalkingMps.coerceIn(0.0, 5.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
        }

        fun toUpdateMap(profile: UserProfile): Map<String, Any> {
            val safePhoto = profile.photoUri?.takeIf { it.isNotBlank() && it.length <= 500 }
            @Suppress("UNCHECKED_CAST")
            return mapOf(
                "name" to profile.name.trim().take(80).ifBlank { "Athlete" },
                "username" to profile.username.trim().take(40).ifBlank { "pace_athlete" },
                "photoUri" to safePhoto,
                "age" to profile.age.coerceIn(10, 120),
                "weightKg" to profile.weightKg.coerceIn(25.0, 300.0),
                "preferredActivity" to profile.preferredActivity.name,
                "fitnessGoalType" to profile.fitnessGoalType.name,
                "fitnessGoalLabel" to profile.fitnessGoalLabel.trim().take(120).ifBlank { profile.fitnessGoalType.label },
                "weeklyTargetKm" to profile.weeklyTargetKm.coerceIn(1.0, 1000.0),
                "monthlyTargetKm" to profile.monthlyTargetKm.coerceIn(4.0, 4000.0),
                "unitSystem" to profile.unitSystem.name,
                "autoPauseEnabled" to profile.autoPauseEnabled,
                "autoPauseSensitivity" to profile.autoPauseSensitivity.coerceIn(0.20, 0.75),
                "manualAutoPauseRunningMps" to profile.manualAutoPauseRunningMps.coerceIn(0.0, 10.0),
                "manualAutoPauseCyclingMps" to profile.manualAutoPauseCyclingMps.coerceIn(0.0, 15.0),
                "manualAutoPauseWalkingMps" to profile.manualAutoPauseWalkingMps.coerceIn(0.0, 5.0),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sportType: String = SportType.RUNNING.name,
    val title: String = "",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val distanceMeters: Double = 0.0,
    val elapsedDurationMs: Long = 0L,
    val movingDurationMs: Long = 0L,
    val avgSpeedMps: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val elevationGainMeters: Double? = null,
    val estimatedCalories: Long = 0L,
    val encodedPolyline: String = "[]",
    val splitsJson: String = "[]",
    val aiAnalysisSummary: String? = null,
    val aiAnalysisJson: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): ActivityRecord = ActivityRecord(
        activityId = id,
        userId = userId,
        sportType = SportType.fromRaw(sportType),
        title = title.ifBlank { "${SportType.fromRaw(sportType).displayName} Workout" },
        startTimeMs = startTimeMs,
        endTimeMs = endTimeMs,
        distanceMeters = distanceMeters,
        elapsedDurationMs = elapsedDurationMs,
        movingDurationMs = movingDurationMs,
        avgSpeedMps = avgSpeedMps,
        maxSpeedMps = maxSpeedMps,
        elevationGainMeters = elevationGainMeters,
        estimatedCalories = estimatedCalories.toInt(),
        trackPoints = GeoMath.decodeTrackPointsCompact(encodedPolyline),
        splits = GeoMath.decodeSplits(splitsJson),
        aiAnalysisSummary = aiAnalysisSummary,
        aiAnalysis = AiActivityAnalysis.fromJsonString(aiAnalysisJson),
        syncStatus = SyncStatus.SYNCED
    )

    companion object {
        fun toCreateMap(record: ActivityRecord): Map<String, Any> {
            val safeMoving = record.movingDurationMs.coerceIn(0L, record.elapsedDurationMs.coerceAtLeast(0L))
            val safeEnd = record.endTimeMs.coerceAtLeast(record.startTimeMs)
            val safePolyline = GeoMath.encodeTrackPointsCompact(record.trackPoints).take(99_000)
            val safeSplits = GeoMath.encodeSplits(record.splits).take(59_000)
            @Suppress("UNCHECKED_CAST")
            return mapOf(
                "userId" to record.userId,
                "sportType" to record.sportType.name,
                "title" to record.title.trim().take(120).ifBlank { "${record.sportType.displayName} Activity" },
                "startTimeMs" to record.startTimeMs.coerceAtLeast(1L),
                "endTimeMs" to safeEnd,
                "distanceMeters" to record.distanceMeters.coerceIn(0.0, 1_000_000.0),
                "elapsedDurationMs" to record.elapsedDurationMs.coerceAtLeast(0L),
                "movingDurationMs" to safeMoving,
                "avgSpeedMps" to record.avgSpeedMps.coerceIn(0.0, 60.0),
                "maxSpeedMps" to record.maxSpeedMps.coerceIn(0.0, 80.0),
                "elevationGainMeters" to record.elevationGainMeters?.coerceIn(0.0, 30_000.0),
                "estimatedCalories" to record.estimatedCalories.coerceIn(0, 50_000),
                "encodedPolyline" to safePolyline,
                "splitsJson" to safeSplits,
                "aiAnalysisSummary" to record.aiAnalysisSummary?.take(8000),
                "aiAnalysisJson" to record.aiAnalysis?.toJsonString()?.take(20000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreRoute(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sportType: String = SportType.RUNNING.name,
    val distanceMeters: Double = 0.0,
    val waypointsJson: String = "[]",
    val elevationProfileJson: String? = null,
    val favorite: Boolean = false,
    val sourceActivityId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): SavedRoute = SavedRoute(
        routeId = id,
        userId = userId,
        name = name,
        sportType = SportType.fromRaw(sportType),
        distanceMeters = distanceMeters,
        waypoints = GeoMath.decodeTrackPointsCompact(waypointsJson),
        elevationProfile = GeoMath.decodeElevationProfile(elevationProfileJson),
        favorite = favorite,
        sourceActivityId = sourceActivityId,
        syncStatus = SyncStatus.SYNCED,
        createdAtMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    companion object {
        fun toCreateMap(route: SavedRoute): Map<String, Any> {
            val safeWaypoints = GeoMath.encodeTrackPointsCompact(route.waypoints).take(99_000)
            val safeElev = if (route.elevationProfile.isNotEmpty()) {
                GeoMath.encodeElevationProfile(route.elevationProfile).take(29_000)
            } else null
            @Suppress("UNCHECKED_CAST")
            return mapOf(
                "userId" to route.userId,
                "name" to route.name.trim().take(100).ifBlank { "Saved Route" },
                "sportType" to route.sportType.name,
                "distanceMeters" to route.distanceMeters.coerceIn(0.0, 1_000_000.0),
                "waypointsJson" to safeWaypoints,
                "elevationProfileJson" to safeElev,
                "favorite" to route.favorite,
                "sourceActivityId" to route.sourceActivityId?.takeIf { it.isNotBlank() && it.length <= 128 },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreTrainingPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sportType: String = SportType.RUNNING.name,
    val goalType: String = FitnessGoalType.RUN_5K.name,
    val weeklyTargetKm: Double = 25.0,
    val availableDaysCsv: String = "MON,WED,FRI,SUN",
    val preferredDurationMin: Long = 40L,
    val fitnessLevel: String = "Intermediate",
    val planTitle: String = "",
    val planJson: String = "{}",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): TrainingPlan {
        val parsed = parsePlanJson(planJson)
        return TrainingPlan(
            planId = id,
            userId = userId,
            sportType = SportType.fromRaw(sportType),
            goalType = FitnessGoalType.fromRaw(goalType),
            weeklyTargetKm = weeklyTargetKm,
            availableDays = availableDaysCsv.split(",").filter { it.isNotBlank() },
            preferredDurationMin = preferredDurationMin.toInt(),
            fitnessLevel = fitnessLevel,
            planTitle = planTitle,
            coachRationale = parsed.first,
            weeklySchedule = parsed.second,
            active = active,
            createdAtMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun encodePlanJson(rationale: String, schedule: List<TrainingDayWorkout>): String {
            val obj = JSONObject()
            obj.put("rationale", rationale)
            val arr = JSONArray()
            schedule.forEach { d ->
                val item = JSONObject()
                item.put("day", d.dayOfWeek)
                item.put("type", d.workoutType)
                item.put("distKm", d.targetDistanceKm)
                item.put("durMin", d.targetDurationMin)
                item.put("intensity", d.targetIntensity)
                item.put("notes", d.notes)
                arr.put(item)
            }
            obj.put("days", arr)
            return obj.toString()
        }

        fun parsePlanJson(raw: String): Pair<String, List<TrainingDayWorkout>> {
            return try {
                val obj = JSONObject(raw)
                val rationale = obj.optString("rationale", "")
                val arr = obj.optJSONArray("days") ?: JSONArray()
                val days = (0 until arr.length()).map { i ->
                    val item = arr.getJSONObject(i)
                    TrainingDayWorkout(
                        dayOfWeek = item.optString("day", ""),
                        workoutType = item.optString("type", ""),
                        targetDistanceKm = item.optDouble("distKm", 0.0),
                        targetDurationMin = item.optInt("durMin", 30),
                        targetIntensity = item.optString("intensity", "Moderate"),
                        notes = item.optString("notes", "")
                    )
                }
                rationale to days
            } catch (_: Exception) {
                "" to emptyList()
            }
        }

        fun toCreateMap(plan: TrainingPlan): Map<String, Any> {
            val json = encodePlanJson(plan.coachRationale, plan.weeklySchedule).take(31_500)
            return mapOf(
                "userId" to plan.userId,
                "sportType" to plan.sportType.name,
                "goalType" to plan.goalType.name,
                "weeklyTargetKm" to plan.weeklyTargetKm.coerceIn(1.0, 1000.0),
                "availableDaysCsv" to plan.availableDays.joinToString(",").take(80).ifBlank { "MON,WED,FRI" },
                "preferredDurationMin" to plan.preferredDurationMin.coerceIn(10, 360),
                "fitnessLevel" to plan.fitnessLevel.take(40).ifBlank { "Intermediate" },
                "planTitle" to plan.planTitle.take(120).ifBlank { "Personalized Training Plan" },
                "planJson" to json,
                "active" to plan.active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}
