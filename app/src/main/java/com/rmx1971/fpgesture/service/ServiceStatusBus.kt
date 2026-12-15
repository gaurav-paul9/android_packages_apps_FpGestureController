package com.rmx1971.fpgesture.service

import com.rmx1971.fpgesture.data.DeviceContext
import com.rmx1971.fpgesture.data.GestureType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ServiceRuntimeStatus(
    val accessibilityConnected: Boolean = false,
    val evdevActive: Boolean = false,
    val biometricUiPaused: Boolean = false,
    val currentContext: DeviceContext = DeviceContext.UNLOCKED,
    val foregroundPackage: String? = null,
    val lastGesture: GestureType? = null,
    val lastActionLabel: String? = null,
    val lastEventTimestampMs: Long = 0L,
    val lastRawKeyEventInfo: String? = null,
)

object ServiceStatusBus {
    private val _status = MutableStateFlow(ServiceRuntimeStatus())
    val status: StateFlow<ServiceRuntimeStatus> = _status.asStateFlow()

    fun update(transform: (ServiceRuntimeStatus) -> ServiceRuntimeStatus) {
        _status.value = transform(_status.value)
    }
}
