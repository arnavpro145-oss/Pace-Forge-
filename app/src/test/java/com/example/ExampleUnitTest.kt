package com.example

import com.example.data.repository.AiCoachRepository
import com.example.domain.ActivityRecord
import com.example.domain.AutoPauseEngine
import com.example.domain.AutoPauseStateMachine
import com.example.domain.ChatMessage
import com.example.domain.Formatters
import com.example.domain.GeoMath
import com.example.domain.SportType
import com.example.domain.TrackPoint
import com.example.domain.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    private fun sampleActivity(
        id: String,
        sport: SportType,
        avgSpeedMps: Double,
        startTimeMs: Long = 1_000_000L
    ) = ActivityRecord(
        activityId = id,
        userId = "user1",
        sportType = sport,
        title = "${sport.displayName} Test",
        startTimeMs = startTimeMs,
        endTimeMs = startTimeMs + 1_800_000L,
        distanceMeters = avgSpeedMps * 1800.0,
        elapsedDurationMs = 1_800_000L,
        movingDurationMs = 1_800_000L,
        avgSpeedMps = avgSpeedMps,
        maxSpeedMps = avgSpeedMps * 1.25,
        elevationGainMeters = 40.0,
        estimatedCalories = 320,
        trackPoints = emptyList(),
        splits = emptyList()
    )

    @Test
    fun `autopause calibrates from last two activities with 60-40 weighting`() {
        val newest = sampleActivity("a2", SportType.RUNNING, avgSpeedMps = 4.0, startTimeMs = 2_000_000L)
        val older = sampleActivity("a1", SportType.RUNNING, avgSpeedMps = 3.0, startTimeMs = 1_000_000L)

        // Weighted avg = 4.0 * 0.60 + 3.0 * 0.40 = 3.6 m/s; sensitivity = 0.50 -> 1.8 m/s
        val calibration = AutoPauseEngine.calibrate(
            sportType = SportType.RUNNING,
            lastTwoActivities = listOf(newest, older),
            sensitivityRatio = 0.50,
            manualOverrideMps = 0.0
        )

        assertTrue(calibration.isAdaptiveFromLastTwo)
        assertFalse(calibration.isManualOverride)
        assertEquals(2, calibration.basedOnActivityCount)
        assertEquals(3.6, calibration.recentAverageSpeedMps ?: 0.0, 0.001)
        assertEquals(1.8, calibration.thresholdMps, 0.001)
    }

    @Test
    fun `autopause falls back to baseline when fewer than two activities exist`() {
        val single = sampleActivity("a1", SportType.CYCLING, avgSpeedMps = 8.0)
        val calibration = AutoPauseEngine.calibrate(
            sportType = SportType.CYCLING,
            lastTwoActivities = listOf(single),
            sensitivityRatio = 0.40,
            manualOverrideMps = 0.0
        )

        assertFalse(calibration.isAdaptiveFromLastTwo)
        assertEquals(1, calibration.basedOnActivityCount)
        assertEquals(2.20, calibration.thresholdMps, 0.01)
    }

    @Test
    fun `autopause respects manual override and clamps to sport bounds`() {
        val calibration = AutoPauseEngine.calibrate(
            sportType = SportType.WALKING,
            lastTwoActivities = listOf(
                sampleActivity("a1", SportType.WALKING, 1.5),
                sampleActivity("a2", SportType.WALKING, 1.4)
            ),
            sensitivityRatio = 0.40,
            manualOverrideMps = 9.0 // exceeds walking max bound 1.40
        )

        assertTrue(calibration.isManualOverride)
        assertFalse(calibration.isAdaptiveFromLastTwo)
        assertEquals(1.40, calibration.thresholdMps, 0.001)
    }

    @Test
    fun `autopause state machine pauses and resumes with hysteresis`() {
        val sm = AutoPauseStateMachine(
            thresholdMps = 2.0,
            pauseDebounceMs = 4000L,
            resumeDebounceMs = 2000L
        )

        assertFalse(sm.evaluate(speedMps = 1.0, nowMs = 1000L, enabled = true))
        assertFalse(sm.evaluate(speedMps = 1.0, nowMs = 4500L, enabled = true))
        assertTrue(sm.evaluate(speedMps = 1.0, nowMs = 5000L, enabled = true))

        // Speed at 2.1 m/s is still inside 1.15x hysteresis gap (< 2.3 m/s), stays paused
        assertTrue(sm.evaluate(speedMps = 2.1, nowMs = 8000L, enabled = true))

        // Speed >= 2.3 m/s for 2s resumes
        assertTrue(sm.evaluate(speedMps = 2.5, nowMs = 9000L, enabled = true))
        assertFalse(sm.evaluate(speedMps = 2.5, nowMs = 11000L, enabled = true))
    }

    @Test
    fun `geomath haversine and calorie estimation produce plausible values`() {
        val dist = GeoMath.haversineMeters(37.7749, -122.4194, 37.7839, -122.4194)
        // ~0.009 degrees latitude ~ 1000 meters
        assertTrue(dist in 980.0..1020.0)

        val calories = GeoMath.estimateCalories(
            sportType = SportType.RUNNING,
            movingDurationMs = 3_600_000L,
            avgSpeedMps = 3.0, // 10.8 km/h -> MET 9.8
            weightKg = 70.0
        )
        assertEquals(686, calories)
    }

    @Test
    fun `geomath computes splits at unit distance boundaries`() {
        val points = listOf(
            TrackPoint(37.7749, -122.4194, altitudeMeters = 10.0, speedMps = 3.0, timestampMs = 0L),
            TrackPoint(37.7839, -122.4194, altitudeMeters = 25.0, speedMps = 3.0, timestampMs = 330_000L),
            TrackPoint(37.7929, -122.4194, altitudeMeters = 20.0, speedMps = 3.0, timestampMs = 660_000L)
        )
        val splits = GeoMath.computeSplits(points, splitUnitMeters = 1000.0)
        assertEquals(2, splits.size)
        assertEquals(1, splits[0].splitIndex)
        assertEquals(2, splits[1].splitIndex)
        assertEquals(15.0, splits[0].elevationDeltaMeters, 0.1)
    }

    @Test
    fun `formatters support metric and imperial conversions`() {
        assertEquals("5.00 km", Formatters.formatDistance(5000.0, UnitSystem.METRIC))
        assertEquals("3.11 mi", Formatters.formatDistance(5000.0, UnitSystem.IMPERIAL))
        assertEquals("10.8 km/h", Formatters.formatSpeed(3.0, UnitSystem.METRIC))
        assertEquals("6.7 mph", Formatters.formatSpeed(3.0, UnitSystem.IMPERIAL))
        assertEquals("5:00 /km", Formatters.formatPace(1000.0 / 300.0, UnitSystem.METRIC))
        assertEquals("05:00", Formatters.formatDuration(300_000L))
    }

    @Test
    fun `sanitizeChatHistory enforces alternating user and model turns ending on model`() {
        val raw = listOf(
            ChatMessage("0", "model", "leading notice"),
            ChatMessage("1", "user", "failed first question"),
            ChatMessage("2", "user", "second question"),
            ChatMessage("3", "model", "good answer"),
            ChatMessage("4", "model", "duplicate model"),
            ChatMessage("5", "user", "unanswered trailing question")
        )
        val clean = AiCoachRepository.sanitizeChatHistory(raw)
        assertEquals(2, clean.size)
        assertEquals("user", clean[0].role)
        assertEquals("second question", clean[0].content)
        assertEquals("model", clean[1].role)
        assertEquals("good answer", clean[1].content)
    }

    @Test
    fun `formatAiError surfaces actionable messages for app check and network errors`() {
        val appCheckErr = IllegalStateException("HTTP 403 App Check token rejected")
        assertTrue(AiCoachRepository.formatAiError(appCheckErr).contains("403"))

        val netErr = RuntimeException("Unable to resolve host", java.net.UnknownHostException("firebase"))
        assertTrue(AiCoachRepository.formatAiError(netErr).contains("Network error"))
    }
}
