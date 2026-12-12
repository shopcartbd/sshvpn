package com.ciphertunnel.app.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TunnelPhase {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class TunnelUiState(
    val phase: TunnelPhase = TunnelPhase.DISCONNECTED,
    val message: String = "Ready to configure a SlowDNS tunnel.",
    val txBytes: Long = 0,
    val rxBytes: Long = 0,
    val elapsedSeconds: Long = 0,
    val txBytesPerSecond: Long = 0,
    val rxBytesPerSecond: Long = 0
)

/** Process-local status shared by the Activity and the VPN service. */
object TunnelStatusStore {
    private val mutableState = MutableStateFlow(TunnelUiState())
    val state: StateFlow<TunnelUiState> = mutableState.asStateFlow()

    fun update(value: TunnelUiState) {
        mutableState.value = value
    }
}
