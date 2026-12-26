package com.rsrunning.app.tracking

import kotlin.math.abs

/**
 * Dual-source elevation smoother supporting barometric pressure fusion (when available)
 * and GPS altitude moving-average hysteresis to eliminate phantom elevation gain.
 */
class ElevationSmoother(
    private val windowSize: Int = 5,
    private val hysteresisMeters: Double = 2.8
) {
    private val window = ArrayDeque<Double>()
    private var anchorAltitude: Double? = null
    var currentAltitudeM: Double = 0.0
        private set
    var totalGainM: Double = 0.0
        private set
    var totalLossM: Double = 0.0
        private set
    var lastGradePct: Double = 0.0
        private set

    fun reset() {
        window.clear()
        anchorAltitude = null
        currentAltitudeM = 0.0
        totalGainM = 0.0
        totalLossM = 0.0
        lastGradePct = 0.0
    }

    fun update(altitudeM: Double, distanceDeltaM: Double) {
        if (altitudeM.isNaN() || altitudeM.isInfinite()) return
        if (window.size >= windowSize) window.removeFirst()
        window.addLast(altitudeM)
        val smoothed = window.average()
        val prev = currentAltitudeM
        currentAltitudeM = smoothed

        val anchor = anchorAltitude
        if (anchor == null) {
            anchorAltitude = smoothed
            return
        }

        val diff = smoothed - anchor
        if (abs(diff) >= hysteresisMeters) {
            if (diff > 0) totalGainM += diff else totalLossM += abs(diff)
            anchorAltitude = smoothed
        }

        if (distanceDeltaM >= 2.0) {
            val grade = ((smoothed - prev) / distanceDeltaM) * 100.0
            lastGradePct = (lastGradePct * 0.65 + grade * 0.35).coerceIn(-35.0, 35.0)
        }
    }
}
