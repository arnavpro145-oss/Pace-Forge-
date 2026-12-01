package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        ActivityEntity::class,
        TrackPointEntity::class,
        ActiveSessionEntity::class,
        SavedRouteEntity::class,
        TrainingPlanEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PaceForgeDatabase : RoomDatabase() {
    abstract fun paceForgeDao(): PaceForgeDao

    companion object {
        @Volatile
        private var INSTANCE: PaceForgeDatabase? = null

        fun getInstance(context: Context): PaceForgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PaceForgeDatabase::class.java,
                    "paceforge_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
