package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ActiveSessionEntity
import com.example.data.local.ActivityEntity
import com.example.data.local.PaceForgeDatabase
import com.example.data.local.UserProfileEntity
import com.example.domain.GeoMath
import com.example.domain.TrackPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: PaceForgeDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PaceForgeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name matches PaceForge`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("PaceForge", appName)
    }

    @Test
    fun `compact trackpoint encoding and decoding preserves route geometry`() {
        val original = listOf(
            TrackPoint(37.7749, -122.4194, altitudeMeters = 12.4, speedMps = 3.2, timestampMs = 1000L),
            TrackPoint(37.7755, -122.4188, altitudeMeters = 14.1, speedMps = 3.5, timestampMs = 4000L)
        )
        val encoded = GeoMath.encodeTrackPointsCompact(original)
        val decoded = GeoMath.decodeTrackPointsCompact(encoded)
        assertEquals(2, decoded.size)
        assertEquals(37.7749, decoded[0].latitude, 0.00001)
        assertEquals(14.1, decoded[1].altitudeMeters ?: 0.0, 0.1)
    }

    @Test
    fun `dao queries last two activities by sport and recovers active session`() = runTest {
        val dao = db.paceForgeDao()
        dao.upsertUserProfile(
            UserProfileEntity(
                userId = "u1",
                name = "Test Runner",
                username = "test_runner",
                photoUri = null,
                age = 29,
                weightKg = 68.0,
                preferredActivity = "RUNNING",
                fitnessGoalType = "RUN_5K",
                fitnessGoalLabel = "Run 5 km",
                weeklyTargetKm = 30.0,
                monthlyTargetKm = 120.0,
                unitSystem = "METRIC",
                autoPauseEnabled = true,
                autoPauseSensitivity = 0.40,
                manualAutoPauseRunningMps = 0.0,
                manualAutoPauseCyclingMps = 0.0,
                manualAutoPauseWalkingMps = 0.0,
                createdAtMs = 1000L,
                updatedAtMs = 1000L
            )
        )

        listOf(1000L, 2000L, 3000L).forEachIndexed { idx, startMs ->
            dao.upsertActivity(
                ActivityEntity(
                    activityId = "run_$idx",
                    userId = "u1",
                    sportType = "RUNNING",
                    title = "Run $idx",
                    startTimeMs = startMs,
                    endTimeMs = startMs + 1000L,
                    distanceMeters = 5000.0,
                    elapsedDurationMs = 1500_000L,
                    movingDurationMs = 1500_000L,
                    avgSpeedMps = 3.0 + idx * 0.2,
                    maxSpeedMps = 4.2,
                    elevationGainMeters = 20.0,
                    estimatedCalories = 300,
                    encodedPolyline = "[]",
                    splitsJson = "[]",
                    aiAnalysisSummary = null,
                    aiAnalysisJson = null,
                    syncStatus = "PENDING"
                )
            )
        }

        val lastTwo = dao.observeLastTwoBySport("u1", "RUNNING").first()
        assertEquals(2, lastTwo.size)
        assertEquals("run_2", lastTwo[0].activityId)
        assertEquals("run_1", lastTwo[1].activityId)

        dao.upsertActiveSession(
            ActiveSessionEntity(
                userId = "u1",
                activityId = "active_1",
                sportType = "RUNNING",
                startTimeMs = 5000L,
                movingDurationMs = 45_000L,
                lastTickMs = 50_000L,
                distanceMeters = 150.0,
                maxSpeedMps = 3.8,
                elevationGainMeters = 2.0,
                hasReliableElevation = true,
                isManuallyPaused = false,
                lastAnnouncedSplitIndex = 0
            )
        )
        val recovered = dao.getActiveSession("u1")
        assertNotNull(recovered)
        assertEquals("active_1", recovered?.activityId)

        dao.clearActiveSession("u1")
        assertNull(dao.getActiveSession("u1"))
    }
}
