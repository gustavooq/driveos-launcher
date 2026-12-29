package com.driveos.feature.gps.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.driveos.core.telemetry.GpsPerformanceProfile
import com.driveos.core.telemetry.RadarSoundMode
import com.driveos.core.ui.components.OemCard
import com.driveos.core.ui.components.OemSectionTitle
import com.driveos.core.ui.components.OemSegmentedControl
import com.driveos.core.ui.components.OemSettingRow
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator
import com.driveos.feature.gps.data.offline.OfflineMapCacheManager
import com.driveos.feature.gps.data.offline.OfflineRadiusOption
import com.driveos.feature.gps.data.preferences.GpsSettings
import com.driveos.feature.gps.domain.radar.RadarImportMode
import com.driveos.feature.gps.domain.routing.NavigationSoundPack

private enum class GpsSettingsSubScreen(val title: String) {
    MAIN("GPS"),
    DESTINATIONS("Destinos & Navegação"),
    RADARS("Radares & Sons"),
    OFFLINE_MAPS("Mapas Offline & Cache")
}

private enum class HomeCardStyleOption(val label: String, val isClean: Boolean) {
    MAP_WAZE("Mapa (Waze)", false),
    CLEAN("Modo Clean", true)
}

@Composable
fun GpsSettingsSection(
    coordinator: GpsFeatureCoordinator,
    onRequestImportTxt: () -> Unit,
    onShowMessage: (String) -> Unit,
    migratedNavigationContent: @Composable () -> Unit = {}
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val settings by coordinator.settings.collectAsStateWithLifecycle()
    val dbStatus by coordinator.databaseStatus.collectAsStateWithLifecycle()
    val offlineState by coordinator.offlineCacheState.collectAsStateWithLifecycle()
    val location by coordinator.latestLocation.collectAsStateWithLifecycle()

    var subScreen by rememberSaveable { mutableStateOf(GpsSettingsSubScreen.MAIN) }
    var showAdvancedFps by remember { mutableStateOf(false) }
    var showAdvancedRadarImport by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (subScreen != GpsSettingsSubScreen.MAIN) {
            GpsSubScreenHeader(
                title = subScreen.title,
                onBack = { subScreen = GpsSettingsSubScreen.MAIN }
            )
        }

        when (subScreen) {
            GpsSettingsSubScreen.MAIN -> {
                // 1. Native GPS master switch + Home card mode
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "GPS Nativo DriveOS",
                        subtitle = "Mapa estilo Waze com cache offline e custo zero de RAM quando desligado."
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OemSettingRow(
                        title = "Ativar GPS Nativo",
                        subtitle = if (settings.nativeGpsEnabled) {
                            "Ativo na Home, nos atalhos Casa/Trabalho e no slot GPS."
                        } else {
                            "Desligado (MapLibre não é inicializado)."
                        },
                        showDivider = settings.nativeGpsEnabled
                    ) {
                        Switch(
                            checked = settings.nativeGpsEnabled,
                            onCheckedChange = { enabled ->
                                coordinator.setNativeGpsEnabled(enabled)
                                onShowMessage(if (enabled) "GPS Nativo ativado" else "GPS Nativo desativado")
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = theme.onAccent,
                                checkedTrackColor = theme.accent
                            )
                        )
                    }

                    if (settings.nativeGpsEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Card na Tela Inicial",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (settings.homeCardCleanMode) {
                                "Modo Clean: apenas seta, distância, rua e radar (0% GPU na Home)."
                            } else {
                                "Mapa (Waze): exibe mapa vetorial compacto com rota roxa e velocímetro."
                            },
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OemSegmentedControl(
                            options = HomeCardStyleOption.entries,
                            selected = if (settings.homeCardCleanMode) {
                                HomeCardStyleOption.CLEAN
                            } else {
                                HomeCardStyleOption.MAP_WAZE
                            },
                            labelProvider = { it.label },
                            onSelect = { coordinator.setHomeCardCleanMode(it.isClean) },
                            fillWidth = true
                        )
                    }
                }

                // 2. Three clean sub-screen navigation cards
                GpsSubScreenNavCard(
                    icon = Icons.Outlined.Navigation,
                    title = "Destinos & Navegação",
                    subtitle = "Endereços Casa e Trabalho, app externo e Modo Direção",
                    onClick = { subScreen = GpsSettingsSubScreen.DESTINATIONS }
                )

                val radarSummary = if (settings.radarAlertsEnabled) {
                    val soundLabel = when (settings.radarSoundMode) {
                        RadarSoundMode.ALWAYS -> "Com som"
                        RadarSoundMode.OVERSPEED_ONLY -> "Só acima"
                        RadarSoundMode.SILENT -> "Sem som"
                    }
                    "Ativo • ${settings.radarAlertDistanceMeters} m • $soundLabel • ${dbStatus.activeCount} radares"
                } else {
                    "Avisos de radar desligados"
                }
                GpsSubScreenNavCard(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "Radares & Sons",
                    subtitle = radarSummary,
                    onClick = { subScreen = GpsSettingsSubScreen.RADARS }
                )

                val cacheSummary = if (offlineState.regions.isNotEmpty()) {
                    "${offlineState.regions.size} mapa(s) salvo(s) • ${OfflineMapCacheManager.formatBytesMb(offlineState.totalSizeBytes)}"
                } else {
                    "Guardar região (10 a 50 km), cache automático de rota e limpeza"
                }
                GpsSubScreenNavCard(
                    icon = Icons.Outlined.Map,
                    title = "Mapas Offline & Cache",
                    subtitle = cacheSummary,
                    onClick = { subScreen = GpsSettingsSubScreen.OFFLINE_MAPS }
                )

                // 3. Collapsible Advanced FPS profile
                if (settings.nativeGpsEnabled) {
                    OemCard(contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAdvancedFps = !showAdvancedFps },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Avançado (Desempenho / FPS)",
                                    color = palette.textPrimary,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Meta ativa: ${coordinator.resolvedMaxFps()} FPS",
                                    color = palette.textSecondary,
                                    fontFamily = theme.uiFont,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(
                                imageVector = if (showAdvancedFps) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = palette.textSecondary
                            )
                        }

                        AnimatedVisibility(visible = showAdvancedFps) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                OemSegmentedControl(
                                    options = GpsPerformanceProfile.entries,
                                    selected = settings.performanceProfile,
                                    labelProvider = { profile ->
                                        when (profile) {
                                            GpsPerformanceProfile.AUTO -> "Auto"
                                            GpsPerformanceProfile.LIGHT_20FPS -> "Leve 20"
                                            GpsPerformanceProfile.BALANCED_30FPS -> "30 FPS"
                                            GpsPerformanceProfile.FLUID_60FPS -> "60 FPS"
                                        }
                                    },
                                    onSelect = { coordinator.setPerformanceProfile(it) },
                                    fillWidth = true
                                )
                            }
                        }
                    }
                }
            }

            GpsSettingsSubScreen.DESTINATIONS -> {
                migratedNavigationContent()
            }

            GpsSettingsSubScreen.RADARS -> {
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Alertas de Radar",
                        subtitle = "100% offline e privado — nenhuma localização é enviada para servidores."
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OemSettingRow(
                        title = "Ativar avisos de radar",
                        subtitle = "Mostra placa de limite e distância na Home e no GPS em tela cheia.",
                        showDivider = settings.radarAlertsEnabled
                    ) {
                        Switch(
                            checked = settings.radarAlertsEnabled,
                            onCheckedChange = { coordinator.setRadarAlertsEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = theme.onAccent,
                                checkedTrackColor = theme.accent
                            )
                        )
                    }

                    if (settings.radarAlertsEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Antecedência do alerta",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OemSegmentedControl(
                            options = GpsSettings.ALLOWED_ALERT_DISTANCES,
                            selected = settings.radarAlertDistanceMeters,
                            labelProvider = { "$it m" },
                            onSelect = { coordinator.setRadarAlertDistanceMeters(it) },
                            fillWidth = true
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Som de alerta de radar",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OemSegmentedControl(
                            options = RadarSoundMode.entries,
                            selected = settings.radarSoundMode,
                            labelProvider = {
                                when (it) {
                                    RadarSoundMode.ALWAYS -> "Com som"
                                    RadarSoundMode.OVERSPEED_ONLY -> "Só acima"
                                    RadarSoundMode.SILENT -> "Sem som"
                                }
                            },
                            onSelect = { coordinator.setRadarSoundMode(it) },
                            fillWidth = true
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Áudio da navegação (rotas)",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OemSegmentedControl(
                        options = NavigationSoundPack.entries,
                        selected = settings.navigationSoundPack,
                        labelProvider = { it.label },
                        onSelect = { coordinator.setNavigationSoundPack(it) },
                        fillWidth = true
                    )
                }

                // Base de radares + Importação avançada recolhível
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Base de Radares (${dbStatus.activeCount} ativos)",
                        subtitle = "OpenStreetMap Brasil • Atualizado: ${dbStatus.osmUpdatedAt}"
                    )

                    dbStatus.lastError?.let { err ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = err,
                            color = palette.critical,
                            fontFamily = theme.uiFont,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            coordinator.refreshOsmDatabaseOnline { result ->
                                result.onSuccess { count ->
                                    onShowMessage("Base de radares atualizada ($count pontos)")
                                }.onFailure { err ->
                                    onShowMessage(err.message ?: "Falha ao atualizar radares")
                                }
                            }
                        },
                        enabled = !dbStatus.isUpdating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent,
                            contentColor = theme.onAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (dbStatus.isUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = theme.onAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Atualizar radares", fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedRadarImport = !showAdvancedRadarImport },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Avançado: importar arquivo .txt (MapaRadar / iGO)",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                        Icon(
                            imageVector = if (showAdvancedRadarImport) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = palette.textSecondary
                        )
                    }

                    AnimatedVisibility(visible = showAdvancedRadarImport) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRequestImportTxt,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.UploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Importar .txt")
                            }

                            OemSegmentedControl(
                                options = RadarImportMode.entries,
                                selected = settings.radarImportMode,
                                labelProvider = { it.label },
                                onSelect = { coordinator.setRadarImportMode(it) },
                                fillWidth = true
                            )

                            if (dbStatus.importedCount > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${dbStatus.importedFileName ?: "Base importada"} (${dbStatus.importedCount})",
                                        color = palette.textSecondary,
                                        fontFamily = theme.uiFont,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            coordinator.removeImportedDatabase()
                                            onShowMessage("Base importada removida")
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Remover")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            GpsSettingsSubScreen.OFFLINE_MAPS -> {
                LaunchedEffect(Unit) {
                    coordinator.refreshOfflineCache()
                }

                // 1. Guardar mapa da região (10km, 20km, 30km, 50km)
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    OemSectionTitle(
                        title = "Guardar mapa da região",
                        subtitle = if (location.hasFix) {
                            "Baixa o mapa vetorial ao redor da sua posição atual. Você pode acumular várias regiões."
                        } else {
                            "Aguardando sinal GPS para identificar sua região atual."
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OfflineRadiusOption.entries.forEach { option ->
                            val enabled = location.hasFix && !offlineState.isDownloading && !offlineState.isClearing
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (enabled) palette.surfaceElevated else palette.surfaceElevated.copy(alpha = 0.5f))
                                    .border(1.dp, if (enabled) theme.accent.copy(alpha = 0.55f) else palette.border, RoundedCornerShape(14.dp))
                                    .clickable(enabled = enabled) {
                                        coordinator.downloadOfflineRegion(option)
                                    }
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudDownload,
                                    contentDescription = null,
                                    tint = if (enabled) theme.accent else palette.textTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = option.label,
                                    color = if (enabled) palette.textPrimary else palette.textTertiary,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = option.estimatedSizeLabel,
                                    color = palette.textSecondary,
                                    fontFamily = theme.uiFont,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    if (offlineState.isDownloading) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = offlineState.downloadLabel,
                                color = palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp
                            )
                            Text(
                                text = "${offlineState.downloadProgressPercent}%",
                                color = theme.accent,
                                fontFamily = theme.numericFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { offlineState.downloadProgressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = theme.accent,
                            trackColor = palette.surfaceElevated
                        )
                    }

                    offlineState.statusMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = msg,
                            color = theme.accent,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Rotas fora das áreas salvas: quando você traçar uma rota para outra cidade, o DriveOS baixa automaticamente apenas o corredor da rota planejada.",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 12.sp
                    )
                }

                // 2. Saved regions list + Clear all GPS cache button
                OemCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OemSectionTitle(
                            title = "Regiões e Rotas em Cache",
                            subtitle = if (offlineState.regions.isEmpty()) {
                                "Nenhuma região fixa salva ainda."
                            } else {
                                "Total ocupado: ${OfflineMapCacheManager.formatBytesMb(offlineState.totalSizeBytes)}"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (offlineState.regions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            offlineState.regions.forEach { region ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.surfaceElevated)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = region.name,
                                            color = palette.textPrimary,
                                            fontFamily = theme.uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(if (region.isRouteCorridor) "Corredor de rota" else "Raio ${region.radiusKm} km")
                                                append(" • ")
                                                append(OfflineMapCacheManager.formatBytesMb(region.sizeBytes))
                                            },
                                            color = palette.textSecondary,
                                            fontFamily = theme.uiFont,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    IconButton(onClick = { coordinator.deleteOfflineRegion(region.id) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Remover região",
                                            tint = palette.critical,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { coordinator.clearOfflineMapCache() },
                        enabled = !offlineState.isDownloading && !offlineState.isClearing,
                        border = BorderStroke(1.dp, palette.critical.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = palette.critical,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (offlineState.isClearing) "Apagando cache..." else "Apagar cache do GPS",
                            color = palette.critical,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsSubScreenHeader(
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
                text = "Toque para voltar ao resumo do GPS",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
private fun GpsSubScreenNavCard(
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
