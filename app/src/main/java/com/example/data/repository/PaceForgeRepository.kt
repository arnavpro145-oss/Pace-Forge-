package com.example.data.repository

import android.content.Context
import com.example.data.local.ActiveSessionEntity
import com.example.data.local.ActivityEntity
import com.example.data.local.AppSettings
import com.example.data.local.ChatMessageEntity
import com.example.data.local.PaceForgeDao
import com.example.data.local.PaceForgeDatabase
import com.example.data.local.SavedRouteEntity
import com.example.data.local.TrackPointEntity
import com.example.data.local.TrainingPlanEntity
import com.example.data.local.UserPreferencesStore
import com.example.data.local.UserProfileEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.FirestoreTrainingPlan
import com.example.domain.ActivityRecord
import com.example.domain.AiActivityAnalysis
import com.example.domain.AutoPauseCalibration
import com.example.domain.AutoPauseEngine
import com.example.domain.ChatMessage
import com.example.domain.FitnessGoalType
import com.example.domain.GeoMath
import com.example.domain.MapEnginePreference
import com.example.domain.MapVisualStyle
import com.example.domain.SavedRoute
import com.example.domain.SportType
import com.example.domain.SyncStatus
import com.example.domain.TrackPoint
import com.example.domain.TrainingPlan
import com.example.domain.UnitSystem
import com.example.domain.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

class PaceForgeRepository(
    private val dao: PaceForgeDao,
    private val remote: FirestoreSyncRepository,
    val preferencesStore: UserPreferencesStore
) {
    constructor(context: Context) : this(
        dao = PaceForgeDatabase.getInstance(context).paceForgeDao(),
        remote = FirestoreSyncRepository(context),
        preferencesStore = UserPreferencesStore(context)
    )

    val appSettings: Flow<AppSettings> = preferencesStore.settingsFlow

    fun observeProfile(userId: String): Flow<UserProfile?> =
        dao.observeUserProfile(userId).map { it?.toDomain() }

    suspend fun ensureInitialProfile(userId: String): UserProfile {
        val local = dao.getUserProfile(userId)?.toDomain()
        if (local != null) return local

        val remoteProfile = withTimeoutOrNull(3_000L) {
            remote.getProfile().getOrNull()
        }
        if (remoteProfile != null) {
            dao.upsertUserProfile(remoteProfile.toEntity())
            return remoteProfile
        }

        val firebaseUser = Firebase.auth.currentUser
        val displayName = firebaseUser?.displayName?.takeIf { it.isNotBlank() } ?: "PaceForge Athlete"
        val defaultUsername = (firebaseUser?.email?.substringBefore("@") ?: displayName)
            .lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .take(24)
            .ifBlank { "athlete_${userId.take(6)}" }

        val created = UserProfile(
            userId = userId,
            name = displayName,
            username = defaultUsername,
            photoUri = firebaseUser?.photoUrl?.toString(),
            age = 28,
            weightKg = 70.0,
            preferredActivity = SportType.RUNNING,
            fitnessGoalType = FitnessGoalType.RUN_5K,
            fitnessGoalLabel = FitnessGoalType.RUN_5K.label,
            weeklyTargetKm = 25.0,
            monthlyTargetKm = 100.0,
            unitSystem = UnitSystem.METRIC,
            autoPauseEnabled = true,
            autoPauseSensitivity = 0.40,
            updatedAtMs = 0L
        )
        dao.upsertUserProfile(created.toEntity())
        return created
    }

    suspend fun saveProfile(profile: UserProfile): Result<Unit> {
        val updated = profile.copy(updatedAtMs = System.currentTimeMillis())
        dao.upsertUserProfile(updated.toEntity())
        return remote.upsertProfile(updated)
    }

    fun observeActivities(userId: String): Flow<List<ActivityRecord>> =
        dao.observeActivities(userId).map { list -> list.map { it.toDomain() } }

    suspend fun getActivitiesPaged(userId: String, pageSize: Int, offset: Int): List<ActivityRecord> =
        dao.getActivitiesPaged(userId, pageSize, offset).map { it.toDomain() }

    fun observeActivityById(userId: String, activityId: String): Flow<ActivityRecord?> =
        dao.observeActivityById(userId, activityId).map { entity ->
            if (entity == null) null
            else {
                val rawPoints = dao.getTrackPointsForActivity(userId, activityId).map {
                    TrackPoint(
                        latitude = it.latitude,
                        longitude = it.longitude,
                        altitudeMeters = it.altitudeMeters,
                        speedMps = it.speedMps,
                        accuracyMeters = it.accuracyMeters,
                        timestampMs = it.timestampMs,
                        isPausedPoint = it.isPausedPoint
                    )
                }
                entity.toDomain(overridePoints = rawPoints.takeIf { it.isNotEmpty() })
            }
        }

    suspend fun getActivityById(userId: String, activityId: String): ActivityRecord? {
        val entity = dao.getActivityById(userId, activityId) ?: return null
        val rawPoints = dao.getTrackPointsForActivity(userId, activityId).map {
            TrackPoint(
                latitude = it.latitude,
                longitude = it.longitude,
                altitudeMeters = it.altitudeMeters,
                speedMps = it.speedMps,
                accuracyMeters = it.accuracyMeters,
                timestampMs = it.timestampMs,
                isPausedPoint = it.isPausedPoint
            )
        }
        return entity.toDomain(overridePoints = rawPoints.takeIf { it.isNotEmpty() })
    }

    fun observeAutoPauseCalibration(userId: String, sportType: SportType): Flow<AutoPauseCalibration> =
        combine(
            dao.observeUserProfile(userId),
            dao.observeLastTwoBySport(userId, sportType.name)
        ) { profileEntity, lastTwoEntities ->
            val profile = profileEntity?.toDomain() ?: UserProfile(userId = userId)
            val manualMps = when (sportType) {
                SportType.RUNNING -> profile.manualAutoPauseRunningMps
                SportType.CYCLING -> profile.manualAutoPauseCyclingMps
                SportType.WALKING -> profile.manualAutoPauseWalkingMps
            }
            AutoPauseEngine.calibrate(
                sportType = sportType,
                lastTwoActivities = lastTwoEntities.map { it.toDomain() },
                sensitivityRatio = profile.autoPauseSensitivity,
                manualOverrideMps = manualMps
            )
        }

    suspend fun getAutoPauseCalibration(userId: String, sportType: SportType): AutoPauseCalibration {
        val profile = dao.getUserProfile(userId)?.toDomain() ?: UserProfile(userId = userId)
        val lastTwo = dao.getLastTwoBySport(userId, sportType.name).map { it.toDomain() }
        val manualMps = when (sportType) {
            SportType.RUNNING -> profile.manualAutoPauseRunningMps
            SportType.CYCLING -> profile.manualAutoPauseCyclingMps
            SportType.WALKING -> profile.manualAutoPauseWalkingMps
        }
        return AutoPauseEngine.calibrate(
            sportType = sportType,
            lastTwoActivities = lastTwo,
            sensitivityRatio = profile.autoPauseSensitivity,
            manualOverrideMps = manualMps
        )
    }

    suspend fun saveCompletedActivity(record: ActivityRecord): Result<Unit> {
        dao.upsertActivity(record.toEntity(SyncStatus.PENDING))
        val syncResult = remote.upsertActivity(record)
        if (syncResult.isSuccess) {
            dao.updateActivitySyncStatus(record.activityId, SyncStatus.SYNCED.name)
        }
        return syncResult
    }

    suspend fun updateActivityAiAnalysis(
        userId: String,
        activityId: String,
        analysis: AiActivityAnalysis
    ): Result<Unit> {
        val json = analysis.toJsonString()
        dao.updateActivityAiAnalysis(activityId, analysis.summary, json, SyncStatus.PENDING.name)
        val record = getActivityById(userId, activityId) ?: return Result.success(Unit)
        val syncResult = remote.upsertActivity(record.copy(aiAnalysisSummary = analysis.summary, aiAnalysis = analysis))
        if (syncResult.isSuccess) {
            dao.updateActivitySyncStatus(activityId, SyncStatus.SYNCED.name)
        }
        return syncResult
    }

    suspend fun deleteActivity(userId: String, activityId: String): Result<Unit> {
        dao.deleteTrackPointsForActivity(userId, activityId)
        dao.deleteActivity(userId, activityId)
        return remote.deleteActivity(activityId)
    }

    // --- Crash Recovery / Track Points ---
    suspend fun getActiveSession(userId: String): ActiveSessionEntity? =
        dao.getActiveSession(userId)

    suspend fun upsertActiveSession(session: ActiveSessionEntity) =
        dao.upsertActiveSession(session)

    suspend fun clearActiveSession(userId: String) =
        dao.clearActiveSession(userId)

    suspend fun insertTrackPoint(point: TrackPointEntity) =
        dao.insertTrackPoint(point)

    suspend fun getTrackPointsForActivity(userId: String, activityId: String): List<TrackPointEntity> =
        dao.getTrackPointsForActivity(userId, activityId)

    suspend fun discardActiveSessionData(userId: String, activityId: String) {
        dao.deleteTrackPointsForActivity(userId, activityId)
        dao.clearActiveSession(userId)
    }

    // --- Routes ---
    fun observeRoutes(userId: String): Flow<List<SavedRoute>> =
        dao.observeRoutes(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveRoute(route: SavedRoute): Result<Unit> {
        dao.upsertRoute(route.toEntity(SyncStatus.PENDING))
        val res = remote.upsertRoute(route)
        if (res.isSuccess) {
            dao.upsertRoute(route.toEntity(SyncStatus.SYNCED))
        }
        return res
    }

    suspend fun toggleRouteFavorite(userId: String, route: SavedRoute): Result<Unit> {
        val updated = route.copy(favorite = !route.favorite, syncStatus = SyncStatus.PENDING)
        dao.updateRouteFavorite(userId, route.routeId, updated.favorite, SyncStatus.PENDING.name)
        val res = remote.upsertRoute(updated)
        if (res.isSuccess) {
            dao.updateRouteFavorite(userId, route.routeId, updated.favorite, SyncStatus.SYNCED.name)
        }
        return res
    }

    suspend fun deleteRoute(userId: String, routeId: String): Result<Unit> {
        dao.deleteRoute(userId, routeId)
        return remote.deleteRoute(routeId)
    }

    // --- Training Plans ---
    fun observeTrainingPlans(userId: String): Flow<List<TrainingPlan>> =
        dao.observeTrainingPlans(userId).map { list -> list.map { it.toDomain() } }

    fun observeActiveTrainingPlan(userId: String): Flow<TrainingPlan?> =
        dao.observeActiveTrainingPlan(userId).map { it?.toDomain() }

    suspend fun saveTrainingPlan(plan: TrainingPlan): Result<Unit> {
        dao.deactivateAllPlans(plan.userId)
        dao.upsertTrainingPlan(plan.toEntity(SyncStatus.PENDING))
        val res = remote.upsertTrainingPlan(plan)
        if (res.isSuccess) {
            dao.upsertTrainingPlan(plan.toEntity(SyncStatus.SYNCED))
        }
        return res
    }

    // --- Chat ---
    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> =
        dao.observeChatMessages(userId).map { list ->
            list.map { ChatMessage(id = it.id, role = it.role, content = it.content, timestampMs = it.timestampMs) }
        }

    suspend fun insertChatMessage(userId: String, message: ChatMessage) {
        dao.insertChatMessage(
            ChatMessageEntity(
                id = message.id,
                userId = userId,
                role = message.role,
                content = message.content,
                timestampMs = message.timestampMs
            )
        )
    }

    suspend fun clearChatHistory(userId: String) = dao.clearChatMessages(userId)

    // --- Offline-First Synchronization ---
    suspend fun syncAll(userId: String): Result<Int> {
        return try {
            var syncedCount = 0
            // 1. Push pending activities
            for (entity in dao.getUnsyncedActivities(userId)) {
                val points = dao.getTrackPointsForActivity(userId, entity.activityId).map {
                    TrackPoint(it.latitude, it.longitude, it.altitudeMeters, it.speedMps, it.accuracyMeters, it.timestampMs, it.isPausedPoint)
                }
                val record = entity.toDomain(overridePoints = points.takeIf { it.isNotEmpty() })
                if (remote.upsertActivity(record).isSuccess) {
                    dao.updateActivitySyncStatus(entity.activityId, SyncStatus.SYNCED.name)
                    syncedCount++
                }
            }
            // 2. Push pending routes
            for (routeEntity in dao.getUnsyncedRoutes(userId)) {
                val route = routeEntity.toDomain()
                if (remote.upsertRoute(route).isSuccess) {
                    dao.upsertRoute(route.toEntity(SyncStatus.SYNCED))
                    syncedCount++
                }
            }
            // 3. Push pending plans
            for (planEntity in dao.getUnsyncedPlans(userId)) {
                val plan = planEntity.toDomain()
                if (remote.upsertTrainingPlan(plan).isSuccess) {
                    dao.upsertTrainingPlan(plan.toEntity(SyncStatus.SYNCED))
                    syncedCount++
                }
            }
            // 4. Pull cloud records into local Room without overwriting unsynced local edits
            remote.getProfile().getOrNull()?.let { cloudProfile ->
                val localProfile = dao.getUserProfile(userId)
                if (localProfile == null || cloudProfile.updatedAtMs > localProfile.updatedAtMs) {
                    dao.upsertUserProfile(cloudProfile.toEntity())
                }
            }
            remote.fetchActivities(60L).getOrNull()?.forEach { cloudActivity ->
                val existingLocal = dao.getActivityById(userId, cloudActivity.activityId)
                if (existingLocal == null) {
                    dao.upsertActivity(cloudActivity.toEntity(SyncStatus.SYNCED))
                }
            }
            remote.fetchRoutes().getOrNull()?.forEach { cloudRoute ->
                dao.upsertRoute(cloudRoute.toEntity(SyncStatus.SYNCED))
            }
            remote.fetchTrainingPlans().getOrNull()?.forEach { cloudPlan ->
                dao.upsertTrainingPlan(cloudPlan.toEntity(SyncStatus.SYNCED))
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setMapStyle(style: MapVisualStyle) = preferencesStore.setMapStyle(style)
    suspend fun setMapEngine(engine: MapEnginePreference) = preferencesStore.setMapEngine(engine)
    suspend fun setAudioCues(enabled: Boolean) = preferencesStore.setAudioCuesEnabled(enabled)
    suspend fun setAiAssistantEnabled(enabled: Boolean) = preferencesStore.setAiAssistantEnabled(enabled)

    suspend fun deleteLocalUserData(userId: String) {
        dao.clearActiveSession(userId)
        dao.clearChatMessages(userId)
        dao.deleteAllUserTrackPoints(userId)
        dao.deleteAllUserActivities(userId)
        dao.deleteAllUserRoutes(userId)
        dao.deleteAllUserPlans(userId)
        dao.deleteUserProfile(userId)
    }

    suspend fun deleteCloudUserData(): Result<Unit> = remote.deleteAllUserCloudData()

    // --- Entity Mappers ---
    private fun UserProfileEntity.toDomain() = UserProfile(
        userId = userId,
        name = name,
        username = username,
        photoUri = photoUri,
        age = age,
        weightKg = weightKg,
        preferredActivity = SportType.fromRaw(preferredActivity),
        fitnessGoalType = FitnessGoalType.fromRaw(fitnessGoalType),
        fitnessGoalLabel = fitnessGoalLabel,
        weeklyTargetKm = weeklyTargetKm,
        monthlyTargetKm = monthlyTargetKm,
        unitSystem = UnitSystem.fromRaw(unitSystem),
        autoPauseEnabled = autoPauseEnabled,
        autoPauseSensitivity = autoPauseSensitivity,
        manualAutoPauseRunningMps = manualAutoPauseRunningMps,
        manualAutoPauseCyclingMps = manualAutoPauseCyclingMps,
        manualAutoPauseWalkingMps = manualAutoPauseWalkingMps,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    private fun UserProfile.toEntity() = UserProfileEntity(
        userId = userId,
        name = name,
        username = username,
        photoUri = photoUri,
        age = age,
        weightKg = weightKg,
        preferredActivity = preferredActivity.name,
        fitnessGoalType = fitnessGoalType.name,
        fitnessGoalLabel = fitnessGoalLabel,
        weeklyTargetKm = weeklyTargetKm,
        monthlyTargetKm = monthlyTargetKm,
        unitSystem = unitSystem.name,
        autoPauseEnabled = autoPauseEnabled,
        autoPauseSensitivity = autoPauseSensitivity,
        manualAutoPauseRunningMps = manualAutoPauseRunningMps,
        manualAutoPauseCyclingMps = manualAutoPauseCyclingMps,
        manualAutoPauseWalkingMps = manualAutoPauseWalkingMps,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    private fun ActivityEntity.toDomain(overridePoints: List<TrackPoint>? = null) = ActivityRecord(
        activityId = activityId,
        userId = userId,
        sportType = SportType.fromRaw(sportType),
        title = title,
        startTimeMs = startTimeMs,
        endTimeMs = endTimeMs,
        distanceMeters = distanceMeters,
        elapsedDurationMs = elapsedDurationMs,
        movingDurationMs = movingDurationMs,
        avgSpeedMps = avgSpeedMps,
        maxSpeedMps = maxSpeedMps,
        elevationGainMeters = elevationGainMeters,
        estimatedCalories = estimatedCalories,
        trackPoints = overridePoints ?: GeoMath.decodeTrackPointsCompact(encodedPolyline),
        splits = GeoMath.decodeSplits(splitsJson),
        aiAnalysisSummary = aiAnalysisSummary,
        aiAnalysis = AiActivityAnalysis.fromJsonString(aiAnalysisJson),
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )

    private fun ActivityRecord.toEntity(status: SyncStatus) = ActivityEntity(
        activityId = activityId,
        userId = userId,
        sportType = sportType.name,
        title = title,
        startTimeMs = startTimeMs,
        endTimeMs = endTimeMs,
        distanceMeters = distanceMeters,
        elapsedDurationMs = elapsedDurationMs,
        movingDurationMs = movingDurationMs,
        avgSpeedMps = avgSpeedMps,
        maxSpeedMps = maxSpeedMps,
        elevationGainMeters = elevationGainMeters,
        estimatedCalories = estimatedCalories,
        encodedPolyline = GeoMath.encodeTrackPointsCompact(trackPoints),
        splitsJson = GeoMath.encodeSplits(splits),
        aiAnalysisSummary = aiAnalysisSummary,
        aiAnalysisJson = aiAnalysis?.toJsonString(),
        syncStatus = status.name
    )

    private fun SavedRouteEntity.toDomain() = SavedRoute(
        routeId = routeId,
        userId = userId,
        name = name,
        sportType = SportType.fromRaw(sportType),
        distanceMeters = distanceMeters,
        waypoints = GeoMath.decodeTrackPointsCompact(waypointsJson),
        elevationProfile = GeoMath.decodeElevationProfile(elevationProfileJson),
        favorite = favorite,
        sourceActivityId = sourceActivityId,
        syncStatus = SyncStatus.fromRaw(syncStatus),
        createdAtMs = createdAtMs
    )

    private fun SavedRoute.toEntity(status: SyncStatus) = SavedRouteEntity(
        routeId = routeId,
        userId = userId,
        name = name,
        sportType = sportType.name,
        distanceMeters = distanceMeters,
        waypointsJson = GeoMath.encodeTrackPointsCompact(waypoints),
        elevationProfileJson = if (elevationProfile.isNotEmpty()) GeoMath.encodeElevationProfile(elevationProfile) else null,
        favorite = favorite,
        sourceActivityId = sourceActivityId,
        syncStatus = status.name,
        createdAtMs = createdAtMs
    )

    private fun TrainingPlanEntity.toDomain(): TrainingPlan {
        val (rationale, schedule) = FirestoreTrainingPlan.parsePlanJson(planJson)
        return TrainingPlan(
            planId = planId,
            userId = userId,
            sportType = SportType.fromRaw(sportType),
            goalType = FitnessGoalType.fromRaw(goalType),
            weeklyTargetKm = weeklyTargetKm,
            availableDays = availableDaysCsv.split(",").filter { it.isNotBlank() },
            preferredDurationMin = preferredDurationMin,
            fitnessLevel = fitnessLevel,
            planTitle = planTitle,
            coachRationale = rationale,
            weeklySchedule = schedule,
            active = active,
            createdAtMs = createdAtMs
        )
    }

    private fun TrainingPlan.toEntity(status: SyncStatus) = TrainingPlanEntity(
        planId = planId,
        userId = userId,
        sportType = sportType.name,
        goalType = goalType.name,
        weeklyTargetKm = weeklyTargetKm,
        availableDaysCsv = availableDays.joinToString(","),
        preferredDurationMin = preferredDurationMin,
        fitnessLevel = fitnessLevel,
        planTitle = planTitle,
        planJson = FirestoreTrainingPlan.encodePlanJson(coachRationale, weeklySchedule),
        active = active,
        syncStatus = status.name,
        createdAtMs = createdAtMs
    )
}
