package com.example.domain

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6371000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun totalDistanceMeters(points: List<TrackPoint>): Double {
        if (points.size < 2) return 0.0
        var sum = 0.0
        for (i in 1 until points.size) {
            sum += haversineMeters(
                points[i - 1].latitude, points[i - 1].longitude,
                points[i].latitude, points[i].longitude
            )
        }
        return sum
    }

    fun estimateCalories(
        sportType: SportType,
        movingDurationMs: Long,
        avgSpeedMps: Double,
        weightKg: Double
    ): Int {
        if (movingDurationMs <= 0L) return 0
        val hours = movingDurationMs / 3_600_000.0
        val kmh = avgSpeedMps * 3.6
        val met = when (sportType) {
            SportType.WALKING -> when {
                kmh < 3.5 -> 2.8
                kmh < 5.0 -> 3.5
                kmh < 6.5 -> 4.3
                else -> 5.0
            }
            SportType.RUNNING -> when {
                kmh < 7.0 -> 6.5
                kmh < 9.0 -> 8.3
                kmh < 11.0 -> 9.8
                kmh < 13.0 -> 11.5
                else -> 12.8
            }
            SportType.CYCLING -> when {
                kmh < 15.0 -> 4.8
                kmh < 20.0 -> 6.8
                kmh < 25.0 -> 8.5
                kmh < 30.0 -> 10.5
                else -> 12.5
            }
        }
        return (met * weightKg.coerceIn(35.0, 200.0) * hours).roundToInt().coerceAtLeast(0)
    }

    fun computeSplits(points: List<TrackPoint>, splitUnitMeters: Double): List<SplitMetric> {
        if (points.size < 2 || splitUnitMeters <= 0.0) return emptyList()
        val splits = mutableListOf<SplitMetric>()
        var accumulatedDist = 0.0
        var splitStartTime = points.first().timestampMs
        var splitStartAlt = points.first().altitudeMeters
        var splitIndex = 1
        var currentSplitDist = 0.0

        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            if (curr.isPausedPoint) continue
            val segDist = haversineMeters(prev.latitude, prev.longitude, curr.latitude, curr.longitude)
            currentSplitDist += segDist
            accumulatedDist += segDist

            if (currentSplitDist >= splitUnitMeters) {
                val durMs = (curr.timestampMs - splitStartTime).coerceAtLeast(1000L)
                val speed = currentSplitDist / (durMs / 1000.0)
                val elevDelta = if (splitStartAlt != null && curr.altitudeMeters != null) {
                    curr.altitudeMeters - splitStartAlt
                } else 0.0
                splits.add(
                    SplitMetric(
                        splitIndex = splitIndex++,
                        distanceMeters = currentSplitDist,
                        durationMs = durMs,
                        avgSpeedMps = speed,
                        elevationDeltaMeters = elevDelta
                    )
                )
                currentSplitDist = 0.0
                splitStartTime = curr.timestampMs
                splitStartAlt = curr.altitudeMeters
            }
        }
        return splits
    }

    fun encodeTrackPointsCompact(points: List<TrackPoint>, maxPoints: Int = 450): String {
        val sampled = if (points.size <= maxPoints) {
            points
        } else {
            val step = (points.size - 1).toDouble() / (maxPoints - 1)
            (0 until maxPoints).map { idx -> points[(idx * step).roundToInt().coerceIn(points.indices)] }
        }
        val arr = JSONArray()
        sampled.forEach { p ->
            val obj = JSONObject()
            obj.put("lat", p.latitude)
            obj.put("lng", p.longitude)
            if (p.altitudeMeters != null) obj.put("alt", (p.altitudeMeters * 10).roundToInt() / 10.0)
            obj.put("spd", (p.speedMps * 100).roundToInt() / 100.0)
            obj.put("t", p.timestampMs)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeTrackPointsCompact(raw: String?): List<TrackPoint> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                TrackPoint(
                    latitude = obj.getDouble("lat"),
                    longitude = obj.getDouble("lng"),
                    altitudeMeters = if (obj.has("alt")) obj.getDouble("alt") else null,
                    speedMps = obj.optDouble("spd", 0.0),
                    timestampMs = obj.optLong("t", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeSplits(splits: List<SplitMetric>): String {
        val arr = JSONArray()
        splits.forEach { s ->
            val obj = JSONObject()
            obj.put("idx", s.splitIndex)
            obj.put("dist", s.distanceMeters)
            obj.put("dur", s.durationMs)
            obj.put("spd", s.avgSpeedMps)
            obj.put("elev", s.elevationDeltaMeters)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeSplits(raw: String?): List<SplitMetric> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SplitMetric(
                    splitIndex = obj.optInt("idx", i + 1),
                    distanceMeters = obj.optDouble("dist", 0.0),
                    durationMs = obj.optLong("dur", 0L),
                    avgSpeedMps = obj.optDouble("spd", 0.0),
                    elevationDeltaMeters = obj.optDouble("elev", 0.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeElevationProfile(points: List<ElevationPoint>): String {
        val arr = JSONArray()
        points.forEach { pt ->
            val obj = JSONObject()
            obj.put("d", pt.distanceMeters)
            obj.put("e", pt.elevationMeters)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeElevationProfile(raw: String?): List<ElevationPoint> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ElevationPoint(
                    distanceMeters = obj.optDouble("d", 0.0),
                    elevationMeters = obj.optDouble("e", 0.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

object Formatters {
    fun formatDistance(meters: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.METRIC -> String.format(Locale.US, "%.2f km", meters / 1000.0)
            UnitSystem.IMPERIAL -> String.format(Locale.US, "%.2f mi", meters / 1609.344)
        }
    }

    fun formatDistanceValueOnly(meters: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.METRIC -> String.format(Locale.US, "%.2f", meters / 1000.0)
            UnitSystem.IMPERIAL -> String.format(Locale.US, "%.2f", meters / 1609.344)
        }
    }

    fun distanceUnitLabel(unitSystem: UnitSystem): String =
        if (unitSystem == UnitSystem.METRIC) "km" else "mi"

    fun speedUnitLabel(unitSystem: UnitSystem): String =
        if (unitSystem == UnitSystem.METRIC) "km/h" else "mph"

    fun paceUnitLabel(unitSystem: UnitSystem): String =
        if (unitSystem == UnitSystem.METRIC) "/km" else "/mi"

    fun formatSpeed(speedMps: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.METRIC -> String.format(Locale.US, "%.1f km/h", speedMps * 3.6)
            UnitSystem.IMPERIAL -> String.format(Locale.US, "%.1f mph", speedMps * 2.236936)
        }
    }

    fun formatPace(speedMps: Double, unitSystem: UnitSystem): String {
        if (speedMps < 0.25) return "--:--"
        val unitMeters = if (unitSystem == UnitSystem.METRIC) 1000.0 else 1609.344
        val secPerUnit = (unitMeters / speedMps).roundToInt().coerceIn(0, 5999)
        val mins = secPerUnit / 60
        val secs = secPerUnit % 60
        val suffix = if (unitSystem == UnitSystem.METRIC) "/km" else "/mi"
        return String.format(Locale.US, "%d:%02d %s", mins, secs, suffix)
    }

    fun formatPrimaryRate(speedMps: Double, sportType: SportType, unitSystem: UnitSystem): String {
        return if (sportType == SportType.CYCLING) {
            formatSpeed(speedMps, unitSystem)
        } else {
            formatPace(speedMps, unitSystem)
        }
    }

    fun formatElevation(meters: Double?, unitSystem: UnitSystem): String {
        if (meters == null) return "N/A"
        return when (unitSystem) {
            UnitSystem.METRIC -> String.format(Locale.US, "%.0f m", meters)
            UnitSystem.IMPERIAL -> String.format(Locale.US, "%.0f ft", meters * 3.28084)
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
