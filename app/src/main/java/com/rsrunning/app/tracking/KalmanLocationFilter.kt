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
    val accepted: Boolean,
    val confidencePct: Int = 100
)

/**
 * IMU-Assisted Adaptive 2D Kalman Location Filter with GNSS Doppler Speed Fusion & ZUPT.
 *
 * Design patterns inspired by:
 * - maddevsio/mad-location-manager-lib (accelerometer + GPS Kalman fusion)
 * - KotLetaallReady/adaptive-kalman-filter-sdk (dynamic process-noise adaptation)
 * - erkinavcii/Running_Tracker (GNSS Doppler speed weighting for crisp sprint pacing)
 */
class KalmanLocationFilter(
    private val baseProcessNoiseMps: Double = 2.8
) {
    private var variance = -1.0
    private var estLat = 0.0
    private var estLon = 0.0
    private var lastTimestampMs = 0L
    private var lastAcceptedLat = 0.0
    private var lastAcceptedLon = 0.0
    private var lastAcceptedTimeMs = 0L

    var rejectedSpikes: Int = 0
        private set
    var rejectedLowAccuracy: Int = 0
        private set
    var zuptSuppressedCount: Int = 0
        private set
    var lastConfidencePct: Int = 0
        private set

    fun reset() {
        variance = -1.0
        estLat = 0.0
        estLon = 0.0
        lastTimestampMs = 0L
        lastAcceptedLat = 0.0
        lastAcceptedLon = 0.0
        lastAcceptedTimeMs = 0L
        rejectedSpikes = 0
        rejectedLowAccuracy = 0
        zuptSuppressedCount = 0
        lastConfidencePct = 0
    }

    /**
     * @param reportedSpeedMps GNSS Doppler speed (from location.speed when available)
     * @param speedAccuracyMps 1-sigma Doppler speed uncertainty (API 26+ location.speedAccuracyMetersPerSecond)
     * @param imuMotionScale Dynamic multiplier from accelerometer energy (0.25 stationary .. 1.6 sprint)
     * @param imuStationary True when IMU detects sustained stillness (triggers Zero-Velocity Update)
     */
    fun process(
        lat: Double,
        lon: Double,
        accuracyM: Float,
        reportedSpeedMps: Float,
        timestampMs: Long,
        maxAccuracyM: Float,
        maxRealisticSpeedMps: Double,
        speedAccuracyMps: Float = 0f,
        imuMotionScale: Float = 1.0f,
        imuStationary: Boolean = false
    ): FilteredFix {
        if (lat.isNaN() || lon.isNaN() || (lat == 0.0 && lon == 0.0)) {
            return FilteredFix(estLat, estLon, accuracyM, 0.0, timestampMs, 0.0, false, 0)
        }
        val clampedAccuracy = accuracyM.coerceAtLeast(1.5f)

        // Accuracy confidence score (5m -> ~95%, 15m -> ~65%, 30m -> ~25%)
        val conf = ((1.0 - ((clampedAccuracy - 3f) / 38f)) * 100.0).toInt().coerceIn(5, 100)
        lastConfidencePct = conf

        if (clampedAccuracy > maxAccuracyM) {
            rejectedLowAccuracy++
            return FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false, conf)
        }

        if (lastTimestampMs > 0L && timestampMs <= lastTimestampMs) {
            return FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false, conf)
        }

        // First valid fix initializes filter state
        if (variance < 0.0) {
            estLat = lat
            estLon = lon
            lastAcceptedLat = lat
            lastAcceptedLon = lon
            lastTimestampMs = timestampMs
            lastAcceptedTimeMs = timestampMs
            variance = (clampedAccuracy * clampedAccuracy).toDouble()
            return FilteredFix(lat, lon, clampedAccuracy, 0.0, timestampMs, 0.0, true, conf)
        }

        val dtSec = ((timestampMs - lastTimestampMs) / 1000.0).coerceAtLeast(0.1)
        val rawJumpM = haversineMeters(estLat, estLon, lat, lon)
        val impliedSpeedMps = rawJumpM / dtSec

        // Anti-teleport multipath spike rejection
        if (impliedSpeedMps > maxRealisticSpeedMps * 1.35 && rawJumpM > 15.0) {
            rejectedSpikes++
            return FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false, conf)
        }

        // Adaptive process noise Q modulated by live IMU movement energy
        val clampedMotion = imuMotionScale.coerceIn(0.25f, 1.8f).toDouble()
        val adaptiveQ = baseProcessNoiseMps * clampedMotion
        variance += dtSec * adaptiveQ * adaptiveQ

        val measVariance = (clampedAccuracy * clampedAccuracy).toDouble()
        val k = variance / (variance + measVariance)

        estLat += k * (lat - estLat)
        estLon += k * (lon - estLon)
        variance *= (1.0 - k)
        lastTimestampMs = timestampMs

        val deltaM = haversineMeters(lastAcceptedLat, lastAcceptedLon, estLat, estLon)
        val segDtSec = ((timestampMs - lastAcceptedTimeMs) / 1000.0).coerceAtLeast(0.1)
        val positionSpeed = deltaM / segDtSec

        // ZUPT (Zero-Velocity Update): suppress GPS wander while athlete stands still at a light
        if (imuStationary && deltaM < (clampedAccuracy * 0.75).coerceIn(3.5, 14.0) && reportedSpeedMps < 0.7f) {
            zuptSuppressedCount++
            return FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false, conf)
        }

        // Dynamic jitter gate
        val minNoiseThresholdM = (clampedAccuracy * 0.22).coerceIn(0.9, 2.8)
        return if (deltaM >= minNoiseThresholdM) {
            // GNSS Doppler speed fusion weighted inversely by speedAccuracyMetersPerSecond
            val fusedSpeed = fuseDopplerSpeed(
                dopplerMps = reportedSpeedMps.toDouble(),
                dopplerAccMps = speedAccuracyMps.toDouble(),
                posSpeedMps = positionSpeed,
                maxRealisticSpeedMps = maxRealisticSpeedMps
            )
            lastAcceptedLat = estLat
            lastAcceptedLon = estLon
            lastAcceptedTimeMs = timestampMs
            FilteredFix(estLat, estLon, clampedAccuracy, fusedSpeed, timestampMs, deltaM, true, conf)
        } else {
            FilteredFix(estLat, estLon, clampedAccuracy, 0.0, timestampMs, 0.0, false, conf)
        }
    }

    private fun fuseDopplerSpeed(
        dopplerMps: Double,
        dopplerAccMps: Double,
        posSpeedMps: Double,
        maxRealisticSpeedMps: Double
    ): Double {
        if (dopplerMps <= 0.15 || dopplerMps > maxRealisticSpeedMps * 1.15) {
            return posSpeedMps.coerceAtMost(maxRealisticSpeedMps)
        }
        // Higher confidence weight to GNSS Doppler when speedAccuracy is tight (< 1.5 m/s)
        val dopplerWeight = when {
            dopplerAccMps in 0.05..0.6 -> 0.85
            dopplerAccMps in 0.6..1.5 -> 0.72
            dopplerAccMps > 1.5 -> 0.45
            else -> 0.68
        }
        return (dopplerMps * dopplerWeight + posSpeedMps * (1.0 - dopplerWeight))
            .coerceIn(0.0, maxRealisticSpeedMps)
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
