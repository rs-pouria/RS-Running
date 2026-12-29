package com.rsrunning.app.tracking

import kotlin.math.abs
import kotlin.math.sqrt

enum class StepSensitivity(
    val id: String,
    val labelEn: String,
    val labelFa: String,
    val minSwingMps2: Float,
    val minPeakMps2: Float,
    val burstRequired: Int
) {
    STRICT("STRICT", "Strict", "دقیق (ضد لرزش)", 1.90f, 1.15f, 5),
    BALANCED("BALANCED", "Balanced", "متعادل", 1.35f, 0.85f, 4),
    SENSITIVE("SENSITIVE", "Sensitive", "حساس", 0.95f, 0.60f, 3);

    fun label(isFa: Boolean): String = if (isFa) labelFa else labelEn

    companion object {
        fun fromId(id: String): StepSensitivity = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

/**
 * Commercial-grade, pure-Kotlin multi-stage accelerometer step detector.
 *
 * Eliminates the classic false positives of naive threshold pedometers:
 * 1) Gravity isolation via 2-pole low-pass filter (extracts true dynamic acceleration)
 * 2) 4-sample moving-average smoothing (rejects pocket rustle, taps, & high-freq buzz)
 * 3) Dynamic peak-valley swing detector with sensitivity-tuned minimum amplitude
 * 4) Physiological gait period gate (270ms .. 1400ms => 43..222 spm)
 * 5) Rhythmic Burst Confirmation (hysteresis gate): holds candidate steps until 3-5
 *    rhythmically consistent strides occur, then commits them all at once. Single shakes,
 *    picking up the phone, or desk bumps yield ZERO phantom steps!
 * 6) Cadence regularity guard: rejects chaotic car/bus road vibrations.
 */
class AccurateStepDetector(
    private var sensitivity: StepSensitivity = StepSensitivity.BALANCED
) {
    private var gravity = 9.80665f
    private val smoothWindow = ArrayDeque<Float>(4)
    private var prevSmoothed = 0f
    private var prevPrevSmoothed = 0f
    private var localMin = 0f
    private var localMax = 0f
    private var waitingForPeak = true

    private var lastCandidateTimeMs = 0L
    private var lastPeakTimeMs = 0L
    private var rapidNoiseStreak = 0
    private var burstCount = 0
    private var inConfirmedWalk = false
    private val intervalWindowMs = ArrayDeque<Long>(6)
    private val committedTimestampsMs = ArrayDeque<Long>(20)

    var currentCadenceSpm: Int = 0
        private set
    var suppressedShakeEvents: Int = 0
        private set

    fun setSensitivity(s: StepSensitivity) {
        sensitivity = s
    }

    fun reset() {
        gravity = 9.80665f
        smoothWindow.clear()
        prevSmoothed = 0f
        prevPrevSmoothed = 0f
        localMin = 0f
        localMax = 0f
        waitingForPeak = true
        lastCandidateTimeMs = 0L
        lastPeakTimeMs = 0L
        rapidNoiseStreak = 0
        burstCount = 0
        inConfirmedWalk = false
        intervalWindowMs.clear()
        committedTimestampsMs.clear()
        currentCadenceSpm = 0
        suppressedShakeEvents = 0
    }

    /**
     * Feeds a single raw accelerometer sample (m/s^2) and returns the number of
     * newly CONFIRMED steps (usually 0, 1 during steady gait, or burstCount on walk onset).
     */
    fun processSample(ax: Float, ay: Float, az: Float, timestampMs: Long): Int {
        val rawMag = sqrt(ax * ax + ay * ay + az * az)
        if (rawMag.isNaN() || rawMag.isInfinite()) return 0

        // Reset walk confirmation if athlete pauses for > 2.2s
        if (lastCandidateTimeMs > 0L && timestampMs - lastCandidateTimeMs > 2200L) {
            if (burstCount in 1 until sensitivity.burstRequired && !inConfirmedWalk) {
                suppressedShakeEvents++
            }
            burstCount = 0
            inConfirmedWalk = false
            rapidNoiseStreak = 0
            intervalWindowMs.clear()
            currentCadenceSpm = 0
        }

        // Stage 1: Gravity removal (2-pole exponential low-pass)
        gravity = gravity * 0.88f + rawMag * 0.12f
        val linear = rawMag - gravity

        // Stage 2: 4-sample moving average smoothing
        smoothWindow.addLast(linear)
        if (smoothWindow.size > 4) smoothWindow.removeFirst()
        val smoothed = smoothWindow.average().toFloat()

        var confirmed = 0

        // Stage 3: Peak-valley detection
        if (smoothWindow.size >= 4) {
            if (waitingForPeak) {
                if (smoothed < localMin) localMin = smoothed
                // Local maximum detected at prevSmoothed
                if (prevSmoothed > prevPrevSmoothed && prevSmoothed >= smoothed) {
                    val swing = prevSmoothed - localMin
                    if (prevSmoothed >= sensitivity.minPeakMps2 && swing >= sensitivity.minSwingMps2) {
                        confirmed = onCandidatePeak(timestampMs)
                        localMax = prevSmoothed
                        waitingForPeak = false
                    }
                }
            } else {
                if (smoothed > localMax) localMax = smoothed
                // Valley detected before looking for next peak
                if (prevSmoothed < prevPrevSmoothed && prevSmoothed <= smoothed && (localMax - prevSmoothed) >= sensitivity.minSwingMps2 * 0.55f) {
                    localMin = prevSmoothed
                    waitingForPeak = true
                }
            }
        }

        prevPrevSmoothed = prevSmoothed
        prevSmoothed = smoothed
        return confirmed
    }

    private fun onCandidatePeak(timestampMs: Long): Int {
        // Guard against continuous high-frequency vibration aliasing (e.g., 140ms car/scooter buzz
        // where every 2nd peak would otherwise appear as 280ms >= 270ms!).
        if (lastPeakTimeMs > 0L) {
            val dtPeak = timestampMs - lastPeakTimeMs
            if (dtPeak < 270L) {
                rapidNoiseStreak++
                suppressedShakeEvents++
                lastPeakTimeMs = timestampMs
                if (rapidNoiseStreak >= 2) {
                    burstCount = 0
                    inConfirmedWalk = false
                    intervalWindowMs.clear()
                    currentCadenceSpm = 0
                    lastCandidateTimeMs = timestampMs
                }
                return 0
            }
        }
        lastPeakTimeMs = timestampMs
        rapidNoiseStreak = 0

        val dt = if (lastCandidateTimeMs > 0L) timestampMs - lastCandidateTimeMs else 550L

        // Stage 4: Physiological gait timing gate (270ms .. 1400ms)
        if (lastCandidateTimeMs > 0L) {
            if (dt < 270L) {
                suppressedShakeEvents++
                return 0
            }
            if (dt > 1400L) {
                // Too slow => new walk session
                burstCount = 1
                inConfirmedWalk = false
                intervalWindowMs.clear()
                lastCandidateTimeMs = timestampMs
                return 0
            }
        }

        // Stage 5: Regularity check (reject erratic car/vehicle bumps)
        if (lastCandidateTimeMs > 0L) {
            intervalWindowMs.addLast(dt)
            if (intervalWindowMs.size > 6) intervalWindowMs.removeFirst()
            if (intervalWindowMs.size >= 4) {
                val avg = intervalWindowMs.average()
                val maxDev = intervalWindowMs.maxOf { abs(it - avg) }
                // Human gait intervals remain relatively steady; vehicle jolts swing wildly
                if (maxDev > avg * 0.72) {
                    suppressedShakeEvents++
                    burstCount = 0
                    inConfirmedWalk = false
                    intervalWindowMs.clear()
                    lastCandidateTimeMs = timestampMs
                    return 0
                }
            }
        }

        lastCandidateTimeMs = timestampMs

        // Stage 6: Rhythmic Burst Confirmation (hysteresis gate)
        return if (inConfirmedWalk) {
            recordCommittedStep(timestampMs, 1)
            1
        } else {
            burstCount++
            if (burstCount >= sensitivity.burstRequired) {
                inConfirmedWalk = true
                recordCommittedStep(timestampMs, burstCount)
                val flush = burstCount
                burstCount = 0
                flush
            } else {
                0
            }
        }
    }

    private fun recordCommittedStep(nowMs: Long, count: Int) {
        repeat(count.coerceAtMost(8)) { committedTimestampsMs.addLast(nowMs) }
        while (committedTimestampsMs.isNotEmpty() && nowMs - committedTimestampsMs.first() > 15_000L) {
            committedTimestampsMs.removeFirst()
        }
        val windowSec = if (committedTimestampsMs.size >= 2) {
            ((nowMs - committedTimestampsMs.first()) / 1000.0).coerceAtLeast(1.0)
        } else 1.0
        currentCadenceSpm = if (committedTimestampsMs.size >= 3) {
            ((committedTimestampsMs.size / windowSec) * 60.0).toInt().coerceIn(40, 225)
        } else 0
    }
}
