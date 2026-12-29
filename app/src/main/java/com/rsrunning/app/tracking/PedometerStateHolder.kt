package com.rsrunning.app.tracking

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DailyPedometerState(
    val dateKey: String = "",
    val steps: Int = 0,
    val distanceMeters: Double = 0.0,
    val caloriesKcal: Double = 0.0,
    val activeSeconds: Int = 0,
    val cadenceSpm: Int = 0,
    val goalSteps: Int = 8000,
    val sensorSource: String = "IMU", // HARDWARE or IMU
    val isPaused: Boolean = false,
    val isRunning: Boolean = false,
    val suppressedShakes: Int = 0
)

/**
 * Process-wide reactive holder for the always-on Daily Pedometer so the PedometerService,
 * Home Dashboard, PedometerScreen, and Home Screen Widgets stay instantly synchronized.
 */
object PedometerStateHolder {
    private val _state = MutableStateFlow(DailyPedometerState())
    val state: StateFlow<DailyPedometerState> = _state.asStateFlow()

    fun update(transform: (DailyPedometerState) -> DailyPedometerState) {
        _state.value = transform(_state.value)
    }
}
