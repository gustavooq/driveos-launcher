package com.driveos.feature.music.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.driveos.core.ui.components.OemCard
import com.driveos.core.ui.components.OemSectionTitle
import com.driveos.core.ui.components.OemSegmentedControl
import com.driveos.core.ui.components.OemSettingRow
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.music.data.LibraryLogic
import com.driveos.feature.music.model.FolderViewMode
import com.driveos.feature.music.model.MusicFolder

private enum class FolderModalMode {
    ADD_HIDDEN,
    MANAGE_HIDDEN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicSettingsSection(
    onRequestAudioPermission: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel: MusicFeatureViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = theme.scaleFactor

    LaunchedEffect(Unit) {
        viewModel.refreshFoldersForSettings()
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshFoldersForSettings()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val settings = state.settings
    var folderModal by remember { mutableStateOf<FolderModalMode?>(null) }

    val hiddenCount = settings.hiddenFolders.size
    val hiddenSubtitle = when (hiddenCount) {
        0 -> "Nenhuma pasta oculta"
        1 -> "1 pasta oculta"
        else -> "$hiddenCount pastas ocultas"
    }

    val detectedByPath = remember(state.allDetectedFolders) {
        LibraryLogic.aggregateFoldersByPath(state.allDetectedFolders).associateBy { it.path }
    }
    val visibleToHide = remember(detectedByPath, settings.hiddenFolders) {
        detectedByPath.values.filterNot { it.path in settings.hiddenFolders }
    }
    val hiddenFoldersList = remember(detectedByPath, settings.hiddenFolders) {
        settings.hiddenFolders.sorted().map { path ->
            detectedByPath[path] ?: MusicFolder(
                path = path,
                name = path.substringAfterLast('/').ifEmpty { path },
                storageLabel = "",
                trackCount = 0,
                sampleTrackId = null,
                sampleContentUri = null,
                sampleArtworkUri = null
            )
        }
    }

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = theme.onAccent,
        checkedTrackColor = theme.accent,
        checkedBorderColor = theme.accent,
        uncheckedThumbColor = palette.textSecondary,
        uncheckedTrackColor = palette.surfaceElevated,
        uncheckedBorderColor = palette.border
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!state.hasPermission) {
            OemCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                borderColor = palette.warning.copy(alpha = 0.55f),
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.warning.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = palette.warning,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Permissão de áudio pendente",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (15 * s).coerceAtMost(19f).sp
                        )
                        Text(
                            text = "Libere o acesso aos arquivos de áudio para listar pastas e músicas locais.",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = (13 * s).coerceAtMost(17f).sp
                        )
                    }
                    Button(
                        onClick = onRequestAudioPermission,
                        shape = RoundedCornerShape(palette.buttonCornerRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent,
                            contentColor = theme.onAccent
                        )
                    ) {
                        Text(
                            text = "Permitir",
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (13 * s).coerceAtMost(17f).sp
                        )
                    }
                }
            }
        }

        OemCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
        ) {
            OemSectionTitle(
                title = "Reprodução",
                subtitle = "Comportamento ao ligar a multimídia e durante a condução."
            )
            Spacer(modifier = Modifier.height(6.dp))

            OemSettingRow(
                title = "Tocar automaticamente ao ligar/acordar",
                subtitle = "Retoma a última música do cache local ao ligar o carro.",
                onClick = { viewModel.setAutoPlayOnWake(!settings.autoPlayOnWake) }
            ) {
                Switch(
                    checked = settings.autoPlayOnWake,
                    onCheckedChange = viewModel::setAutoPlayOnWake,
                    colors = switchColors
                )
            }

            OemSettingRow(
                title = "Gradiente dinâmico no player",
                subtitle = "Aplica a cor dominante da capa ao fundo do player.",
                onClick = { viewModel.setAlbumGradientInPlayer(!settings.albumGradientInPlayer) }
            ) {
                Switch(
                    checked = settings.albumGradientInPlayer,
                    onCheckedChange = viewModel::setAlbumGradientInPlayer,
                    colors = switchColors
                )
            }

            OemSettingRow(
                title = "Manter tela acesa no player",
                subtitle = "Evita que a tela apague enquanto o player estiver aberto.",
                showDivider = false,
                onClick = { viewModel.setKeepScreenOnInPlayer(!settings.keepScreenOnInPlayer) }
            ) {
                Switch(
                    checked = settings.keepScreenOnInPlayer,
                    onCheckedChange = viewModel::setKeepScreenOnInPlayer,
                    colors = switchColors
                )
            }
        }

        OemCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
        ) {
            OemSectionTitle(
                title = "Biblioteca",
                subtitle = "Organização de pastas e filtros de áudio local."
            )
            Spacer(modifier = Modifier.height(6.dp))

            OemSettingRow(
                title = "Visualização de pastas",
                subtitle = "Escolha como navegar pelos diretórios de música."
            ) {
                OemSegmentedControl(
                    options = listOf(FolderViewMode.DIRECT, FolderViewMode.TREE),
                    selected = settings.folderViewMode,
                    labelProvider = { mode ->
                        if (mode == FolderViewMode.DIRECT) "Direto" else "Árvore"
                    },
                    onSelect = viewModel::setFolderViewMode
                )
            }

            OemSettingRow(
                title = "Pastas ocultas",
                subtitle = hiddenSubtitle
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { folderModal = FolderModalMode.MANAGE_HIDDEN },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Ver pastas ocultas",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { folderModal = FolderModalMode.ADD_HIDDEN },
                        shape = RoundedCornerShape(14.dp),
                        color = theme.accentSoft,
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Ocultar pasta",
                                tint = theme.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            OemSettingRow(
                title = "Ignorar áudios < 45s",
                subtitle = "Oculta áudios curtos, alertas e mensagens de voz.",
                showDivider = false,
                onClick = { viewModel.setIgnoreShortAudio45s(!settings.ignoreShortAudio45s) }
            ) {
                Switch(
                    checked = settings.ignoreShortAudio45s,
                    onCheckedChange = viewModel::setIgnoreShortAudio45s,
                    colors = switchColors
                )
            }
        }
    }

    val activeModal = folderModal
    if (activeModal != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { folderModal = null },
            sheetState = sheetState,
            containerColor = palette.surfaceElevated,
            contentColor = palette.textPrimary,
            dragHandle = {
                BottomSheetDefaults.DragHandle(color = palette.textTertiary.copy(alpha = 0.5f))
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(
                        text = if (activeModal == FolderModalMode.ADD_HIDDEN) {
                            "Escolher pasta para ocultar"
                        } else {
                            "Pastas ocultas"
                        },
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (20 * s).coerceAtMost(25f).sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (activeModal == FolderModalMode.ADD_HIDDEN) {
                            "Toque em uma pasta para escondê-la da biblioteca."
                        } else {
                            "Restaure pastas para voltarem à biblioteca."
                        },
                        fontFamily = theme.uiFont,
                        fontSize = (13 * s).coerceAtMost(17f).sp,
                        color = palette.textSecondary
                    )
                }
                HorizontalDivider(color = palette.border)

                val list = if (activeModal == FolderModalMode.ADD_HIDDEN) visibleToHide else hiddenFoldersList
                if (list.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activeModal == FolderModalMode.ADD_HIDDEN) {
                                if (!state.hasPermission) {
                                    "Permita acesso ao áudio para listar as pastas disponíveis."
                                } else {
                                    "Todas as pastas detectadas já estão ocultas."
                                }
                            } else {
                                "Nenhuma pasta oculta."
                            },
                            fontFamily = theme.uiFont,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.path }) { folder ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                onClick = {
                                    if (activeModal == FolderModalMode.ADD_HIDDEN) {
                                        viewModel.hideFolder(folder.path)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(theme.accentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = theme.accent,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.name,
                                            fontFamily = theme.uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = (15 * s).coerceAtMost(19f).sp,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (folder.storageLabel.isNotBlank()) {
                                                "${folder.path} • ${folder.storageLabel}"
                                            } else {
                                                folder.path
                                            },
                                            fontFamily = theme.uiFont,
                                            fontSize = (12 * s).coerceAtMost(16f).sp,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (activeModal == FolderModalMode.MANAGE_HIDDEN) {
                                        Button(
                                            onClick = { viewModel.restoreFolder(folder.path) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = theme.accentSoft,
                                                contentColor = theme.accent
                                            )
                                        ) {
                                            Icon(
                                                Icons.Rounded.Restore,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Restaurar",
                                                fontFamily = theme.uiFont,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Ocultar",
                                            fontFamily = theme.uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = (13 * s).coerceAtMost(17f).sp,
                                            color = theme.accent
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
}
