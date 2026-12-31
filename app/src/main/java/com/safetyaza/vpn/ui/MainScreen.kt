package com.safetyaza.vpn.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safetyaza.vpn.AppConfig
import com.safetyaza.vpn.model.VlessConfig
import com.safetyaza.vpn.model.VpnConnectionState
import com.safetyaza.vpn.model.VpnRuntimeState
import com.safetyaza.vpn.ui.theme.SafetyColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    profiles: List<VlessConfig>,
    activeProfile: VlessConfig?,
    subscriptionUrl: String?,
    vpnState: VpnRuntimeState,
    sessionDurationText: String,
    isLoadingSubscription: Boolean,
    snackbarHostState: SnackbarHostState,
    onToggleConnection: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onManualImport: (String) -> Unit,
    onRefreshSubscription: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onMeasurePing: () -> Unit,
    onOpenTelegramBot: () -> Unit
) {
    var showManualDialog by remember { mutableStateOf(false) }
    var showProfilesSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = SafetyColors.BgPrimary,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SafetyColors.BgCardElevated,
                    contentColor = SafetyColors.TextPrimary,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HeaderBar(state = vpnState.state)

            Spacer(modifier = Modifier.height(28.dp))

            PowerButtonSection(
                state = vpnState.state,
                activeProfileName = activeProfile?.remark,
                onClick = onToggleConnection
            )

            Spacer(modifier = Modifier.height(28.dp))

            MetricsRow(
                pingMs = vpnState.pingMs,
                isMeasuringPing = vpnState.isMeasuringPing,
                sessionDurationText = sessionDurationText,
                isConnected = vpnState.state == VpnConnectionState.CONNECTED,
                onMeasurePing = onMeasurePing
            )

            Spacer(modifier = Modifier.height(16.dp))

            ActiveConfigCard(
                activeProfile = activeProfile,
                profileCount = profiles.size,
                hasSubscription = !subscriptionUrl.isNullOrBlank(),
                isLoadingSubscription = isLoadingSubscription,
                onOpenProfiles = { showProfilesSheet = true },
                onRefreshSubscription = onRefreshSubscription
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onPasteFromClipboard,
                enabled = !isLoadingSubscription,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SafetyColors.AccentBlue,
                    contentColor = Color.White,
                    disabledContainerColor = SafetyColors.AccentBlue.copy(alpha = 0.45f)
                )
            ) {
                if (isLoadingSubscription) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Загрузка подписки…",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Вставить ключ из буфера обмена",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            TextButton(onClick = { showManualImport = true }) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = SafetyColors.TextSecondary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Ввести ключ или URL вручную",
                    color = SafetyColors.TextSecondary,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenTelegramBot,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SafetyColors.BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SafetyColors.BgCard,
                    contentColor = SafetyColors.TextPrimary
                )
            ) {
                Text(
                    text = "Получить ключ / Продлить",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = SafetyColors.AccentBlue
                )
            }
        }
    }

    if (showManualDialog) {
        ManualImportDialog(
            onDismiss = { showManualDialog = false },
            onConfirm = { input ->
                showManualDialog = false
                onManualImport(input)
            }
        )
    }

    if (showProfilesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProfilesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SafetyColors.BgCard,
            contentColor = SafetyColors.TextPrimary
        ) {
            ProfilesSheetContent(
                profiles = profiles,
                activeProfileId = activeProfile?.id,
                onSelect = { id ->
                    onSelectProfile(id)
                    showProfilesSheet = false
                },
                onDelete = onDeleteProfile
            )
        }
    }
}

@Composable
private fun HeaderBar(state: VpnConnectionState) {
    val dotColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> SafetyColors.AccentGreen
            VpnConnectionState.CONNECTING, VpnConnectionState.DISCONNECTING -> SafetyColors.AccentAmber
            VpnConnectionState.DISCONNECTED -> SafetyColors.TextSecondary
        },
        label = "statusDotColor"
    )

    val badgeText = when (state) {
        VpnConnectionState.CONNECTED -> "Защищено"
        VpnConnectionState.CONNECTING -> "Соединение"
        VpnConnectionState.DISCONNECTING -> "Отключение"
        VpnConnectionState.DISCONNECTED -> "Ожидание"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(SafetyColors.BgCard)
                    .padding(1.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = SafetyColors.AccentBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = AppConfig.APP_NAME,
                color = SafetyColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
        }

        Surface(
            color = SafetyColors.BgCard,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, SafetyColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = badgeText,
                    color = SafetyColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun PowerButtonSection(
    state: VpnConnectionState,
    activeProfileName: String?,
    onClick: () -> Unit
) {
    val accentColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> SafetyColors.AccentGreen
            VpnConnectionState.CONNECTING, VpnConnectionState.DISCONNECTING -> SafetyColors.AccentAmber
            VpnConnectionState.DISCONNECTED -> SafetyColors.AccentBlue
        },
        animationSpec = tween(320),
        label = "accentColor"
    )

    val statusLabel = when (state) {
        VpnConnectionState.CONNECTED -> "Подключён"
        VpnConnectionState.CONNECTING -> "Подключение…"
        VpnConnectionState.DISCONNECTING -> "Отключение…"
        VpnConnectionState.DISCONNECTED -> "Отключён"
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (state == VpnConnectionState.CONNECTING) 1.07f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .scale(pulseScale),
            contentAlignment = Alignment.Center
        ) {
            // Soft outer radial glow
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (state == VpnConnectionState.CONNECTED) 0.28f else 0.16f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            Surface(
                modifier = Modifier
                    .size(168.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClick),
                shape = CircleShape,
                color = SafetyColors.BgCard,
                border = BorderStroke(
                    width = 2.dp,
                    color = accentColor.copy(alpha = if (state == VpnConnectionState.CONNECTED) 0.9f else 0.55f)
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    SafetyColors.BgCardElevated,
                                    SafetyColors.BgCard
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (state == VpnConnectionState.CONNECTING || state == VpnConnectionState.DISCONNECTING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(64.dp),
                            color = accentColor,
                            strokeWidth = 3.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = statusLabel,
                            tint = accentColor,
                            modifier = Modifier.size(62.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = statusLabel,
            color = SafetyColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = when {
                activeProfileName.isNullOrBlank() -> "Ключ не добавлен"
                state == VpnConnectionState.CONNECTED -> activeProfileName
                else -> "Готов: $activeProfileName"
            },
            color = SafetyColors.TextSecondary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun MetricsRow(
    pingMs: Long?,
    isMeasuringPing: Boolean,
    sessionDurationText: String,
    isConnected: Boolean,
    onMeasurePing: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricCard(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onMeasurePing),
            icon = Icons.Rounded.Speed,
            label = "Пинг (нажмите)",
            value = when {
                isMeasuringPing -> "…"
                pingMs != null -> "$pingMs мс"
                else -> "—"
            },
            valueColor = when {
                pingMs == null -> SafetyColors.TextPrimary
                pingMs < 150 -> SafetyColors.AccentGreen
                pingMs < 350 -> SafetyColors.AccentAmber
                else -> SafetyColors.AccentRed
            },
            isLoading = isMeasuringPing
        )

        MetricCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Schedule,
            label = "Сессия",
            value = sessionDurationText,
            valueColor = if (isConnected) SafetyColors.TextPrimary else SafetyColors.TextSecondary,
            isLoading = false
        )
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    isLoading: Boolean
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SafetyColors.BgCard,
        border = BorderStroke(1.dp, SafetyColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SafetyColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    color = SafetyColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = SafetyColors.AccentBlue
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = value,
                    color = valueColor,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ActiveConfigCard(
    activeProfile: VlessConfig?,
    profileCount: Int,
    hasSubscription: Boolean,
    isLoadingSubscription: Boolean,
    onOpenProfiles: () -> Unit,
    onRefreshSubscription: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SafetyColors.BgCard,
        border = BorderStroke(1.dp, SafetyColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = SafetyColors.AccentBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeProfile?.remark ?: "Нет активного конфига",
                        color = SafetyColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (activeProfile != null) {
                            "${activeProfile.protocolBadge} · ${activeProfile.address}:${activeProfile.port}"
                        } else {
                            "Вставьте ключ vless:// или ссылку подписки 3X-UI"
                        },
                        color = SafetyColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (profileCount > 0 || hasSubscription) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (profileCount > 0) {
                        OutlinedButton(
                            onClick = onOpenProfiles,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SafetyColors.BorderSubtle),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp)
                        ) {
                            Text(
                                text = "Серверы ($profileCount)",
                                color = SafetyColors.TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    if (hasSubscription) {
                        OutlinedButton(
                            onClick = onRefreshSubscription,
                            enabled = !isLoadingSubscription,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SafetyColors.BorderSubtle),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = SafetyColors.AccentBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Обновить",
                                color = SafetyColors.TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualImportDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SafetyColors.BgCard,
        title = {
            Text(
                text = "Импорт ключа или подписки",
                color = SafetyColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "vless://... или https://... (подписка 3X-UI)",
                        color = SafetyColors.TextSecondary,
                        fontSize = 13.sp
                    )
                },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SafetyColors.TextPrimary,
                    unfocusedTextColor = SafetyColors.TextPrimary,
                    focusedBorderColor = SafetyColors.AccentBlue,
                    unfocusedBorderColor = SafetyColors.BorderSubtle,
                    cursorColor = SafetyColors.AccentBlue
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(inputText) }) {
                Text("Импортировать", color = SafetyColors.AccentBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = SafetyColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun ProfilesSheetContent(
    profiles: List<VlessConfig>,
    activeProfileId: String?,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = "Сохранённые серверы",
            color = SafetyColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (profiles.isEmpty()) {
            Text(
                text = "Список пуст",
                color = SafetyColors.TextSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(profiles, key = { it.id }) { profile ->
                    val isActive = profile.id == activeProfileId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(profile.id) },
                        color = if (isActive) SafetyColors.BgCardElevated else SafetyColors.BgPrimary,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isActive) SafetyColors.AccentBlue else SafetyColors.BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = if (isActive) SafetyColors.AccentGreen else SafetyColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.remark,
                                    color = SafetyColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${profile.protocolBadge} · ${profile.address}:${profile.port}",
                                    color = SafetyColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDelete(profile.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить",
                                    tint = SafetyColors.TextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
