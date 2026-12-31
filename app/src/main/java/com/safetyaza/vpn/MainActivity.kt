package com.safetyaza.vpn

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safetyaza.vpn.model.VpnConnectionState
import com.safetyaza.vpn.ui.MainScreen
import com.safetyaza.vpn.ui.MainViewModel
import com.safetyaza.vpn.ui.theme.SafetyAzaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpnService(this)
        } else {
            viewModel.notifyMessage("Разрешение на VPN отклонено")
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Proceed with VPN permission check regardless of notification grant
        requestVpnPermissionAndConnect()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            SafetyAzaTheme {
                val profiles by viewModel.profiles.collectAsStateWithLifecycle()
                val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
                val subscriptionUrl by viewModel.subscriptionUrl.collectAsStateWithLifecycle()
                val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
                val sessionDurationText by viewModel.sessionDurationText.collectAsStateWithLifecycle()
                val isLoadingSubscription by viewModel.isLoadingSubscription.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    viewModel.snackbarMessage.collect { message ->
                        snackbarHostState.showSnackbar(message)
                    }
                }

                MainScreen(
                    profiles = profiles,
                    activeProfile = activeProfile,
                    subscriptionUrl = subscriptionUrl,
                    vpnState = vpnState,
                    sessionDurationText = sessionDurationText,
                    isLoadingSubscription = isLoadingSubscription,
                    snackbarHostState = snackbarHostState,
                    onToggleConnection = ::handleToggleConnection,
                    onPasteFromClipboard = ::handlePasteFromClipboard,
                    onManualImport = { raw -> viewModel.importFromText(raw) },
                    onRefreshSubscription = { viewModel.refreshSubscription() },
                    onSelectProfile = { id -> viewModel.selectProfile(id) },
                    onDeleteProfile = { id -> viewModel.deleteProfile(id) },
                    onMeasurePing = { viewModel.measurePing(this) },
                    onOpenTelegramBot = ::openTelegramBot
                )
            }
        }
    }

    private fun handleToggleConnection() {
        when (viewModel.vpnState.value.state) {
            VpnConnectionState.CONNECTED,
            VpnConnectionState.CONNECTING -> {
                viewModel.stopVpnService(this)
            }

            VpnConnectionState.DISCONNECTED -> {
                if (viewModel.activeProfile.value == null) {
                    viewModel.notifyMessage("Сначала вставьте ключ vless:// или ссылку подписки")
                    return
                }
                ensureNotificationPermissionThenConnect()
            }

            VpnConnectionState.DISCONNECTING -> Unit
        }
    }

    private fun ensureNotificationPermissionThenConnect() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        requestVpnPermissionAndConnect()
    }

    private fun requestVpnPermissionAndConnect() {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            viewModel.startVpnService(this)
        }
    }

    private fun handlePasteFromClipboard() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        } else {
            ""
        }
        viewModel.importFromText(text)
    }

    private fun openTelegramBot() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AppConfig.TELEGRAM_BOT_URL))
        runCatching {
            startActivity(intent)
        }.onFailure {
            viewModel.notifyMessage("Не удалось открыть ссылку Telegram: ${AppConfig.TELEGRAM_BOT_URL}")
        }
    }
}
