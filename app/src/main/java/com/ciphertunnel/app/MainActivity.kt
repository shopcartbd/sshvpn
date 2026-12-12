package com.ciphertunnel.app

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.ciphertunnel.app.data.ConnectionConfig
import com.ciphertunnel.app.service.CipherTunnelVpnService
import com.ciphertunnel.app.service.ConnectionLogLevel
import com.ciphertunnel.app.service.ConnectionLogStore
import com.ciphertunnel.app.service.TunnelPhase
import com.ciphertunnel.app.service.TunnelStatusStore
import com.ciphertunnel.app.service.TunnelUiState
import com.ciphertunnel.app.ui.CipherTunnelScreen
import com.ciphertunnel.app.ui.theme.CipherTunnelTheme

class MainActivity : ComponentActivity() {
    private var pendingConfig: ConnectionConfig? = null
    private lateinit var vpnPermissionLauncher: ActivityResultLauncher<Intent>
    private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(6, 10, 18)
        window.navigationBarColor = android.graphics.Color.rgb(6, 10, 18)

        vpnPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val config = pendingConfig
            pendingConfig = null
            if (result.resultCode == Activity.RESULT_OK && config != null) {
                ConnectionLogStore.record(ConnectionLogLevel.SUCCESS, "Android VPN permission granted.")
                startVpn(config)
            } else {
                ConnectionLogStore.record(ConnectionLogLevel.ERROR, "Android VPN permission was denied.")
                TunnelStatusStore.update(
                    TunnelUiState(TunnelPhase.ERROR, "VPN permission is needed before a tunnel can start.")
                )
            }
        }
        notificationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { /* A denied notification permission does not prevent the VPN foreground service. */ }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val tunnelState by TunnelStatusStore.state.collectAsState()
            CipherTunnelTheme {
                CipherTunnelScreen(
                    tunnelState = tunnelState,
                    onConnect = { config -> requestVpnPermission(config) },
                    onDisconnect = { stopVpn() }
                )
            }
        }
    }

    private fun requestVpnPermission(config: ConnectionConfig) {
        ConnectionLogStore.record(ConnectionLogLevel.INFO, "Connect tapped. Checking profile and Android VPN permission.")
        config.validationError()?.let { error ->
            ConnectionLogStore.record(ConnectionLogLevel.ERROR, "Profile validation failed: $error")
            TunnelStatusStore.update(TunnelUiState(TunnelPhase.ERROR, error))
            return
        }

        val consentIntent = VpnService.prepare(this)
        if (consentIntent == null) {
            startVpn(config)
        } else {
            pendingConfig = config
            vpnPermissionLauncher.launch(consentIntent)
        }
    }

    private fun startVpn(config: ConnectionConfig) {
        val serviceIntent = Intent(this, CipherTunnelVpnService::class.java).apply {
            action = CipherTunnelVpnService.ACTION_START
            config.writeTo(this)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
    }

    private fun stopVpn() {
        ConnectionLogStore.record(ConnectionLogLevel.WARNING, "Stop tapped from the app. Sending VPN stop request.")
        val serviceIntent = Intent(this, CipherTunnelVpnService::class.java).apply {
            action = CipherTunnelVpnService.ACTION_STOP
        }
        startService(serviceIntent)
    }
}
