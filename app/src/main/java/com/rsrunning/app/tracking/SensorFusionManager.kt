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
 * - Hardware TYPE_STEP_DETECTOR / TYPE_STEP_COUNTER (with accelerometer peak fallback)
 * - Barometric pressure altitude (when available)
 * - Real-time IMU motion variance stream powering Adaptive Kalman Q-scaling & ZUPT
 */
class SensorFusionManager(
    context: Context,
    private val onStepDelta: (steps: Int, cadenceSpm: Int) -> Unit,
    private val onBaroAltitude: (altitudeM: Double) -> Unit,
    private val onImuMotion: (motionScale: Float, isStationary: Boolean) -> Unit = { _, _ -> }
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepDetector: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val stepCounter: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val barometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    private var active = false
    private var initialCounterValue: Float? = null
    private var lastCounterSteps = 0
    private val stepTimestampsMs = ArrayDeque<Long>()

    // Accelerometer fallback + IMU energy variance state
    private var gravityFiltered = 9.81f
    private var lastAccelMag = 9.81f
    private var lastPeakTimeMs = 0L
    private val energyWindow = ArrayDeque<Float>()
    private var lastImuEmitMs = 0L
    private val hasHardwareSteps = stepDetector != null || stepCounter != null

    fun start() {
        if (active) return
        active = true
        initialCounterValue = null
        lastCounterSteps = 0
        stepTimestampsMs.clear()
        energyWindow.clear()

        when {
            stepDetector != null -> sensorManager.registerListener(this, stepDetector, SensorManager.SENSOR_DELAY_FASTEST)
            stepCounter != null -> sensorManager.registerListener(this, stepCounter, SensorManager.SENSOR_DELAY_NORMAL)
        }
        // Always observe accelerometer at low-overhead rate for IMU-assisted Kalman & ZUPT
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
            Sensor.TYPE_STEP_DETECTOR -> registerStep(now, 1)
            Sensor.TYPE_STEP_COUNTER -> {
                val total = event.values[0]
                if (initialCounterValue == null) initialCounterValue = total
                val deltaTotal = (total - (initialCounterValue ?: total)).toInt()
                val diff = (deltaTotal - lastCounterSteps).coerceAtLeast(0)
                if (diff > 0) {
                    lastCounterSteps = deltaTotal
                    registerStep(now, diff)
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
                    // Stationary < 0.28 m/s², walking ~0.9-2.2, running ~3.0-6.5+
                    val isStationary = avgEnergy < 0.30f
                    val scale = when {
                        isStationary -> 0.30f
                        avgEnergy < 1.8f -> 0.78f
                        avgEnergy < 4.0f -> 1.15f
                        else -> 1.55f
                    }
                    onImuMotion(scale, isStationary)
                }

                // Fallback peak step detection only when device lacks hardware step sensors
                if (!hasHardwareSteps) {
                    val delta = mag - lastAccelMag
                    lastAccelMag = lastAccelMag * 0.7f + mag * 0.3f
                    if (delta > 2.8f && now - lastPeakTimeMs > 280L) {
                        lastPeakTimeMs = now
                        registerStep(now, 1)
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

    private fun registerStep(nowMs: Long, count: Int) {
        repeat(count.coerceAtMost(5)) { stepTimestampsMs.addLast(nowMs) }
        while (stepTimestampsMs.isNotEmpty() && nowMs - stepTimestampsMs.first() > 15_000L) {
            stepTimestampsMs.removeFirst()
        }
        val windowSec = if (stepTimestampsMs.size >= 2) {
            ((nowMs - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(1.0)
        } else 1.0
        val cadence = if (stepTimestampsMs.size >= 3) {
            ((stepTimestampsMs.size / windowSec) * 60.0).toInt().coerceIn(40, 230)
        } else 0
        onStepDelta(count, cadence)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
