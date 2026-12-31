package com.safetyaza.vpn.vpn

import com.safetyaza.vpn.model.VpnConnectionState
import com.safetyaza.vpn.model.VpnRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object VpnStateHolder {

    private val _state = MutableStateFlow(VpnRuntimeState())
    val state: StateFlow<VpnRuntimeState> = _state.asStateFlow()

    fun setConnecting(profileName: String) {
        _state.update {
            it.copy(
                state = VpnConnectionState.CONNECTING,
                activeProfileName = profileName,
                connectedAtMillis = null,
                pingMs = null,
                isMeasuringPing = false,
                errorMessage = null
            )
        }
    }

    fun setConnected(profileName: String, connectedAtMillis: Long = System.currentTimeMillis()) {
        _state.update {
            it.copy(
                state = VpnConnectionState.CONNECTED,
                activeProfileName = profileName,
                connectedAtMillis = connectedAtMillis,
                errorMessage = null
            )
        }
    }

    fun setDisconnecting() {
        _state.update {
            it.copy(
                state = VpnConnectionState.DISCONNECTING,
                isMeasuringPing = false
            )
        }
    }

    fun setDisconnected(errorMessage: String? = null) {
        _state.update {
            VpnRuntimeState(
                state = VpnConnectionState.DISCONNECTED,
                connectedAtMillis = null,
                pingMs = null,
                isMeasuringPing = false,
                activeProfileName = null,
                errorMessage = errorMessage
            )
        }
    }

    fun setMeasuringPing(isMeasuring: Boolean) {
        _state.update { it.copy(isMeasuringPing = isMeasuring) }
    }

    fun setPingResult(pingMs: Long?) {
        _state.update {
            it.copy(
                pingMs = pingMs,
                isMeasuringPing = false
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }
}
