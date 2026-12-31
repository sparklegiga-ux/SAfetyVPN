package com.safetyaza.vpn.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.safetyaza.vpn.AppConfig
import com.safetyaza.vpn.data.ConfigStorage
import com.safetyaza.vpn.data.SubscriptionFetcher
import com.safetyaza.vpn.model.VlessConfig
import com.safetyaza.vpn.model.VpnConnectionState
import com.safetyaza.vpn.model.VpnRuntimeState
import com.safetyaza.vpn.parser.VlessParser
import com.safetyaza.vpn.parser.XrayConfigBuilder
import com.safetyaza.vpn.vpn.SafetyVpnService
import com.safetyaza.vpn.vpn.VpnStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import libv2ray.Libv2ray

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = ConfigStorage(application)

    private val _profiles = MutableStateFlow<List<VlessConfig>>(emptyList())
    val profiles: StateFlow<List<VlessConfig>> = _profiles.asStateFlow()

    private val _activeProfile = MutableStateFlow<VlessConfig?>(null)
    val activeProfile: StateFlow<VlessConfig?> = _activeProfile.asStateFlow()

    private val _subscriptionUrl = MutableStateFlow<String?>(null)
    val subscriptionUrl: StateFlow<String?> = _subscriptionUrl.asStateFlow()

    val vpnState: StateFlow<VpnRuntimeState> = VpnStateHolder.state

    private val _sessionDurationText = MutableStateFlow("00:00:00")
    val sessionDurationText: StateFlow<String> = _sessionDurationText.asStateFlow()

    private val _isLoadingSubscription = MutableStateFlow(false)
    val isLoadingSubscription: StateFlow<Boolean> = _isLoadingSubscription.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    init {
        loadSavedState()
        observeVpnErrors()
        startSessionTimerLoop()
    }

    private fun loadSavedState() {
        val savedProfiles = storage.loadProfiles()
        val savedActiveId = storage.getActiveProfileId()
        _profiles.value = savedProfiles
        _activeProfile.value = savedProfiles.firstOrNull { it.id == savedActiveId }
            ?: savedProfiles.firstOrNull()
        _subscriptionUrl.value = storage.getSubscriptionUrl()
    }

    private fun observeVpnErrors() {
        viewModelScope.launch {
            VpnStateHolder.state.collect { runtime ->
                val error = runtime.errorMessage
                if (!error.isNullOrBlank()) {
                    _snackbarMessage.tryEmit(error)
                    VpnStateHolder.clearError()
                }
            }
        }
    }

    private fun startSessionTimerLoop() {
        viewModelScope.launch {
            while (true) {
                val runtime = VpnStateHolder.state.value
                val startedAt = runtime.connectedAtMillis
                if (runtime.state == VpnConnectionState.CONNECTED && startedAt != null) {
                    val elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
                    _sessionDurationText.value = formatDuration(elapsedSec)
                } else {
                    _sessionDurationText.value = "00:00:00"
                }
                delay(1000L)
            }
        }
    }

    fun importFromText(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            _snackbarMessage.tryEmit("Буфер обмена пуст")
            return
        }

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            fetchSubscription(trimmed)
            return
        }

        val parsedList = if (trimmed.contains("vless://", ignoreCase = true)) {
            runCatching { VlessParser.parseSubscriptionPayload(trimmed) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        if (parsedList.isEmpty()) {
            val errorMsg = if (trimmed.startsWith("vless://", ignoreCase = true)) {
                runCatching { VlessParser.parseVlessUri(trimmed) }
                    .exceptionOrNull()?.message
                    ?: "Некорректный формат ключа vless://"
            } else {
                "Вставьте ключ vless:// или ссылку подписки 3X-UI"
            }
            _snackbarMessage.tryEmit(errorMsg)
            return
        }

        val current = _profiles.value.toMutableList()
        var lastAdded: VlessConfig? = null
        for (item in parsedList) {
            val existingIndex = current.indexOfFirst { it.id == item.id }
            if (existingIndex >= 0) {
                current[existingIndex] = item
            } else {
                current.add(0, item)
            }
            lastAdded = item
        }

        _profiles.value = current
        _activeProfile.value = lastAdded
        storage.saveProfiles(current)
        storage.setActiveProfileId(lastAdded?.id)

        val message = if (parsedList.size == 1) {
            "Ключ добавлен: ${lastAdded?.remark.orEmpty()}"
        } else {
            "Добавлено ключей: ${parsedList.size}"
        }
        _snackbarMessage.tryEmit(message)
    }

    fun refreshSubscription() {
        val url = _subscriptionUrl.value
        if (url.isNullOrBlank()) {
            _snackbarMessage.tryEmit("Ссылка подписки ещё не добавлена")
            return
        }
        fetchSubscription(url)
    }

    private fun fetchSubscription(url: String) {
        if (_isLoadingSubscription.value) return
        _isLoadingSubscription.value = true

        viewModelScope.launch {
            val result = SubscriptionFetcher.fetch(url)
            _isLoadingSubscription.value = false

            result.onSuccess { fetchedProfiles ->
                val previousActiveId = _activeProfile.value?.id
                val newActive = fetchedProfiles.firstOrNull { it.id == previousActiveId }
                    ?: fetchedProfiles.first()

                _profiles.value = fetchedProfiles
                _activeProfile.value = newActive
                _subscriptionUrl.value = url

                storage.saveProfiles(fetchedProfiles)
                storage.setActiveProfileId(newActive.id)
                storage.saveSubscriptionUrl(url)

                _snackbarMessage.tryEmit("Подписка обновлена: серверов — ${fetchedProfiles.size}")
            }.onFailure { error ->
                _snackbarMessage.tryEmit(
                    error.message ?: "Не удалось загрузить подписку"
                )
            }
        }
    }

    fun selectProfile(profileId: String) {
        val selected = _profiles.value.firstOrNull { it.id == profileId } ?: return
        _activeProfile.value = selected
        storage.setActiveProfileId(selected.id)

        if (vpnState.value.state == VpnConnectionState.CONNECTED) {
            _snackbarMessage.tryEmit("Выбран «${selected.remark}». Переподключите VPN для применения.")
        } else {
            _snackbarMessage.tryEmit("Активный сервер: ${selected.remark}")
        }
    }

    fun deleteProfile(profileId: String) {
        val updated = _profiles.value.filterNot { it.id == profileId }
        _profiles.value = updated
        storage.saveProfiles(updated)

        if (_activeProfile.value?.id == profileId) {
            val next = updated.firstOrNull()
            _activeProfile.value = next
            storage.setActiveProfileId(next?.id)
        }
    }

    fun measurePing(context: Context) {
        val runtime = vpnState.value
        if (runtime.isMeasuringPing) return

        if (runtime.state == VpnConnectionState.CONNECTED) {
            val intent = Intent(context, SafetyVpnService::class.java).apply {
                action = SafetyVpnService.ACTION_MEASURE_PING
            }
            context.startService(intent)
            return
        }

        val profile = _activeProfile.value
        if (profile == null) {
            _snackbarMessage.tryEmit("Сначала добавьте ключ vless:// или подписку")
            return
        }

        VpnStateHolder.setMeasuringPing(true)
        viewModelScope.launch(Dispatchers.IO) {
            val pingResult = runCatching {
                val configJson = XrayConfigBuilder.buildXrayConfig(
                    profile = profile,
                    includeTunInbound = false
                )
                Libv2ray.initCoreEnv(context.filesDir.absolutePath, "")
                Libv2ray.measureOutboundDelay(
                    configJson,
                    AppConfig.PING_TEST_URL,
                    AppConfig.PING_TIMEOUT_SEC
                )
            }.onFailure { error ->
                _snackbarMessage.tryEmit(
                    error.message ?: "Не удалось измерить пинг"
                )
            }.getOrNull()

            val validPing = pingResult?.takeIf { it > 0L }
            VpnStateHolder.setPingResult(validPing)
            if (validPing == null && pingResult != null) {
                _snackbarMessage.tryEmit("Сервер не ответил на проверку задержки")
            }
        }
    }

    fun startVpnService(context: Context) {
        val profile = _activeProfile.value
        if (profile == null) {
            _snackbarMessage.tryEmit("Сначала добавьте ключ vless:// или подписку")
            return
        }

        val configJson = runCatching {
            XrayConfigBuilder.buildXrayConfig(profile = profile, includeTunInbound = true)
        }.getOrElse { error ->
            _snackbarMessage.tryEmit("Ошибка сборки конфига: ${error.message}")
            return
        }

        val intent = Intent(context, SafetyVpnService::class.java).apply {
            action = SafetyVpnService.ACTION_CONNECT
            putExtra(SafetyVpnService.EXTRA_CONFIG_JSON, configJson)
            putExtra(SafetyVpnService.EXTRA_PROFILE_NAME, profile.remark)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopVpnService(context: Context) {
        val intent = Intent(context, SafetyVpnService::class.java).apply {
            action = SafetyVpnService.ACTION_DISCONNECT
        }
        context.startService(intent)
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    private fun formatDuration(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d:%02d".format(hours, minutes, seconds)
    }
}
