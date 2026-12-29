package com.rsrunning.app.tracking

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Hardware-adaptive Sensor Fusion Manager combining:
 * - Hardware TYPE_STEP_COUNTER (preferred: ultra-accurate dedicated low-power coprocessor)
 *   with TYPE_STEP_DETECTOR fallback ONLY when counter is absent
 * - Scientific multi-stage AccurateStepDetector (IMU fallback when no hardware step chip exists)
 * - Barometric pressure altitude (when available)
 * - Real-time IMU motion variance stream powering Adaptive Kalman Q-scaling & ZUPT
 */
class SensorFusionManager(
    context: Context,
    private val onStepDelta: (steps: Int, cadenceSpm: Int) -> Unit,
    private val onBaroAltitude: (altitudeM: Double) -> Unit,
    private val onImuMotion: (motionScale: Float, isStationary: Boolean) -> Unit = { _, _ -> },
    sensitivity: StepSensitivity = StepSensitivity.BALANCED
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepCounter: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val stepDetector: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val barometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    private val accurateDetector = AccurateStepDetector(sensitivity)
    private var active = false
    private var initialCounterValue: Float? = null
    private var lastCounterSteps = 0
    private val stepTimestampsMs = ArrayDeque<Long>(20)

    // IMU energy variance state for adaptive Kalman
    private var gravityFiltered = 9.81f
    private val energyWindow = ArrayDeque<Float>(24)
    private var lastImuEmitMs = 0L
    private val hasHardwareSteps = stepCounter != null || stepDetector != null

    fun setSensitivity(sensitivity: StepSensitivity) {
        accurateDetector.setSensitivity(sensitivity)
    }

    fun start() {
        if (active) return
        active = true
        initialCounterValue = null
        lastCounterSteps = 0
        stepTimestampsMs.clear()
        energyWindow.clear()
        accurateDetector.reset()

        when {
            stepCounter != null -> sensorManager.registerListener(this, stepCounter, SensorManager.SENSOR_DELAY_UI)
            stepDetector != null -> sensorManager.registerListener(this, stepDetector, SensorManager.SENSOR_DELAY_UI)
        }
        accelerometer?.let {
            val rate = if (hasHardwareSteps) SensorManager.SENSOR_DELAY_NORMAL else SensorManager.SENSOR_DELAY_GAME
            sensorManager.registerListener(this, it, rate)
        }
        barometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stop() {
        if (!active) return
        active = false
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val now = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val total = event.values[0]
                if (initialCounterValue == null) {
                    initialCounterValue = total
                    return
                }
                val deltaTotal = (total - (initialCounterValue ?: total)).toInt()
                val diff = deltaTotal - lastCounterSteps
                // Guard against unrealistic bursts (> 12 steps in one batch)
                if (diff in 1..20) {
                    lastCounterSteps = deltaTotal
                    registerHardwareStep(now, diff)
                } else if (diff < 0) {
                    // Hardware counter reset (rare reboot/flush)
                    initialCounterValue = total
                    lastCounterSteps = 0
                }
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                if (stepCounter == null) {
                    registerHardwareStep(now, 1)
                }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = sqrt(x * x + y * y + z * z)

                // Low-pass gravity filter -> linear dynamic acceleration energy
                gravityFiltered = gravityFiltered * 0.85f + mag * 0.15f
                val linearAccel = abs(mag - gravityFiltered)
                energyWindow.addLast(linearAccel)
                if (energyWindow.size > 24) energyWindow.removeFirst()

                if (now - lastImuEmitMs >= 350L && energyWindow.size >= 4) {
                    lastImuEmitMs = now
                    val avgEnergy = energyWindow.average().toFloat()
                    val isStationary = avgEnergy < 0.30f
                    val scale = when {
                        isStationary -> 0.30f
                        avgEnergy < 1.8f -> 0.78f
                        avgEnergy < 4.0f -> 1.15f
                        else -> 1.55f
                    }
                    onImuMotion(scale, isStationary)
                }

                // Multi-stage scientific fallback when phone lacks dedicated hardware step chip
                if (!hasHardwareSteps) {
                    val confirmed = accurateDetector.processSample(x, y, z, now)
                    if (confirmed > 0) {
                        onStepDelta(confirmed, accurateDetector.currentCadenceSpm)
                    }
                }
            }
            Sensor.TYPE_PRESSURE -> {
                val hPa = event.values[0]
                if (hPa in 300f..1100f) {
                    val altM = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, hPa).toDouble()
                    if (abs(altM) < 9000.0) onBaroAltitude(altM)
                }
            }
        }
    }

    private fun registerHardwareStep(nowMs: Long, count: Int) {
        repeat(count.coerceAtMost(8)) { stepTimestampsMs.addLast(nowMs) }
        while (stepTimestampsMs.isNotEmpty() && nowMs - stepTimestampsMs.first() > 15_000L) {
            stepTimestampsMs.removeFirst()
        }
        val windowSec = if (stepTimestampsMs.size >= 2) {
            ((nowMs - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(1.0)
        } else 1.0
        val cadence = if (stepTimestampsMs.size >= 3) {
            ((stepTimestampsMs.size / windowSec) * 60.0).toInt().coerceIn(40, 225)
        } else 0
        onStepDelta(count, cadence)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
