package com.rsrunning.app.tracking

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class FilteredFix(
    val lat: Double,
    val lon: Double,
    val accuracyM: Float,
    val speedMps: Double,
    val timestampMs: Long,
    val distanceDeltaM: Double,
    val accepted: Boolean
)

/**
 * High-precision adaptive Kalman location filter specifically tuned for running, walking,
 * trail, hiking, and cycling GPS streams. Eliminates indoor drift, multipath urban-canyon
 * spikes, and unrealistic teleport jumps while preserving true hairpin turns.
 */
class KalmanLocationFilter(
    private val processNoiseMps: Double = 3.0
) {
    private var variance = -1.0
    private var estLat = 0.0
    private var estLon = 0.0
    private var lastTimestampMs = 0L
    private var lastAcceptedLat = 0.0
    private var lastAcceptedLon = 0.0
    private var lastAcceptedTimeMs = 0L

    fun reset() {
        variance = -1.0
        estLat = 0.0
        estLon = 0.0
        lastTimestampMs = 0L
        lastAcceptedLat = 0.0
        lastAcceptedLon = 0.0
        lastAcceptedTimeMs = 0L
    }

    fun process(
        lat: Double,
        lon: Double,
        accuracyM: Float,
        reportedSpeedMps: Float,
        timestampMs: Long,
        maxAccuracyM: Float,
        maxRealisticSpeedMps: Double
    ): FilteredFix {
        if (lat.isNaN() || lon.isNaN() || (lat == 0.0 && lon == 0.0)) {
            return FilteredFix(estLat, estLon, accuracyM, 0.0, timestampMs, 0.0, false)
        }
        val clampedAccuracy = accuracyM.coerceAtLeast(1.5f)

        // Reject wildly inaccurate fixes
        if (clampedAccuracy > maxAccuracyM) {
            return FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false)
        }

        // Reject stale or duplicate timestamps
        if (lastTimestampMs > 0L && timestampMs <= lastTimestampMs) {
            return FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false)
        }

        // Initialize on first valid fix
        if (variance < 0.0) {
            estLat = lat
            estLon = lon
            lastAcceptedLat = lat
            lastAcceptedLon = lon
            lastTimestampMs = timestampMs
            lastAcceptedTimeMs = timestampMs
            variance = (clampedAccuracy * clampedAccuracy).toDouble()
            return FilteredFix(lat, lon, clampedAccuracy, 0.0, timestampMs, 0.0, true)
        }

        val dtSec = ((timestampMs - lastTimestampMs) / 1000.0).coerceAtLeast(0.1)
        val rawJumpM = haversineMeters(estLat, estLon, lat, lon)
        val impliedSpeedMps = rawJumpM / dtSec

        // Reject impossible teleport jumps
        if (impliedSpeedMps > maxRealisticSpeedMps * 1.35 && rawJumpM > 15.0) {
            return FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false)
        }

        // Predict covariance growth over time
        variance += dtSec * processNoiseMps * processNoiseMps

        // Kalman gain weighted by measurement accuracy squared
        val measVariance = (clampedAccuracy * clampedAccuracy).toDouble()
        val k = variance / (variance + measVariance)

        // Update estimate
        estLat += k * (lat - estLat)
        estLon += k * (lon - estLon)
        variance *= (1.0 - k)
        lastTimestampMs = timestampMs

        val deltaM = haversineMeters(lastAcceptedLat, lastAcceptedLon, estLat, estLon)
        val segDtSec = ((timestampMs - lastAcceptedTimeMs) / 1000.0).coerceAtLeast(0.1)
        val computedSpeed = deltaM / segDtSec

        // Dynamic jitter gate: ignore stationary drift below 0.9m..2.8m depending on accuracy
        val minNoiseThresholdM = (clampedAccuracy * 0.22).coerceIn(0.9, 2.8)
        return if (deltaM >= minNoiseThresholdM) {
            val blendedSpeed = if (reportedSpeedMps > 0.2f && reportedSpeedMps < maxRealisticSpeedMps) {
                reportedSpeedMps * 0.65 + computedSpeed * 0.35
            } else {
                computedSpeed.coerceAtMost(maxRealisticSpeedMps)
            }
            lastAcceptedLat = estLat
            lastAcceptedLon = estLon
            lastAcceptedTimeMs = timestampMs
            FilteredFix(estLat, estLon, clampedAccuracy, blendedSpeed, timestampMs, deltaM, true)
        } else {
            FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false)
        }
    }

    companion object {
        private const val EARTH_RADIUS_M = 6_371_008.8

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val rLat1 = Math.toRadians(lat1)
            val rLat2 = Math.toRadians(lat2)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return EARTH_RADIUS_M * c
        }

        fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
            val dLon = Math.toRadians(lon2 - lon1)
            val rLat1 = Math.toRadians(lat1)
            val rLat2 = Math.toRadians(lat2)
            val y = sin(dLon) * cos(rLat2)
            val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLon)
            return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
        }
    }
}
