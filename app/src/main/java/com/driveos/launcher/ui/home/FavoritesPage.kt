package com.driveos.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.components.OemBottomSheetPanel
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.service.system.SystemStatus
import com.driveos.launcher.ui.components.NativeMusicIcon
import com.driveos.launcher.ui.components.OemAppIcon

@Composable
fun FavoritesPage(
    systemStatus: SystemStatus,
    useOemIcons: Boolean,
    hasMissingPermission: Boolean,
    favoriteSlots: Map<Int, String>,
    installedApps: List<AppInfo>,
    onLaunchApp: (String) -> Unit,
    onOpenNativeMusic: () -> Unit,
    onOpenNativeGps: () -> Unit = {},
    onPickFavoriteSlot: (Int) -> Unit,
    onMoveFavoriteSlot: (fromSlot: Int, toSlot: Int) -> Unit,
    onRemoveFavoriteSlot: (Int) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val appsByComponent = remember(installedApps) {
        installedApps.associateBy { it.componentName }
    }
    var menuSlot by remember { mutableStateOf<Int?>(null) }
    var movingFromSlot by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = movingFromSlot != null || menuSlot != null) {
        if (movingFromSlot != null) {
            movingFromSlot = null
        } else {
            menuSlot = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = systemStatus.dateShort,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = (22 * theme.scaleFactor).sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = if (systemStatus.isWifiConnected) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
                    contentDescription = "Wi-Fi",
                    tint = if (systemStatus.isWifiConnected) palette.textPrimary else palette.textTertiary,
                    modifier = Modifier.size(22.dp)
                )

                if (systemStatus.isBluetoothEnabled != null) {
                    Icon(
                        imageVector = Icons.Outlined.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (systemStatus.isBluetoothEnabled) palette.textPrimary else palette.textTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Icon(
                    imageVector = if (systemStatus.isGpsEnabled) Icons.Outlined.GpsFixed else Icons.Outlined.GpsOff,
                    contentDescription = "GPS",
                    tint = if (systemStatus.isGpsEnabled) palette.textPrimary else palette.textTertiary,
                    modifier = Modifier.size(22.dp)
                )

                Box {
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(24.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Configurações",
                                color = palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = (15 * theme.scaleFactor).sp
                            )
                        }
                    }

                    if (hasMissingPermission) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 2.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(palette.critical)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            for (row in 0 until 2) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    for (col in 0 until 4) {
                        val slot = row * 4 + col
                        if (slot == 7) {
                            DrawerFixedTile(
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        } else {
                            val token = favoriteSlots[slot]
                            if (token == LauncherSettings.NATIVE_MUSIC_TOKEN) {
                                NativeMusicFavoriteTile(
                                    useOemIcons = useOemIcons,
                                    onClick = onOpenNativeMusic,
                                    onLongClick = {
                                        movingFromSlot = null
                                        menuSlot = slot
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            } else if (token == LauncherSettings.NATIVE_GPS_TOKEN) {
                                NativeGpsFavoriteTile(
                                    onClick = onOpenNativeGps,
                                    onLongClick = {
                                        movingFromSlot = null
                                        menuSlot = slot
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            } else {
                                val app = token?.let { appsByComponent[it] }
                                FavoriteSlotTile(
                                    app = app,
                                    useOemIcons = useOemIcons,
                                    onClick = {
                                        if (app != null) onLaunchApp(app.componentName)
                                        else onPickFavoriteSlot(slot)
                                    },
                                    onLongClick = {
                                        if (app != null) {
                                            movingFromSlot = null
                                            menuSlot = slot
                                        } else {
                                            onPickFavoriteSlot(slot)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeMoveSource = movingFromSlot
    val selectedSlot = menuSlot

    when {
        activeMoveSource != null -> {
            val sourceToken = favoriteSlots[activeMoveSource]
            val sourceLabel = when (sourceToken) {
                LauncherSettings.NATIVE_MUSIC_TOKEN -> "Música"
                LauncherSettings.NATIVE_GPS_TOKEN -> "GPS"
                else -> sourceToken?.let { appsByComponent[it]?.label } ?: "Atalho"
            }
            MoveFavoriteSlotSheet(
                title = "Mover \"$sourceLabel\"",
                fromSlot = activeMoveSource,
                favoriteSlots = favoriteSlots,
                appsByComponent = appsByComponent,
                useOemIcons = useOemIcons,
                onSelectTarget = { targetSlot ->
                    movingFromSlot = null
                    menuSlot = null
                    if (targetSlot != activeMoveSource) {
                        onMoveFavoriteSlot(activeMoveSource, targetSlot)
                    }
                },
                onDismiss = {
                    movingFromSlot = null
                    menuSlot = null
                }
            )
        }
        selectedSlot != null -> {
            val selectedToken = favoriteSlots[selectedSlot]
            val isNativeMusic = selectedToken == LauncherSettings.NATIVE_MUSIC_TOKEN
            val isNativeGps = selectedToken == LauncherSettings.NATIVE_GPS_TOKEN
            if (isNativeMusic || isNativeGps) {
                val fixedTitle = if (isNativeGps) "GPS" else "Música"
                val fixedDesc = if (isNativeGps) {
                    "O atalho nativo de GPS é fixo nos favoritos enquanto o GPS Nativo estiver ativado. Toque em \"Mover posição\" para escolher outra posição."
                } else {
                    "O atalho nativo de música é fixo nos favoritos. Toque em \"Mover posição\" para escolher outra posição."
                }
                OemBottomSheetPanel(
                    title = fixedTitle,
                    onDismiss = { menuSlot = null },
                    footer = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                onClick = { movingFromSlot = selectedSlot },
                                shape = RoundedCornerShape(14.dp),
                                color = theme.accent
                            ) {
                                Text(
                                    text = "Mover posição",
                                    color = theme.onAccent,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                ) {
                    Text(
                        text = fixedDesc,
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = (15 * theme.scaleFactor).sp
                    )
                }
            } else {
                val currentApp = selectedToken?.let { appsByComponent[it] }
                OemBottomSheetPanel(
                    title = currentApp?.label ?: "Atalho",
                    onDismiss = { menuSlot = null },
                    footer = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    menuSlot = null
                                    onRemoveFavoriteSlot(selectedSlot)
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.critical.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = "Apagar",
                                    color = palette.critical,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                onClick = { movingFromSlot = selectedSlot },
                                shape = RoundedCornerShape(14.dp),
                                color = theme.accent
                            ) {
                                Text(
                                    text = "Mover",
                                    color = theme.onAccent,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                ) {
                    Text(
                        text = "Escolha \"Mover\" para mudar de posição ou \"Apagar\" para remover apenas dos favoritos (o app não será desinstalado).",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = (15 * theme.scaleFactor).sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MoveFavoriteSlotSheet(
    title: String,
    fromSlot: Int,
    favoriteSlots: Map<Int, String>,
    appsByComponent: Map<String, AppInfo>,
    useOemIcons: Boolean,
    onSelectTarget: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemBottomSheetPanel(
        title = title,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar", color = palette.textSecondary, fontFamily = theme.uiFont)
                }
            }
        }
    ) {
        Text(
            text = "Selecione a nova posição na grade de favoritos (slots 1 a 7).",
            color = palette.textSecondary,
            fontFamily = theme.uiFont,
            fontSize = (14 * theme.scaleFactor).sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (row in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (col in 0 until 4) {
                        val slot = row * 4 + col
                        if (slot == 7) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(82.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surface.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Apps,
                                        contentDescription = null,
                                        tint = palette.textTertiary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Gaveta",
                                        color = palette.textTertiary,
                                        fontFamily = theme.uiFont,
                                        fontSize = (12 * theme.scaleFactor).coerceAtMost(14f).sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            val isOrigin = slot == fromSlot
                            val token = favoriteSlots[slot]
                            val isMusic = token == LauncherSettings.NATIVE_MUSIC_TOKEN
                            val isGps = token == LauncherSettings.NATIVE_GPS_TOKEN
                            val app = if (!isMusic && !isGps) token?.let { appsByComponent[it] } else null
                            val slotLabel = when {
                                isMusic -> "Música"
                                isGps -> "GPS"
                                app != null -> app.label
                                else -> "Vazio"
                            }

                            Surface(
                                onClick = { onSelectTarget(slot) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(82.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isOrigin) theme.accentSoft else palette.surface,
                                border = BorderStroke(
                                    width = if (isOrigin) 2.dp else 1.dp,
                                    color = if (isOrigin) theme.accent else palette.border
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    when {
                                        isMusic -> NativeMusicIcon(useOemIcons = useOemIcons, size = 28.dp)
                                        isGps -> Icon(
                                            imageVector = Icons.Outlined.Navigation,
                                            contentDescription = "GPS",
                                            tint = theme.accent,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        app != null -> OemAppIcon(app = app, useOemIcons = useOemIcons, size = 28.dp)
                                        else -> Text(
                                            text = "${slot + 1}",
                                            color = palette.textTertiary,
                                            fontFamily = theme.numericFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isOrigin) "$slotLabel (atual)" else slotLabel,
                                        color = if (isOrigin) theme.accent else palette.textPrimary,
                                        fontFamily = theme.uiFont,
                                        fontWeight = if (isOrigin) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = (11 * theme.scaleFactor).coerceAtMost(13f).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NativeMusicFavoriteTile(
    useOemIcons: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val shape = RoundedCornerShape(palette.cardCornerRadius)
    val musicRedTint = if (theme.isDark) Color(0xFF281216) else Color(0xFFFDECEC)
    val musicRedBorder = Color(0xFFDC2626).copy(alpha = if (theme.isDark) 0.55f else 0.42f)

    Surface(
        modifier = modifier
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = shape,
        color = musicRedTint,
        border = BorderStroke(1.2.dp, musicRedBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            NativeMusicIcon(
                useOemIcons = useOemIcons,
                size = 64.dp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Música",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = (16 * theme.scaleFactor).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NativeGpsFavoriteTile(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val shape = RoundedCornerShape(palette.cardCornerRadius)
    val gpsBlue = Color(0xFF2563EB)
    val gpsBlueTint = if (theme.isDark) Color(0xFF101C32) else Color(0xFFEAF2FF)
    val gpsBlueBorder = gpsBlue.copy(alpha = if (theme.isDark) 0.55f else 0.42f)

    Surface(
        modifier = modifier
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = shape,
        color = gpsBlueTint,
        border = BorderStroke(1.2.dp, gpsBlueBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(gpsBlue.copy(alpha = if (theme.isDark) 0.28f else 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Navigation,
                    contentDescription = "GPS",
                    tint = if (theme.isDark) Color(0xFF60A5FA) else gpsBlue,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "GPS",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = (16 * theme.scaleFactor).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteSlotTile(
    app: AppInfo?,
    useOemIcons: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val shape = RoundedCornerShape(palette.cardCornerRadius)

    if (app == null) {
        val dashColor = palette.border
        Box(
            modifier = modifier
                .clip(shape)
                .drawBehind {
                    drawRoundRect(
                        color = dashColor,
                        cornerRadius = CornerRadius(
                            palette.cardCornerRadius.toPx(),
                            palette.cardCornerRadius.toPx()
                        ),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                        )
                    )
                }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Adicionar",
                    tint = palette.textTertiary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Adicionar",
                    color = palette.textTertiary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (16 * theme.scaleFactor).sp
                )
            }
        }
    } else {
        Surface(
            modifier = modifier
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            shape = shape,
            color = palette.surface,
            border = BorderStroke(palette.cardBorderWidth, palette.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                OemAppIcon(
                    app = app,
                    useOemIcons = useOemIcons,
                    size = 64.dp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = app.label,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (16 * theme.scaleFactor).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun DrawerFixedTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(palette.cardBorderWidth, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Apps,
                contentDescription = "Gaveta de Apps",
                tint = palette.textSecondary,
                modifier = Modifier.size(58.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Gaveta de Apps",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = (16 * theme.scaleFactor).sp,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}
