package com.example.domain

/**
 * Computes the adaptive auto-pause speed threshold from the athlete's last 2 completed
 * activities in the selected sport, scaled by the user's sensitivity ratio (0.20..0.75),
 * or uses a manual override when explicitly configured.
 */
object AutoPauseEngine {

    private val defaultThresholdsMps = mapOf(
        SportType.RUNNING to 1.15,  // ~4.1 km/h
        SportType.CYCLING to 2.20,  // ~7.9 km/h
        SportType.WALKING to 0.55   // ~2.0 km/h
    )

    private val sportBoundsMps = mapOf(
        SportType.RUNNING to (0.60 to 2.80),  // 2.2 - 10.1 km/h
        SportType.CYCLING to (1.10 to 5.50),  // 4.0 - 19.8 km/h
        SportType.WALKING to (0.35 to 1.40)   // 1.3 - 5.0 km/h
    )

    fun calibrate(
        sportType: SportType,
        lastTwoActivities: List<ActivityRecord>,
        sensitivityRatio: Double,
        manualOverrideMps: Double
    ): AutoPauseCalibration {
        val clampedSensitivity = sensitivityRatio.coerceIn(0.20, 0.75)
        val (minBound, maxBound) = sportBoundsMps[sportType] ?: (0.5 to 3.0)

        if (manualOverrideMps > 0.05) {
            return AutoPauseCalibration(
                sportType = sportType,
                thresholdMps = manualOverrideMps.coerceIn(minBound, maxBound),
                isAdaptiveFromLastTwo = false,
                basedOnActivityCount = lastTwoActivities.size,
                recentAverageSpeedMps = lastTwoActivities.take(2)
                    .map { it.avgSpeedMps }
                    .filter { it > 0.0 }
                    .takeIf { it.isNotEmpty() }
                    ?.average(),
                sensitivityRatio = clampedSensitivity,
                isManualOverride = true
            )
        }

        val validRecent = lastTwoActivities.take(2).filter { it.avgSpeedMps > 0.1 }
        if (validRecent.size >= 2) {
            // Weight the most recent activity 60% and the prior one 40%
            val weightedAvgMps = validRecent[0].avgSpeedMps * 0.60 + validRecent[1].avgSpeedMps * 0.40
            val derivedThreshold = (weightedAvgMps * clampedSensitivity).coerceIn(minBound, maxBound)
            return AutoPauseCalibration(
                sportType = sportType,
                thresholdMps = derivedThreshold,
                isAdaptiveFromLastTwo = true,
                basedOnActivityCount = 2,
                recentAverageSpeedMps = weightedAvgMps,
                sensitivityRatio = clampedSensitivity,
                isManualOverride = false
            )
        }

        // Cold-start fallback when < 2 activities recorded for this sport
        val baselineDefault = defaultThresholdsMps[sportType] ?: 1.0
        val scaledDefault = (baselineDefault * (clampedSensitivity / 0.40)).coerceIn(minBound, maxBound)
        return AutoPauseCalibration(
            sportType = sportType,
            thresholdMps = scaledDefault,
            isAdaptiveFromLastTwo = false,
            basedOnActivityCount = validRecent.size,
            recentAverageSpeedMps = validRecent.firstOrNull()?.avgSpeedMps,
            sensitivityRatio = clampedSensitivity,
            isManualOverride = false
        )
    }
}

class AutoPauseStateMachine(
    private var thresholdMps: Double,
    private val pauseDebounceMs: Long = 4000L,
    private val resumeDebounceMs: Long = 2000L
) {
    private var belowThresholdSinceMs: Long? = null
    private var aboveThresholdSinceMs: Long? = null
    var isAutoPaused: Boolean = false
        private set

    fun updateThreshold(newThresholdMps: Double) {
        thresholdMps = newThresholdMps
    }

    fun evaluate(speedMps: Double, nowMs: Long, enabled: Boolean): Boolean {
        if (!enabled) {
            isAutoPaused = false
            belowThresholdSinceMs = null
            aboveThresholdSinceMs = null
            return false
        }

        val resumeThreshold = thresholdMps * 1.15 // small hysteresis gap to avoid ping-ponging

        if (!isAutoPaused) {
            aboveThresholdSinceMs = null
            if (speedMps < thresholdMps) {
                val start = belowThresholdSinceMs ?: nowMs.also { belowThresholdSinceMs = it }
                if (nowMs - start >= pauseDebounceMs) {
                    isAutoPaused = true
                    belowThresholdSinceMs = null
                }
            } else {
                belowThresholdSinceMs = null
            }
        } else {
            belowThresholdSinceMs = null
            if (speedMps >= resumeThreshold) {
                val start = aboveThresholdSinceMs ?: nowMs.also { aboveThresholdSinceMs = it }
                if (nowMs - start >= resumeDebounceMs) {
                    isAutoPaused = false
                    aboveThresholdSinceMs = null
                }
            } else {
                aboveThresholdSinceMs = null
            }
        }
        return isAutoPaused
    }

    fun reset() {
        isAutoPaused = false
        belowThresholdSinceMs = null
        aboveThresholdSinceMs = null
    }
}
