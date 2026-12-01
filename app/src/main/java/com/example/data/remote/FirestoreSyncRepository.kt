package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.domain.ActivityRecord
import com.example.domain.SavedRoute
import com.example.domain.TrainingPlan
import com.example.domain.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun getProfile(): Result<UserProfile?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val snap = db.collection("users").document(uid).get().await()
            val model = if (snap.exists()) {
                snap.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDomain()
            } else null
            Result.success(model)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertProfile(profile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            requireUserId()
            check(uid == profile.userId) { "Refusing cross-user profile write" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(FirestoreUserProfile.toUpdateMap(profile)).await()
            } else {
                docRef.set(FirestoreUserProfile.toCreateMap(profile)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertActivity(record: ActivityRecord): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/activities/${record.activityId}"
        return try {
            requireUserId()
            check(uid == record.userId) { "Refusing cross-user activity write" }
            val docRef = db.collection("users").document(uid)
                .collection("activities").document(record.activityId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("title", record.title.trim().take(120).ifBlank { "${record.sportType.displayName} Activity" })
                    record.aiAnalysisSummary?.take(8000)?.let { put("aiAnalysisSummary", it) }
                    record.aiAnalysis?.toJsonString()?.take(20000)?.let { put("aiAnalysisJson", it) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            } else {
                docRef.set(FirestoreActivity.toCreateMap(record)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchActivities(limit: Long = 50L): Result<List<ActivityRecord>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/activities"
        return try {
            requireUserId()
            val snap = db.collection("users").document(uid)
                .collection("activities")
                .orderBy("startTimeMs", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
            val items = snap.toObjects(FirestoreActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toDomain() }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteActivity(activityId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/activities/$activityId"
        return try {
            requireUserId()
            db.collection("users").document(uid)
                .collection("activities").document(activityId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertRoute(route: SavedRoute): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/routes/${route.routeId}"
        return try {
            requireUserId()
            check(uid == route.userId) { "Refusing cross-user route write" }
            val docRef = db.collection("users").document(uid)
                .collection("routes").document(route.routeId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to route.name.trim().take(100).ifBlank { "Saved Route" },
                        "favorite" to route.favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(FirestoreRoute.toCreateMap(route)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchRoutes(): Result<List<SavedRoute>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/routes"
        return try {
            requireUserId()
            val snap = db.collection("users").document(uid)
                .collection("routes")
                .get()
                .await()
            val routes = snap.toObjects(FirestoreRoute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toDomain() }
            Result.success(routes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRoute(routeId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/routes/$routeId"
        return try {
            requireUserId()
            db.collection("users").document(uid)
                .collection("routes").document(routeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTrainingPlan(plan: TrainingPlan): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/trainingPlans/${plan.planId}"
        return try {
            requireUserId()
            check(uid == plan.userId) { "Refusing cross-user training plan write" }
            val docRef = db.collection("users").document(uid)
                .collection("trainingPlans").document(plan.planId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "active" to plan.active,
                        "planTitle" to plan.planTitle.take(120),
                        "planJson" to FirestoreTrainingPlan.encodePlanJson(plan.coachRationale, plan.weeklySchedule).take(31_500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(FirestoreTrainingPlan.toCreateMap(plan)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchTrainingPlans(): Result<List<TrainingPlan>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/trainingPlans"
        return try {
            requireUserId()
            val snap = db.collection("users").document(uid)
                .collection("trainingPlans")
                .get()
                .await()
            val plans = snap.toObjects(FirestoreTrainingPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toDomain() }
            Result.success(plans)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            requireUserId()
            val userDoc = db.collection("users").document(uid)
            val subcollections = listOf("activities", "routes", "trainingPlans")
            for (sub in subcollections) {
                val snap = userDoc.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            userDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
