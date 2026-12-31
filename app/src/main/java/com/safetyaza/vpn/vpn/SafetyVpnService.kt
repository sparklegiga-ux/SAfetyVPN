package com.safetyaza.vpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.safetyaza.vpn.AppConfig
import com.safetyaza.vpn.MainActivity
import com.safetyaza.vpn.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray

class SafetyVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var vpnInterface: ParcelFileDescriptor? = null

    @Volatile
    private var coreController: CoreController? = null

    @Volatile
    private var currentProfileName: String = AppConfig.APP_NAME

    private var activeStartJob: Job? = null
    private var activePingJob: Job? = null

    private val coreCallback = object : CoreCallbackHandler {
        override fun startup(): Long {
            Log.i(TAG, "Xray core started")
            return 0L
        }

        override fun shutdown(): Long {
            Log.i(TAG, "Xray core stopped")
            return 0L
        }

        override fun onEmitStatus(p0: Long, p1: String?): Long {
            Log.d(TAG, "Xray status [$p0]: ${p1.orEmpty()}")
            return 0L
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                stopVpn(errorMessage = null)
                return START_NOT_STICKY
            }

            ACTION_MEASURE_PING -> {
                measureConnectedPing(delayBeforeMs = 0L)
                return START_STICKY
            }

            ACTION_CONNECT -> {
                val configJson = intent.getStringExtra(EXTRA_CONFIG_JSON)
                val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME).orEmpty()
                    .ifBlank { AppConfig.APP_NAME }

                if (configJson.isNullOrBlank()) {
                    startForegroundCompat("Ошибка конфигурации")
                    stopVpn(errorMessage = "Пустая конфигурация VPN")
                    return START_NOT_STICKY
                }

                startVpn(configJson, profileName)
                return START_STICKY
            }

            else -> {
                return START_NOT_STICKY
            }
        }
    }

    private fun startVpn(configJson: String, profileName: String) {
        currentProfileName = profileName

        // Must enter foreground immediately after startForegroundService()
        startForegroundCompat(
            statusText = "${getString(R.string.vpn_notification_connecting)} • $profileName"
        )
        VpnStateHolder.setConnecting(profileName)

        activeStartJob?.cancel()
        activeStartJob = serviceScope.launch {
            try {
                tearDownCoreAndTunnel()

                val tunPfd = establishTunInterface()
                vpnInterface = tunPfd

                Libv2ray.initCoreEnv(filesDir.absolutePath, "")
                val controller = Libv2ray.newCoreController(coreCallback)
                controller.startLoop(configJson, tunPfd.fd)
                coreController = controller

                VpnStateHolder.setConnected(profileName)
                updateNotification(
                    statusText = "${getString(R.string.vpn_notification_connected)} • $profileName"
                )

                measureConnectedPing(delayBeforeMs = 800L)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start VPN", e)
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: "Не удалось запустить VPN-соединение"
                stopVpn(errorMessage = message)
            }
        }
    }

    private fun establishTunInterface(): ParcelFileDescriptor {
        val builder = Builder()
            .setSession(AppConfig.APP_NAME)
            .setMtu(AppConfig.VPN_MTU)
            .addAddress(AppConfig.TUN_ADDRESS, AppConfig.TUN_PREFIX)
            .addRoute("0.0.0.0", 0)
            .addDnsServer(AppConfig.DNS_PRIMARY)
            .addDnsServer(AppConfig.DNS_SECONDARY)

        // Exclude this app from the VPN tunnel to prevent routing loops
        runCatching {
            builder.addDisallowedApplication(packageName)
        }.onFailure { error ->
            Log.w(TAG, "Failed to exclude self package from VPN", error)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        return builder.establish()
            ?: throw IllegalStateException("Android не выдал разрешение на создание VPN-интерфейса")
    }

    private fun measureConnectedPing(delayBeforeMs: Long) {
        val controller = coreController ?: return
        activePingJob?.cancel()
        activePingJob = serviceScope.launch {
            if (delayBeforeMs > 0L) {
                delay(delayBeforeMs)
            }
            if (coreController !== controller) return@launch

            VpnStateHolder.setMeasuringPing(true)
            val delayMs = runCatching {
                controller.measureDelay(AppConfig.PING_TEST_URL, AppConfig.PING_TIMEOUT_SEC)
            }.onFailure { error ->
                Log.w(TAG, "Connected ping measurement failed", error)
            }.getOrNull()

            if (coreController === controller) {
                VpnStateHolder.setPingResult(delayMs?.takeIf { it > 0L })
            }
        }
    }

    private fun tearDownCoreAndTunnel() {
        val controller = coreController
        coreController = null
        if (controller != null) {
            runCatching { controller.stopLoop() }
                .onFailure { Log.w(TAG, "Error stopping Xray core", it) }
        }

        val pfd = vpnInterface
        vpnInterface = null
        if (pfd != null) {
            runCatching { pfd.close() }
                .onFailure { Log.w(TAG, "Error closing TUN interface", it) }
        }
    }

    private fun stopVpn(errorMessage: String?) {
        activePingJob?.cancel()
        activePingJob = null

        val startJob = activeStartJob
        activeStartJob = null
        if (startJob != null && startJob.isActive) {
            startJob.cancel()
        }

        VpnStateHolder.setDisconnecting()
        tearDownCoreAndTunnel()
        VpnStateHolder.setDisconnected(errorMessage = errorMessage)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onRevoke() {
        Log.i(TAG, "VPN permission revoked by system")
        stopVpn(errorMessage = "VPN-доступ отозван системой")
        super.onRevoke()
    }

    override fun onDestroy() {
        activePingJob?.cancel()
        activeStartJob?.cancel()
        tearDownCoreAndTunnel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.vpn_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.vpn_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(statusText: String): Notification {
        ensureNotificationChannel()

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, SafetyVpnService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPendingIntent = PendingIntent.getService(
            this,
            1,
            disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle(AppConfig.APP_NAME)
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_vpn_notification,
                getString(R.string.vpn_action_disconnect),
                disconnectPendingIntent
            )
            .build()
    }

    private fun startForegroundCompat(statusText: String) {
        val notification = buildNotification(statusText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(statusText: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    companion object {
        private const val TAG = "SafetyVpnService"
        private const val NOTIFICATION_CHANNEL_ID = "safetyaza_vpn_status"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_CONNECT = "com.safetyaza.vpn.action.CONNECT"
        const val ACTION_DISCONNECT = "com.safetyaza.vpn.action.DISCONNECT"
        const val ACTION_MEASURE_PING = "com.safetyaza.vpn.action.MEASURE_PING"

        const val EXTRA_CONFIG_JSON = "extra_config_json"
        const val EXTRA_PROFILE_NAME = "extra_profile_name"
    }
}
