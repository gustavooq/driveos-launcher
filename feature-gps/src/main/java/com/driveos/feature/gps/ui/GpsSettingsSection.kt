package com.driveos.feature.gps.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.driveos.feature.gps.data.preferences.GpsSettings
import com.driveos.feature.gps.domain.radar.RadarImportMode
import com.driveos.feature.gps.domain.routing.NavigationSoundPack

@Composable
fun GpsSettingsSection(
    coordinator: GpsFeatureCoordinator,
    onRequestImportTxt: () -> Unit,
    onShowMessage: (String) -> Unit,
    migratedNavigationContent: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val settings by coordinator.settings.collectAsStateWithLifecycle()
    val dbStatus by coordinator.databaseStatus.collectAsStateWithLifecycle()

    var mirrorUrlDraft by remember(settings.osmFallbackMirrorUrl) {
        mutableStateOf(settings.osmFallbackMirrorUrl)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Native GPS master card
        OemCard {
            OemSectionTitle(
                title = "GPS Nativo Monocromático",
                subtitle = "Mapa vetorial offline com radares locais e custo zero de RAM quando desligado"
            )
            Spacer(modifier = Modifier.height(10.dp))
            OemSettingRow(
                title = "Ativar GPS Nativo",
                subtitle = if (settings.nativeGpsEnabled) {
                    "Ativo no ciclo da Home e no slot fixo GPS dos Favoritos"
                } else {
                    "Desligado (MapLibre não é inicializado)"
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
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Perfil de desempenho",
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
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
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Meta ativa: ${coordinator.resolvedMaxFps()} FPS",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 12.sp
                )
            }
        }

        // 2. Radar alerts card
        OemCard {
            OemSectionTitle(
                title = "Alertas de Radar",
                subtitle = "100% offline e privado — nenhuma localização é enviada para servidores"
            )
            Spacer(modifier = Modifier.height(12.dp))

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
                text = "Som de alerta",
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
                        RadarSoundMode.ALWAYS -> "Sempre"
                        RadarSoundMode.OVERSPEED_ONLY -> "Acima"
                        RadarSoundMode.SILENT -> "Silencioso"
                    }
                },
                onSelect = { coordinator.setRadarSoundMode(it) },
                fillWidth = true
            )

            Spacer(modifier = Modifier.height(14.dp))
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
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Sons curtos de aviso como padrão. Pacotes de voz personalizados poderão ser trocados aqui futuramente.",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 12.sp
            )
        }

        // 3. Hybrid radar database card
        OemCard {
            OemSectionTitle(
                title = "Base Híbrida de Radares",
                subtitle = "OpenStreetMap · Brasil (${dbStatus.osmCount} pontos) · Atualizado: ${dbStatus.osmUpdatedAt}"
            )
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "${dbStatus.activeCount} radares ativos no dispositivo",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        coordinator.refreshOsmDatabaseOnline { result ->
                            result.onSuccess { count ->
                                onShowMessage("Base OSM atualizada ($count radares)")
                            }.onFailure { err ->
                                onShowMessage(err.message ?: "Falha ao atualizar base OSM")
                            }
                        }
                    },
                    enabled = !dbStatus.isUpdating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    ),
                    modifier = Modifier.weight(1f)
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
                    Text("Atualizar base")
                }

                OutlinedButton(
                    onClick = onRequestImportTxt,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar .txt")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Modo de importação MapaRadar / iGO",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            OemSegmentedControl(
                options = RadarImportMode.entries,
                selected = settings.radarImportMode,
                labelProvider = { it.label },
                onSelect = { coordinator.setRadarImportMode(it) },
                fillWidth = true
            )

            if (dbStatus.importedCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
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

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = palette.border)
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = mirrorUrlDraft,
                onValueChange = { mirrorUrlDraft = it },
                label = { Text("URL JSON de fallback (opcional)") },
                placeholder = { Text("https://.../osm_br_radars.json") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = theme.accent,
                    unfocusedBorderColor = palette.border
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = {
                        coordinator.setOsmFallbackMirrorUrl(mirrorUrlDraft)
                        onShowMessage("URL de fallback salva")
                    }
                ) {
                    Text("Salvar URL")
                }
            }
        }

        // 4. Offline map cache card
        OemCard {
            OemSectionTitle(
                title = "Cache Offline do Mapa",
                subtitle = "Armazenamento local dos tiles vetoriais monocromáticos"
            )
            Spacer(modifier = Modifier.height(12.dp))
            OemSegmentedControl(
                options = GpsSettings.ALLOWED_CACHE_LIMITS_MB,
                selected = settings.offlineCacheMaxMb,
                labelProvider = { "$it MB" },
                onSelect = {
                    coordinator.setOfflineCacheMaxMb(it)
                    MapLibreInitializer.applyCacheLimit(context, it)
                },
                fillWidth = true
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    MapLibreInitializer.clearAmbientCache(context) { ok ->
                        onShowMessage(if (ok) "Cache do mapa limpo" else "Não foi possível limpar o cache")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Limpar cache do mapa")
            }
        }

        // 5. App-owned migrated navigation settings (Casa / Trabalho / Navegador padrão)
        migratedNavigationContent()
    }
}
