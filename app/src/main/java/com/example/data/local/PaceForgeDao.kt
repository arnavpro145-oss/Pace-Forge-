package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PaceForgeDao {
    // --- User Profile ---
    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    fun observeUserProfile(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getUserProfile(userId: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    // --- Activities ---
    @Query("SELECT * FROM activities WHERE userId = :userId ORDER BY startTimeMs DESC")
    fun observeActivities(userId: String): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE userId = :userId ORDER BY startTimeMs DESC LIMIT :limit OFFSET :offset")
    suspend fun getActivitiesPaged(userId: String, limit: Int, offset: Int): List<ActivityEntity>

    @Query("SELECT * FROM activities WHERE userId = :userId AND sportType = :sportType ORDER BY startTimeMs DESC LIMIT 2")
    suspend fun getLastTwoBySport(userId: String, sportType: String): List<ActivityEntity>

    @Query("SELECT * FROM activities WHERE userId = :userId AND sportType = :sportType ORDER BY startTimeMs DESC LIMIT 2")
    fun observeLastTwoBySport(userId: String, sportType: String): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE activityId = :activityId AND userId = :userId LIMIT 1")
    fun observeActivityById(userId: String, activityId: String): Flow<ActivityEntity?>

    @Query("SELECT * FROM activities WHERE activityId = :activityId AND userId = :userId LIMIT 1")
    suspend fun getActivityById(userId: String, activityId: String): ActivityEntity?

    @Query("SELECT * FROM activities WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getUnsyncedActivities(userId: String): List<ActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivity(activity: ActivityEntity)

    @Query("UPDATE activities SET syncStatus = :syncStatus WHERE activityId = :activityId")
    suspend fun updateActivitySyncStatus(activityId: String, syncStatus: String)

    @Query("UPDATE activities SET aiAnalysisSummary = :summary, aiAnalysisJson = :json, syncStatus = :syncStatus WHERE activityId = :activityId")
    suspend fun updateActivityAiAnalysis(activityId: String, summary: String, json: String, syncStatus: String)

    @Query("DELETE FROM activities WHERE activityId = :activityId AND userId = :userId")
    suspend fun deleteActivity(userId: String, activityId: String)

    // --- Track Points ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackPoint(point: TrackPointEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackPoints(points: List<TrackPointEntity>)

    @Query("SELECT * FROM track_points WHERE activityId = :activityId AND userId = :userId ORDER BY sequenceIndex ASC")
    suspend fun getTrackPointsForActivity(userId: String, activityId: String): List<TrackPointEntity>

    @Query("DELETE FROM track_points WHERE activityId = :activityId AND userId = :userId")
    suspend fun deleteTrackPointsForActivity(userId: String, activityId: String)

    // --- Active Session Crash Recovery ---
    @Query("SELECT * FROM active_sessions WHERE userId = :userId LIMIT 1")
    suspend fun getActiveSession(userId: String): ActiveSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveSession(session: ActiveSessionEntity)

    @Query("DELETE FROM active_sessions WHERE userId = :userId")
    suspend fun clearActiveSession(userId: String)

    // --- Routes ---
    @Query("SELECT * FROM saved_routes WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeRoutes(userId: String): Flow<List<SavedRouteEntity>>

    @Query("SELECT * FROM saved_routes WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getUnsyncedRoutes(userId: String): List<SavedRouteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoute(route: SavedRouteEntity)

    @Query("UPDATE saved_routes SET favorite = :favorite, syncStatus = :syncStatus WHERE routeId = :routeId AND userId = :userId")
    suspend fun updateRouteFavorite(userId: String, routeId: String, favorite: Boolean, syncStatus: String)

    @Query("DELETE FROM saved_routes WHERE routeId = :routeId AND userId = :userId")
    suspend fun deleteRoute(userId: String, routeId: String)

    // --- Training Plans ---
    @Query("SELECT * FROM training_plans WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeTrainingPlans(userId: String): Flow<List<TrainingPlanEntity>>

    @Query("SELECT * FROM training_plans WHERE userId = :userId AND active = 1 ORDER BY createdAtMs DESC LIMIT 1")
    fun observeActiveTrainingPlan(userId: String): Flow<TrainingPlanEntity?>

    @Query("UPDATE training_plans SET active = 0 WHERE userId = :userId")
    suspend fun deactivateAllPlans(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrainingPlan(plan: TrainingPlanEntity)

    @Query("SELECT * FROM training_plans WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getUnsyncedPlans(userId: String): List<TrainingPlanEntity>

    // --- AI Chat Messages ---
    @Query("SELECT * FROM ai_chat_messages WHERE userId = :userId ORDER BY timestampMs ASC")
    fun observeChatMessages(userId: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity)

    @Query("DELETE FROM ai_chat_messages WHERE userId = :userId")
    suspend fun clearChatMessages(userId: String)

    // --- Full User Cleanup (Account Deletion) ---
    @Query("DELETE FROM track_points WHERE userId = :userId")
    suspend fun deleteAllUserTrackPoints(userId: String)

    @Query("DELETE FROM activities WHERE userId = :userId")
    suspend fun deleteAllUserActivities(userId: String)

    @Query("DELETE FROM saved_routes WHERE userId = :userId")
    suspend fun deleteAllUserRoutes(userId: String)

    @Query("DELETE FROM training_plans WHERE userId = :userId")
    suspend fun deleteAllUserPlans(userId: String)

    @Query("DELETE FROM user_profiles WHERE userId = :userId")
    suspend fun deleteUserProfile(userId: String)
}
