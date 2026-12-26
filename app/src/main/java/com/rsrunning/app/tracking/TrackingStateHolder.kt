package com.rsrunning.app.tracking

import com.rsrunning.app.data.TrackPointEntity
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.LiveTrackingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide reactive holder for the live workout session so the Foreground Service,
 * Live Tracking HUD, and Home Widgets stay perfectly synchronized with zero IPC lag.
 */
object TrackingStateHolder {
    private val _state = MutableStateFlow(LiveTrackingState())
    val state: StateFlow<LiveTrackingState> = _state.asStateFlow()

    val rawPoints = ArrayList<TrackPointEntity>(512)

    fun update(transform: (LiveTrackingState) -> LiveTrackingState) {
        _state.value = transform(_state.value)
    }

    fun setActivityType(type: ActivityType) {
        _state.value = _state.value.copy(activityType = type)
    }

    fun reset(activityType: ActivityType = _state.value.activityType) {
        rawPoints.clear()
        _state.value = LiveTrackingState(activityType = activityType)
    }
}
