package com.example.tracking

import com.example.domain.AutoPauseCalibration
import com.example.domain.GpsSignalQuality
import com.example.domain.LiveTrackingState
import com.example.domain.SportType
import com.example.domain.TrackPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object TrackingStateHolder {
    private val _state = MutableStateFlow(LiveTrackingState())
    val state: StateFlow<LiveTrackingState> = _state.asStateFlow()

    fun update(transform: (LiveTrackingState) -> LiveTrackingState) {
        _state.update(transform)
    }

    fun setRecoverableSession(hasRecoverable: Boolean, sportType: SportType? = null) {
        _state.update {
            it.copy(
                hasRecoverableSession = hasRecoverable,
                sportType = sportType ?: it.sportType
            )
        }
    }

    fun updateCalibration(calibration: AutoPauseCalibration) {
        _state.update { it.copy(autoPauseCalibration = calibration) }
    }

    fun updatePassiveLocation(point: TrackPoint, accuracy: Float) {
        val quality = when {
            accuracy <= 10f -> GpsSignalQuality.STRONG
            accuracy <= 25f -> GpsSignalQuality.FAIR
            else -> GpsSignalQuality.POOR
        }
        _state.update {
            if (it.isRecording) it else it.copy(
                currentLocation = point,
                gpsAccuracyMeters = accuracy,
                gpsQuality = quality
            )
        }
    }

    fun reset() {
        val prevSport = _state.value.sportType
        val prevCalibration = _state.value.autoPauseCalibration
        val prevLocation = _state.value.currentLocation
        val prevAcc = _state.value.gpsAccuracyMeters
        val prevQuality = _state.value.gpsQuality
        _state.value = LiveTrackingState(
            sportType = prevSport,
            autoPauseCalibration = prevCalibration,
            currentLocation = prevLocation,
            gpsAccuracyMeters = prevAcc,
            gpsQuality = prevQuality
        )
    }
}
