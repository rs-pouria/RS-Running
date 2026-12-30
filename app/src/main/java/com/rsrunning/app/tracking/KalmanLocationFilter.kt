package com.rsrunning.app.tracking

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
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
 * 4-State Constant-Velocity Kalman Filter in a local metric ENU (East-North-Up) frame.
 *
 * State vector:   s = [x, y, vx, vy]   (meters & m/s relative to first valid fix)
 * Measurements:   Position (x, y) weighted by horizontal accuracy^2
 *                 + GNSS Doppler velocity (vx, vy) weighted by speedAccuracy^2 when bearing exists.
 *
 * Also layers:
 * - Monotonic timestamp support (elapsedRealtimeNanos) immune to wall-clock jumps
 * - IMU-adaptive acceleration process noise Q
 * - Anti-teleport multipath spike rejection
 * - ZUPT (Zero-Velocity Update) suppressing drift at traffic lights / stops
 *
 * Design inspired by maddevsio/mad-location-manager-lib.
 */
class KalmanLocationFilter(
    private val baseAccelNoiseMps2: Double = 1.65
) {
    private var initialized = false
    private var originLat = 0.0
    private var originLon = 0.0
    private var cosOriginLat = 1.0

    // State [x, y, vx, vy]
    private var x = 0.0
    private var y = 0.0
    private var vx = 0.0
    private var vy = 0.0

    // Decoupled 2x2 covariance blocks for (x, vx) and (y, vy) — exact for isotropic horizontal ENU motion
    private var pXX = 0.0
    private var pXVx = 0.0
    private var pVxVx = 0.0
    private var pYY = 0.0
    private var pYVy = 0.0
    private var pVyVy = 0.0

    private var lastTimeNanos = 0L
    private var lastAcceptedX = 0.0
    private var lastAcceptedY = 0.0
    private var lastAcceptedTimeNanos = 0L

    var rejectedSpikes: Int = 0
        private set
    var rejectedLowAccuracy: Int = 0
        private set
    var zuptSuppressedCount: Int = 0
        private set
    var lastConfidencePct: Int = 0
        private set

    fun reset() {
        initialized = false
        originLat = 0.0
        originLon = 0.0
        cosOriginLat = 1.0
        x = 0.0
        y = 0.0
        vx = 0.0
        vy = 0.0
        pXX = 0.0
        pXVx = 0.0
        pVxVx = 0.0
        pYY = 0.0
        pYVy = 0.0
        pVyVy = 0.0
        lastTimeNanos = 0L
        lastAcceptedX = 0.0
        lastAcceptedY = 0.0
        lastAcceptedTimeNanos = 0L
        rejectedSpikes = 0
        rejectedLowAccuracy = 0
        zuptSuppressedCount = 0
        lastConfidencePct = 0
    }

    /**
     * Processes a single GNSS fix in the local ENU constant-velocity filter.
     *
     * @param timestampMs Wall-clock epoch timestamp (stored on track points & returned to caller)
     * @param elapsedRealtimeNanos Monotonic timestamp from `Location.getElapsedRealtimeNanos()` when available
     * @param bearingDeg Optional travel bearing in degrees (0=North, 90=East) for Doppler velocity vector fusion
     */
    @Suppress("LongParameterList")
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
        imuStationary: Boolean = false,
        elapsedRealtimeNanos: Long = 0L,
        bearingDeg: Float = Float.NaN
    ): FilteredFix {
        val monoNanos = if (elapsedRealtimeNanos > 0L) elapsedRealtimeNanos else timestampMs * 1_000_000L
        val clampedAcc = accuracyM.coerceAtLeast(1.5f)
        val conf = ((1.0 - ((clampedAcc - 3f) / 38f)) * 100.0).toInt().coerceIn(5, 100)
        lastConfidencePct = conf

        val invalidCoord = lat.isNaN() || lon.isNaN() || (lat == 0.0 && lon == 0.0)
        val outOfOrder = initialized && monoNanos <= lastTimeNanos
        if (invalidCoord || clampedAcc > maxAccuracyM || outOfOrder) {
            if (!invalidCoord && clampedAcc > maxAccuracyM) rejectedLowAccuracy++
            return rejectedFix(clampedAcc, timestampMs, conf)
        }

        if (!initialized) {
            initializeState(lat, lon, clampedAcc, monoNanos)
            return FilteredFix(lat, lon, clampedAcc, 0.0, timestampMs, 0.0, true, conf)
        }

        val measX = toEastMeters(lon)
        val measY = toNorthMeters(lat)
        val dtSec = ((monoNanos - lastTimeNanos) / 1_000_000_000.0).coerceIn(0.05, 30.0)
        val rawJumpM = hypot(measX - x, measY - y)

        if (rawJumpM / dtSec > maxRealisticSpeedMps * 1.35 && rawJumpM > 15.0) {
            rejectedSpikes++
            return rejectedFix(clampedAcc, timestampMs, conf)
        }

        predict(dtSec, imuMotionScale)
        updatePosition(measX, measY, clampedAcc.toDouble())
        updateVelocityIfValid(reportedSpeedMps.toDouble(), speedAccuracyMps.toDouble(), bearingDeg, maxRealisticSpeedMps)
        lastTimeNanos = monoNanos

        return finalizeFix(clampedAcc, reportedSpeedMps, speedAccuracyMps, maxRealisticSpeedMps, imuStationary, monoNanos, timestampMs, conf)
    }

    private fun initializeState(lat: Double, lon: Double, accuracyM: Float, monoNanos: Long) {
        initialized = true
        originLat = lat
        originLon = lon
        cosOriginLat = cos(Math.toRadians(lat)).coerceAtLeast(0.05)
        x = 0.0
        y = 0.0
        vx = 0.0
        vy = 0.0
        val posVar = (accuracyM * accuracyM).toDouble()
        val velVar = 9.0 // (3 m/s)^2 initial velocity uncertainty
        pXX = posVar
        pYY = posVar
        pXVx = 0.0
        pYVy = 0.0
        pVxVx = velVar
        pVyVy = velVar
        lastTimeNanos = monoNanos
        lastAcceptedX = 0.0
        lastAcceptedY = 0.0
        lastAcceptedTimeNanos = monoNanos
    }

    private fun predict(dt: Double, imuMotionScale: Float) {
        // State transition: x += vx * dt; y += vy * dt
        x += vx * dt
        y += vy * dt

        val sigmaA = baseAccelNoiseMps2 * imuMotionScale.coerceIn(0.25f, 1.8f).toDouble()
        val q = sigmaA * sigmaA
        val dt2 = dt * dt
        val dt3 = dt2 * dt
        val dt4 = dt3 * dt

        // White-noise constant acceleration covariance Q = sigmaA^2 * [[dt^4/4, dt^3/2], [dt^3/2, dt^2]]
        val qPP = 0.25 * dt4 * q
        val qPV = 0.5 * dt3 * q
        val qVV = dt2 * q

        val nextPXX = pXX + 2.0 * dt * pXVx + dt2 * pVxVx + qPP
        val nextPXVx = pXVx + dt * pVxVx + qPV
        val nextPVxVx = pVxVx + qVV
        pXX = nextPXX
        pXVx = nextPXVx
        pVxVx = nextPVxVx

        val nextPYY = pYY + 2.0 * dt * pYVy + dt2 * pVyVy + qPP
        val nextPYVy = pYVy + dt * pVyVy + qPV
        val nextPVyVy = pVyVy + qVV
        pYY = nextPYY
        pYVy = nextPYVy
        pVyVy = nextPVyVy
    }

    private fun updatePosition(measX: Double, measY: Double, accuracyM: Double) {
        val r = accuracyM * accuracyM

        // East axis
        val sX = pXX + r
        val kX = pXX / sX
        val kVx = pXVx / sX
        val innovX = measX - x
        x += kX * innovX
        vx += kVx * innovX
        pXX -= kX * pXX
        pXVx -= kX * pXVx
        pVxVx = (pVxVx - kVx * pXVx).coerceAtLeast(0.01)

        // North axis
        val sY = pYY + r
        val kY = pYY / sY
        val kVy = pYVy / sY
        val innovY = measY - y
        y += kY * innovY
        vy += kVy * innovY
        pYY -= kY * pYY
        pYVy -= kY * pYVy
        pVyVy = (pVyVy - kVy * pYVy).coerceAtLeast(0.01)
    }

    private fun updateVelocityIfValid(
        speedMps: Double,
        speedAccMps: Double,
        bearingDeg: Float,
        maxRealisticSpeedMps: Double
    ) {
        if (bearingDeg.isNaN() || speedMps <= 0.15 || speedMps > maxRealisticSpeedMps * 1.15) return
        val rad = Math.toRadians(bearingDeg.toDouble())
        val measVx = speedMps * sin(rad)
        val measVy = speedMps * cos(rad)
        val velSigma = when {
            speedAccMps in 0.05..2.5 -> speedAccMps
            speedAccMps > 2.5 -> speedAccMps
            else -> 0.85
        }
        val rVel = velSigma * velSigma

        val sVx = pVxVx + rVel
        val kX = pXVx / sVx
        val kVx = pVxVx / sVx
        val innovVx = measVx - vx
        x += kX * innovVx
        vx += kVx * innovVx
        pXX = (pXX - kX * pXVx).coerceAtLeast(0.25)
        pXVx -= kVx * pXVx
        pVxVx = (pVxVx - kVx * pVxVx).coerceAtLeast(0.01)

        val sVy = pVyVy + rVel
        val kY = pYVy / sVy
        val kVy = pVyVy / sVy
        val innovVy = measVy - vy
        y += kY * innovVy
        vy += kVy * innovVy
        pYY = (pYY - kY * pYVy).coerceAtLeast(0.25)
        pYVy -= kVy * pYVy
        pVyVy = (pVyVy - kVy * pVyVy).coerceAtLeast(0.01)
    }

    @Suppress("LongParameterList")
    private fun finalizeFix(
        clampedAcc: Float,
        reportedSpeedMps: Float,
        speedAccuracyMps: Float,
        maxRealisticSpeedMps: Double,
        imuStationary: Boolean,
        monoNanos: Long,
        timestampMs: Long,
        conf: Int
    ): FilteredFix {
        val deltaM = hypot(x - lastAcceptedX, y - lastAcceptedY)
        val segDtSec = ((monoNanos - lastAcceptedTimeNanos) / 1_000_000_000.0).coerceAtLeast(0.1)
        val stateSpeed = hypot(vx, vy).coerceIn(0.0, maxRealisticSpeedMps)
        val posSpeed = (deltaM / segDtSec).coerceIn(0.0, maxRealisticSpeedMps)

        // ZUPT (Zero-Velocity Update): damp state velocity & suppress wander while standing still
        if (imuStationary && deltaM < (clampedAcc * 0.75).coerceIn(3.5, 14.0) && reportedSpeedMps < 0.7f) {
            vx *= 0.15
            vy *= 0.15
            zuptSuppressedCount++
            return FilteredFix(toLat(y), toLon(x), clampedAcc, 0.0, timestampMs, 0.0, false, conf)
        }

        val minNoiseThresholdM = (clampedAcc * 0.22).coerceIn(0.9, 2.8)
        if (deltaM < minNoiseThresholdM) {
            return FilteredFix(toLat(y), toLon(x), clampedAcc, stateSpeed, timestampMs, 0.0, false, conf)
        }

        val fusedSpeed = fuseDopplerSpeed(
            dopplerMps = reportedSpeedMps.toDouble(),
            dopplerAccMps = speedAccuracyMps.toDouble(),
            stateSpeedMps = (stateSpeed * 0.55 + posSpeed * 0.45),
            maxRealisticSpeedMps = maxRealisticSpeedMps
        )
        lastAcceptedX = x
        lastAcceptedY = y
        lastAcceptedTimeNanos = monoNanos
        return FilteredFix(toLat(y), toLon(x), clampedAcc, fusedSpeed, timestampMs, deltaM, true, conf)
    }

    private fun rejectedFix(acc: Float, timestampMs: Long, conf: Int): FilteredFix =
        FilteredFix(
            lat = if (initialized) toLat(y) else 0.0,
            lon = if (initialized) toLon(x) else 0.0,
            accuracyM = acc,
            speedMps = 0.0,
            timestampMs = timestampMs,
            distanceDeltaM = 0.0,
            accepted = false,
            confidencePct = conf
        )

    private fun toEastMeters(lon: Double): Double =
        (lon - originLon) * METERS_PER_DEGREE_LAT * cosOriginLat

    private fun toNorthMeters(lat: Double): Double =
        (lat - originLat) * METERS_PER_DEGREE_LAT

    private fun toLat(northM: Double): Double =
        originLat + (northM / METERS_PER_DEGREE_LAT)

    private fun toLon(eastM: Double): Double =
        originLon + (eastM / (METERS_PER_DEGREE_LAT * cosOriginLat))

    private fun fuseDopplerSpeed(
        dopplerMps: Double,
        dopplerAccMps: Double,
        stateSpeedMps: Double,
        maxRealisticSpeedMps: Double
    ): Double {
        if (dopplerMps <= 0.15 || dopplerMps > maxRealisticSpeedMps * 1.15) {
            return stateSpeedMps.coerceAtMost(maxRealisticSpeedMps)
        }
        val dopplerWeight = when {
            dopplerAccMps in 0.05..0.6 -> 0.80
            dopplerAccMps in 0.6..1.5 -> 0.68
            dopplerAccMps > 1.5 -> 0.42
            else -> 0.62
        }
        return (dopplerMps * dopplerWeight + stateSpeedMps * (1.0 - dopplerWeight))
            .coerceIn(0.0, maxRealisticSpeedMps)
    }

    companion object {
        private const val EARTH_RADIUS_M = 6_371_008.8
        private const val METERS_PER_DEGREE_LAT = 111_195.08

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
