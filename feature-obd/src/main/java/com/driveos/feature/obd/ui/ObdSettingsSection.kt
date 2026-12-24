package com.driveos.feature.obd.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.core.ui.components.OemCard
import com.driveos.core.ui.components.OemSectionTitle
import com.driveos.core.ui.components.OemSegmentedControl
import com.driveos.core.ui.components.OemSettingRow
import com.driveos.core.ui.components.OemStatusBadge
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.obd.model.SimulatorScenario
import kotlinx.coroutines.delay

/**
 * Embedded non-scrolling OBD-II settings section rendered inside `:app`'s scrollable Settings
 * `OBD-II` tab. Vehicle mechanical profile and theme controls live in their dedicated `:app` tabs.
 */
@Composable
fun ObdSettingsSection(
    onRequestBluetoothPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onFeedback: ((String) -> Unit)? = null
) {
    val viewModel: ObdViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val settings = uiState.settings
    val lifecycleOwner = LocalLifecycleOwner.current
    var inlineFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshEnvironment()
    }

    LaunchedEffect(uiState.feedbackMessage, onFeedback) {
        val msg = uiState.feedbackMessage ?: return@LaunchedEffect
        if (onFeedback != null) {
            onFeedback(msg)
        } else {
            inlineFeedback = msg
        }
        viewModel.consumeFeedback()
    }

    LaunchedEffect(inlineFeedback) {
        if (inlineFeedback != null) {
            delay(3_000L)
            inlineFeedback = null
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEnvironment()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AnimatedVisibility(visible = inlineFeedback != null) {
            val feedbackText = inlineFeedback.orEmpty()
            OemCard(
                elevated = true,
                borderColor = theme.accent,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                onClick = { inlineFeedback = null }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = feedbackText,
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 0. Exibição na Tela Inicial
        OemCard(contentPadding = PaddingValues(16.dp)) {
            OemSectionTitle(
                title = "OBD-II na Tela Inicial",
                subtitle = "Controla se a página dedicada do OBD-II aparece ao deslizar para a esquerda na Home."
            )
            Spacer(modifier = Modifier.height(6.dp))
            OemSettingRow(
                title = "Mostrar OBD-II na Tela Inicial",
                subtitle = if (settings.showObdOnHome) {
                    "Ativo — 3 telas na Home (OBD-II, Painel e Favoritos)."
                } else {
                    "Oculto — 2 telas na Home (Painel e Favoritos)."
                },
                showDivider = false,
                trailing = {
                    ObdSwitch(
                        checked = settings.showObdOnHome,
                        onCheckedChange = viewModel::setShowObdOnHome
                    )
                }
            )
        }

        // 1. Velocidade na Home (Speed Source selector)
        OemCard(contentPadding = PaddingValues(16.dp)) {
            OemSectionTitle(
                title = "Fonte de Velocidade na Home",
                subtitle = "Define se o velocímetro da tela inicial prioriza a ECU (OBD-II) com fallback automático para GPS."
            )
            Spacer(modifier = Modifier.height(12.dp))
            OemSegmentedControl(
                options = SpeedSourcePreference.entries,
                selected = settings.speedSourcePreference,
                labelProvider = { it.label },
                onSelect = viewModel::setSpeedSourcePreference,
                fillWidth = true
            )
        }

        // 2. Adaptador ELM327 & Bluetooth Classic (SPP)
        OemCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OemSectionTitle(
                    title = "Adaptador OBD-II (Bluetooth SPP)",
                    subtitle = "Lista dispositivos já pareados sem exigir permissão de GPS.",
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = viewModel::refreshEnvironment,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Atualizar",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::openBluetoothSettings,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SettingsBluetooth,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Parear", color = palette.textPrimary, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!uiState.permissions.hasBluetoothConnect) {
                PermissionPromptRow(
                    title = "Permissão Bluetooth necessária",
                    description = "Conceda BLUETOOTH_CONNECT para listar e conectar ao seu adaptador ELM327.",
                    buttonLabel = "Permitir Bluetooth",
                    onClick = onRequestBluetoothPermission
                )
            } else if (uiState.pairedDevices.isEmpty()) {
                Text(
                    text = "Nenhum dispositivo Bluetooth pareado encontrado. Toque em 'Parear' para parear seu adaptador ELM327 nas configurações do Android (PIN geralmente 1234 ou 0000).",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 12.5.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.pairedDevices.forEach { device ->
                        val isSaved = device.address == settings.lastDeviceAddress
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(if (isSaved) theme.accentSoft else palette.surfaceElevated)
                                .border(1.dp, if (isSaved) theme.accent else palette.border, shape)
                                .clickable { viewModel.connectBluetooth(device) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    tint = if (device.isLikelyObd || isSaved) theme.accent else palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = device.name,
                                            color = palette.textPrimary,
                                            fontFamily = theme.uiFont,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (device.isLikelyObd) {
                                            Text(
                                                text = "OBD",
                                                color = theme.onAccent,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(theme.accent)
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = device.address,
                                        color = palette.textTertiary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Text(
                                text = if (isSaved) "Conectar" else "Selecionar",
                                color = theme.accent,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.border)

            OemSettingRow(
                title = "Reconexão automática ao abrir",
                subtitle = "Conecta automaticamente ao último adaptador salvo quando o DriveOS abrir ou acordar.",
                trailing = {
                    ObdSwitch(
                        checked = settings.autoReconnectOnStart,
                        onCheckedChange = viewModel::setAutoReconnect
                    )
                }
            )

            OemSettingRow(
                title = "Modo Compatibilidade Clones (v2.1)",
                subtitle = "Desativa modo rápido CAN (+1) e ATAT1 para adaptadores baratos instáveis.",
                showDivider = false,
                trailing = {
                    ObdSwitch(
                        checked = settings.cloneCompatMode,
                        onCheckedChange = viewModel::setCloneCompatMode
                    )
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Diagnóstico ELM327 • ${uiState.deviceInfo.elmVersion}",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp
                    )
                    val infoLine = buildString {
                        append(uiState.deviceInfo.protocolName)
                        if (uiState.deviceInfo.fastCanSuffixEnabled) append(" • Rápido +1")
                        if (uiState.deviceInfo.usesAtrvFallback) append(" • Bateria via ATRV")
                        append(" • ${uiState.elmLogs.size} eventos")
                    }
                    Text(
                        text = infoLine,
                        color = palette.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
                OutlinedButton(
                    onClick = viewModel::copyElmLogToClipboard,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Copiar Log ELM", color = palette.textPrimary, fontSize = 12.sp)
                }
            }
        }

        // 3. Modo Simulador (Sem Carro)
        OemCard(contentPadding = PaddingValues(16.dp)) {
            OemSectionTitle(
                title = "Modo Simulador (Sem Carro)",
                subtitle = "Roda direto no app sem exigir permissão Bluetooth para testar painel, consumo, alertas e DTCs."
            )
            Spacer(modifier = Modifier.height(6.dp))

            OemSettingRow(
                title = "Ativar Simulador OBD-II",
                subtitle = "Substitui o adaptador físico por uma ECU virtual realista.",
                showDivider = false,
                trailing = {
                    ObdSwitch(
                        checked = settings.simulatorEnabled,
                        onCheckedChange = viewModel::setSimulatorEnabled
                    )
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            SimulatorScenario.entries.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { scenario ->
                        val selected = settings.simulatorScenario == scenario
                        val shape = RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .background(if (selected) theme.accentSoft else palette.surfaceElevated)
                                .border(1.dp, if (selected) theme.accent else palette.border, shape)
                                .clickable { viewModel.setSimulatorScenario(scenario) }
                                .padding(10.dp)
                        ) {
                            Text(
                                text = scenario.label,
                                color = if (selected) theme.accent else palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = scenario.description,
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = viewModel::testFloatingBanner,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = theme.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Testar Banner Flutuante", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 4. Alertas & Segundo Plano
        OemCard(contentPadding = PaddingValues(16.dp)) {
            OemSectionTitle(
                title = "Alertas Inteligentes & Segundo Plano",
                subtitle = "Continua monitorando sobre Waze/Maps com auto-encerramento (3 min sem BT ou 15 min ignição OFF)."
            )
            Spacer(modifier = Modifier.height(6.dp))

            OemSettingRow(
                title = "Monitorar em segundo plano (Bluetooth real)",
                subtitle = "Mantém o Foreground Service ativo enquanto você navega em outros apps.",
                trailing = {
                    ObdSwitch(
                        checked = settings.backgroundMonitoringEnabled,
                        onCheckedChange = viewModel::setBackgroundMonitoring
                    )
                }
            )

            OemSettingRow(
                title = "Alerta sonoro em eventos críticos",
                subtitle = "Toca bipe curto abaixando brevemente a música em superaquecimento ou falha de alternador.",
                showDivider = false,
                trailing = {
                    ObdSwitch(
                        checked = settings.criticalAlertAudioEnabled,
                        onCheckedChange = viewModel::setCriticalAlertAudio
                    )
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Notificações por tipo de alerta",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = "Ative ou desative individualmente cada aviso do OBD-II.",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(4.dp))

            AlertType.entries.forEachIndexed { index, type ->
                OemSettingRow(
                    title = type.label,
                    subtitle = type.description,
                    showDivider = index < AlertType.entries.lastIndex,
                    trailing = {
                        ObdSwitch(
                            checked = type !in settings.disabledAlertTypes,
                            onCheckedChange = { enabled ->
                                viewModel.setAlertTypeEnabled(type, enabled)
                            }
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(10.dp))

            PermissionStatusItem(
                label = "Banner Flutuante (SYSTEM_ALERT_WINDOW)",
                granted = uiState.permissions.canDrawOverlays,
                hint = if (uiState.permissions.canDrawOverlays) {
                    "Ativo — exibe alertas DriveOS por cima do Waze/Maps."
                } else {
                    "Sem permissão: o app usará notificação heads-up automaticamente."
                },
                actionLabel = if (uiState.permissions.canDrawOverlays) "Abrir" else "Conceder",
                onAction = viewModel::openOverlaySettings
            )

            if (!uiState.permissions.canDrawOverlays && uiState.permissions.isAndroid13OrHigher) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.warning.copy(alpha = 0.14f))
                        .border(1.dp, palette.warning.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Android 13+ (APK instalado direto): se 'Sobrepor a outros apps' aparecer bloqueado, toque em Info do App → menu ⋮ → 'Permitir configurações restritas'.",
                        color = palette.textPrimary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = viewModel::openAppDetailsSettings,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Info do App", color = palette.textPrimary, fontSize = 11.5.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            PermissionStatusItem(
                label = "Notificações (Fallback & Serviço)",
                granted = uiState.permissions.hasPostNotifications,
                hint = "Necessária para notificação persistente e fallback de alertas.",
                actionLabel = if (uiState.permissions.hasPostNotifications) "OK" else "Permitir",
                onAction = onRequestNotificationPermission
            )
        }
    }
}

@Composable
private fun ObdSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = theme.onAccent,
            checkedTrackColor = theme.accent
        )
    )
}

@Composable
private fun PermissionPromptRow(
    title: String,
    description: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(theme.accentSoft)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Text(
                text = description,
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = theme.accent,
                contentColor = theme.onAccent
            )
        ) {
            Text(buttonLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PermissionStatusItem(
    label: String,
    granted: Boolean,
    hint: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = label,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
                OemStatusBadge(
                    text = if (granted) "Ativa" else "Pendente",
                    dotColor = if (granted) palette.ok else palette.warning
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = hint,
                color = palette.textSecondary,
                fontSize = 11.5.sp
            )
        }
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(actionLabel, color = palette.textPrimary, fontSize = 12.sp)
        }
    }
}
