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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.driveos.feature.obd.data.preferences.ClusterFontScale
import com.driveos.feature.obd.data.preferences.RangeCalculationMode
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.obd.model.SimulatorScenario
import kotlinx.coroutines.delay
import java.util.Locale

private enum class ObdSettingsSubScreen(val title: String) {
    MAIN("OBD-II"),
    ALERTS("Alertas & Segundo Plano"),
    MOTOR("Motor & Calibração"),
    ADVANCED("Avançado (Velocidade, Clones & Simulador)")
}

/**
 * Embedded non-scrolling OBD-II settings section rendered inside `:app`'s scrollable Settings
 * `OBD-II` tab. Organized into a clean overview + 3 focused sub-screens so the user is never
 * overwhelmed by a giant wall of switches on automotive head units.
 */
@Composable
fun ObdSettingsSection(
    onRequestBluetoothPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onFeedback: ((String) -> Unit)? = null,
    motorCalibrationContent: (@Composable () -> Unit)? = null
) {
    val viewModel: ObdViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val settings = uiState.settings
    val profile = uiState.vehicleProfile
    val lifecycleOwner = LocalLifecycleOwner.current
    var inlineFeedback by remember { mutableStateOf<String?>(null) }
    var subScreen by rememberSaveable { mutableStateOf(ObdSettingsSubScreen.MAIN) }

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

        if (subScreen != ObdSettingsSubScreen.MAIN) {
            ObdSubScreenHeader(
                title = subScreen.title,
                onBack = { subScreen = ObdSettingsSubScreen.MAIN }
            )
        }

        when (subScreen) {
            ObdSettingsSubScreen.MAIN -> {
                // 1. Exibição na Home + Reconexão
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "OBD-II no Painel",
                        subtitle = "Controle rápido da página OBD-II e da reconexão automática."
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OemSettingRow(
                        title = "Mostrar OBD-II na Tela Inicial",
                        subtitle = if (settings.showObdOnHome) {
                            "Ativo — 3 telas na Home (OBD-II, Painel e Favoritos)."
                        } else {
                            "Oculto — 2 telas na Home (Painel e Favoritos)."
                        },
                        trailing = {
                            ObdSwitch(
                                checked = settings.showObdOnHome,
                                onCheckedChange = viewModel::setShowObdOnHome
                            )
                        }
                    )
                    OemSettingRow(
                        title = "Reconexão automática ao abrir",
                        subtitle = "Conecta ao último adaptador salvo quando o DriveOS abrir ou acordar.",
                        trailing = {
                            ObdSwitch(
                                checked = settings.autoReconnectOnStart,
                                onCheckedChange = viewModel::setAutoReconnect
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Tamanho da fonte dos clusters",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OemSegmentedControl(
                        options = ClusterFontScale.entries,
                        selected = settings.clusterFontScale,
                        labelProvider = { it.label },
                        onSelect = viewModel::setClusterFontScale,
                        fillWidth = true
                    )
                }

                // 2. Adaptador ELM327 (Bluetooth SPP)
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OemSectionTitle(
                            title = "Adaptador OBD-II (Bluetooth)",
                            subtitle = if (settings.lastDeviceName.isNotBlank()) {
                                "Salvo: ${settings.lastDeviceName}"
                            } else {
                                "Selecione seu ELM327 pareado no Android."
                            },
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
                            text = "Nenhum dispositivo Bluetooth pareado encontrado. Toque em 'Parear' para parear seu adaptador ELM327 (PIN 1234 ou 0000).",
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

                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Guia rápido — Adaptador ELM327",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "• Adaptador testado e recomendado: ELM327 Bluetooth.\n" +
                                "• Como conectar: plugue na porta OBD-II do veículo, ligue a ignição, pareie no Bluetooth do Android (PIN padrão 1234 ou 0000) e selecione acima.\n" +
                                "• Atenção à senha Bluetooth: alguns adaptadores OBD têm senha fixa e a multimídia também possui senha própria. Se não parear, altere a senha Bluetooth nas configurações da multimídia para a mesma senha do OBD.",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                // 3. Sub-screen navigation cards
                val activeAlertsCount = AlertType.entries.size - settings.disabledAlertTypes.size
                ObdSubScreenNavCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Alertas & Segundo Plano",
                    subtitle = "$activeAlertsCount/${AlertType.entries.size} alertas ativos • " +
                        if (settings.backgroundMonitoringEnabled) "Segundo plano ligado" else "Segundo plano desligado",
                    onClick = { subScreen = ObdSettingsSubScreen.ALERTS }
                )

                if (motorCalibrationContent != null) {
                    val motorSummary = "${profile.fuelType.shortLabel} • " +
                        "${String.format(Locale.US, "%.1f", profile.displacementLiters).replace('.', ',')}L • " +
                        "Tanque ${profile.tankCapacityLiters.toInt()}L • Calib. ${profile.fuelCalibrationPercent}%"
                    ObdSubScreenNavCard(
                        icon = Icons.Rounded.Build,
                        title = "Motor & Calibração",
                        subtitle = motorSummary,
                        onClick = { subScreen = ObdSettingsSubScreen.MOTOR }
                    )
                }

                ObdSubScreenNavCard(
                    icon = Icons.Rounded.Tune,
                    title = "Avançado",
                    subtitle = "Velocidade: ${settings.speedSourcePreference.label} • " +
                        if (settings.simulatorEnabled) "Simulador ativo" else "Clones v2.1, Log ELM e Simulador",
                    onClick = { subScreen = ObdSettingsSubScreen.ADVANCED }
                )
            }

            ObdSettingsSubScreen.ALERTS -> {
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Monitoramento & Som",
                        subtitle = "Continua monitorando sobre Waze/Maps com auto-encerramento (3 min sem BT ou 15 min ignição OFF)."
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    OemSettingRow(
                        title = "Monitorar em segundo plano (Bluetooth real)",
                        subtitle = "Mantém o serviço ativo enquanto você navega em outros apps.",
                        trailing = {
                            ObdSwitch(
                                checked = settings.backgroundMonitoringEnabled,
                                onCheckedChange = viewModel::setBackgroundMonitoring
                            )
                        }
                    )

                    OemSettingRow(
                        title = "Alerta sonoro em eventos críticos",
                        subtitle = "Toca bipe curto abaixando brevemente a música em superaquecimento ou bateria.",
                        showDivider = false,
                        trailing = {
                            ObdSwitch(
                                checked = settings.criticalAlertAudioEnabled,
                                onCheckedChange = viewModel::setCriticalAlertAudio
                            )
                        }
                    )
                }

                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Notificações por tipo de alerta",
                        subtitle = "Ative ou desative individualmente cada aviso do OBD-II."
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
                }

                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Permissões de Alerta & Teste",
                        subtitle = "Permite exibir banners flutuantes por cima de outros apps."
                    )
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
                                text = "Android 13+: se 'Sobrepor a outros apps' estiver bloqueado, toque em Info do App → menu ⋮ → 'Permitir configurações restritas'.",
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

                    Spacer(modifier = Modifier.height(12.dp))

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
            }

            ObdSettingsSubScreen.MOTOR -> {
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Cálculo do Alcance Estimado",
                        subtitle = "Consumo médio (padrão) entrega autonomia mais estável; o instantâneo oscila conforme o acelerador."
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OemSegmentedControl(
                        options = RangeCalculationMode.entries,
                        selected = settings.rangeCalculationMode,
                        labelProvider = { it.label },
                        onSelect = viewModel::setRangeCalculationMode,
                        fillWidth = true
                    )
                }
                motorCalibrationContent?.invoke()
            }

            ObdSettingsSubScreen.ADVANCED -> {
                // 1. Fonte de Velocidade na Home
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

                // 2. Compatibilidade ELM327 & Log
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Compatibilidade & Diagnóstico ELM327",
                        subtitle = "Ajustes para adaptadores clones e cópia do log de comunicação."
                    )
                    Spacer(modifier = Modifier.height(6.dp))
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
                    Spacer(modifier = Modifier.height(8.dp))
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
                                text = "ELM327 • ${uiState.deviceInfo.elmVersion}",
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
                        subtitle = "Roda direto no app sem exigir Bluetooth para testar painel, consumo, alertas e DTCs."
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
                }
            }
        }
    }
}

@Composable
private fun ObdSubScreenHeader(
    title: String,
    onBack: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onBack)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Voltar",
            tint = theme.accent,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = title,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = "Toque para voltar ao resumo OBD-II",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
private fun ObdSubScreenNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    OemCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = subtitle,
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(22.dp)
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
