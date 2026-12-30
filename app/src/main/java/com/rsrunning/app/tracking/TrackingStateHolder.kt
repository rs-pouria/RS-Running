package com.rsrunning.app.tracking

import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.LiveTrackingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide reactive holder for the live workout UI state.
 *
 * Raw high-frequency track points are NO longer stored here in a shared mutable ArrayList;
 * they are owned exclusively by TrackingForegroundService under a Mutex and persisted
 * continuously into Room during the workout for crash/kill safety.
 */
object TrackingStateHolder {
    private val _state = MutableStateFlow(LiveTrackingState())
    val state: StateFlow<LiveTrackingState> = _state.asStateFlow()

    @Volatile
    var activeActivityId: Long = 0L

    fun update(transform: (LiveTrackingState) -> LiveTrackingState) {
        _state.value = transform(_state.value)
    }

    fun setActivityType(type: ActivityType) {
        _state.value = _state.value.copy(activityType = type)
    }

    fun reset(activityType: ActivityType = _state.value.activityType) {
        activeActivityId = 0L
        _state.value = LiveTrackingState(activityType = activityType)
    }
}
