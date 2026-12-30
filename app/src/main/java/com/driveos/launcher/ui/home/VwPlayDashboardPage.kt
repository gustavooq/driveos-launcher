package com.driveos.launcher.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.driveos.core.telemetry.HomeThemeData
import com.driveos.core.ui.components.DefaultMediaCoverArtwork
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.R
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.data.model.NavigationState
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VwTopTab(val label: String) {
    SINCE_START("Desde ligado"),
    LONG_TERM("Longo prazo"),
    MUSIC("Música")
}

/**
 * Lightweight 100% Compose/Vector Volkswagen (VW Play) inspired Home theme (PRO).
 * Zero heavy bitmaps or real-time blur — renders smoothly even on 800x480 / 2GB head units.
 */
@Composable
fun VwPlayDashboardPage(
    settings: LauncherSettings,
    homeThemeData: HomeThemeData,
    navigationState: NavigationState,
    mediaState: MediaState,
    isMediaMuted: Boolean,
    nativeGpsEnabled: Boolean,
    isMapSurfaceActive: Boolean,
    nativeMapContent: (@Composable (isActive: Boolean, onCycleCardMode: () -> Unit, onExpandFullscreen: () -> Unit) -> Unit)?,
    onOpenMapClick: () -> Unit,
    onOpenNativeGps: () -> Unit,
    onVolumeUp: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeDown: () -> Unit,
    onOpenDrawer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val isDark = theme.isDark
    val vwScale = settings.vwPlayFontScale.factor
    val vwFont = FontFamily.SansSerif
    val obd = homeThemeData.obdTelemetry
    val vehicle = homeThemeData.vehicleProfile

    var activeTab by rememberSaveable { mutableStateOf(VwTopTab.SINCE_START) }
    // 0 = Vehicle Photo, 1 = Digital Speedometer, 2 = Native GPS card (if enabled)
    var stageCycle by rememberSaveable { mutableIntStateOf(0) }

    // Live clock formatted per user preference
    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(settings.clockFormat) {
        val pattern = if (settings.clockFormat == ClockFormat.H12) "hh:mm a" else "HH:mm"
        val fmt = SimpleDateFormat(pattern, Locale.getDefault())
        while (true) {
            clockText = fmt.format(Date())
            delay(10_000L)
        }
    }

    val primaryText = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xD4D8E6F8) else Color(0xFF475569)
    val vwCyan = if (isDark) Color(0xFF22D3EE) else Color(0xFF0284C7)
    val dividerColor = if (isDark) Color(0x2EFFFFFF) else Color(0x1F0F172A)
    val dockBg = if (isDark) Color(0x52122645) else Color(0x94FFFFFF)
    val miniCardBg = if (isDark) Color(0x59091830) else Color(0xB8FFFFFF)

    val bgBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(Color(0xFF061329), Color(0xFF0B254B), Color(0xFF123F7A))
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Color(0xFFF1F6FC), Color(0xFFE1EDF9), Color(0xFFD3E4F6))
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .drawBehind {
                // Bright VW Play cobalt floor glow behind the vehicle (matches OEM Amarok screen)
                val center = Offset(size.width * 0.56f, size.height * 0.62f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isDark) {
                            listOf(Color(0x9E2172D4), Color(0x47134A8E), Color.Transparent)
                        } else {
                            listOf(Color(0x4538BDF8), Color.Transparent)
                        },
                        center = center,
                        radius = size.maxDimension * 0.48f
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = center
                )
            }
    ) {
        val isCompact = maxWidth < 860.dp || maxHeight < 500.dp
        val dockWidth = if (isCompact) 72.dp else 86.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left floating VW Play vertical dock (large crisp white icons like OEM VW Play)
            Column(
                modifier = Modifier
                    .padding(start = 10.dp, top = 12.dp, bottom = 12.dp)
                    .width(dockWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .background(dockBg)
                    .padding(vertical = if (isCompact) 14.dp else 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                val dockIconSize = if (isCompact) 30.dp else 36.dp
                VwDockButton(
                    icon = Icons.Outlined.Navigation,
                    contentDescription = "GPS",
                    tint = primaryText,
                    iconSize = dockIconSize,
                    onClick = { if (nativeGpsEnabled) onOpenNativeGps() else onOpenMapClick() }
                )
                VwDockButton(
                    icon = Icons.Outlined.AddCircleOutline,
                    contentDescription = "Aumentar volume",
                    tint = primaryText,
                    iconSize = dockIconSize,
                    onClick = onVolumeUp
                )
                VwDockButton(
                    icon = if (isMediaMuted) {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    contentDescription = "Silenciar áudio",
                    tint = if (isMediaMuted) Color(0xFFF87171) else primaryText,
                    iconSize = dockIconSize,
                    onClick = onToggleMute
                )
                VwDockButton(
                    icon = Icons.Outlined.RemoveCircleOutline,
                    contentDescription = "Diminuir volume",
                    tint = primaryText,
                    iconSize = dockIconSize,
                    onClick = onVolumeDown
                )
                VwDockButton(
                    icon = Icons.Rounded.Apps,
                    contentDescription = "Gaveta de Apps",
                    tint = primaryText,
                    iconSize = dockIconSize,
                    onClick = onOpenDrawer
                )
            }

            // Main VW content area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(
                        start = if (isCompact) 16.dp else 24.dp,
                        end = if (isCompact) 18.dp else 28.dp,
                        top = if (isCompact) 10.dp else 14.dp,
                        bottom = if (isCompact) 10.dp else 16.dp
                    )
            ) {
                // Top bar: compact mini-player left | VW center tabs | OBD badge + clock right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Discreet mini-player
                    Surface(
                        onClick = { activeTab = VwTopTab.MUSIC },
                        shape = RoundedCornerShape(12.dp),
                        color = miniCardBg,
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.widthIn(max = if (isCompact) 190.dp else 245.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(vwCyan.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                val artBmp = mediaState.albumArt
                                if (artBmp != null) {
                                    Image(
                                        bitmap = artBmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.MusicNote,
                                        contentDescription = null,
                                        tint = vwCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mediaState.title.ifBlank { "Música" },
                                    color = primaryText,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = mediaState.artist.ifBlank { "Toque para abrir" },
                                    color = secondaryText,
                                    fontFamily = theme.uiFont,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onTogglePlayPause,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onNext,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Próxima",
                                    tint = primaryText,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // Center VW tabs with full-width thin baseline + bright cyan active bar
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VwTopTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                val tabWidth = if (isCompact) 118.dp else 146.dp
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(tabWidth)
                                        .clickable { activeTab = tab }
                                        .padding(top = 2.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        color = if (selected) primaryText else secondaryText,
                                        fontFamily = vwFont,
                                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                        fontSize = ((if (isCompact) 16f else 18.5f) * vwScale).sp,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (selected) 3.dp else 1.dp)
                                            .background(if (selected) vwCyan else dividerColor)
                                    )
                                }
                            }
                        }
                    }

                    // Right status: OBD dot + Clock
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (obd.isConnected) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0x2410B981),
                                border = BorderStroke(1.dp, Color(0x5910B981))
                            ) {
                                Text(
                                    text = "● OBD",
                                    color = Color(0xFF34D399),
                                    fontFamily = vwFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = clockText,
                            color = primaryText,
                            fontFamily = vwFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = ((if (isCompact) 15f else 17f) * vwScale).sp
                        )
                    }
                }

                // Center Stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (activeTab == VwTopTab.MUSIC) {
                        VwMusicStage(
                            mediaState = mediaState,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            vwCyan = vwCyan,
                            dividerColor = dividerColor,
                            isCompact = isCompact,
                            onPrevious = onPrevious,
                            onTogglePlayPause = onTogglePlayPause,
                            onNext = onNext,
                            onOpenMusicApp = onOpenMusicApp
                        )
                    } else {
                        val effectiveCycle = if (!nativeGpsEnabled && stageCycle == 2) 0 else stageCycle
                        if (effectiveCycle == 2 && nativeMapContent != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 8.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            ) {
                                nativeMapContent(
                                    isMapSurfaceActive,
                                    { stageCycle = 0 },
                                    onOpenNativeGps
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = if (isCompact) 8.dp else 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Left: Alcance (faithful OEM VW Play proportions & light/regular typography)
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .padding(start = if (isCompact) 10.dp else 28.dp)
                                        .widthIn(min = if (isCompact) 165.dp else 215.dp)
                                ) {
                                    Text(
                                        text = "Alcance",
                                        color = secondaryText,
                                        fontFamily = vwFont,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = ((if (isCompact) 18f else 22f) * vwScale).sp
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocalGasStation,
                                            contentDescription = null,
                                            tint = primaryText.copy(alpha = 0.92f),
                                            modifier = Modifier.size(if (isCompact) 30.dp else 36.dp)
                                        )
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(
                                                text = obd.estimatedRangeKm?.toString() ?: "--",
                                                color = primaryText,
                                                fontFamily = vwFont,
                                                fontWeight = FontWeight.Normal,
                                                fontSize = ((if (isCompact) 36f else 44f) * vwScale).sp,
                                                lineHeight = ((if (isCompact) 38f else 46f) * vwScale).sp,
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "km",
                                                color = secondaryText,
                                                fontFamily = vwFont,
                                                fontWeight = FontWeight.Normal,
                                                fontSize = ((if (isCompact) 17f else 21f) * vwScale).sp,
                                                modifier = Modifier.padding(bottom = 5.dp)
                                            )
                                        }
                                    }
                                    if (obd.fuelLiters != null) {
                                        val litersTxt = String.format(Locale.US, "%.1f L", obd.fuelLiters)
                                            .replace('.', ',')
                                        val pctTxt = obd.fuelLevelPct?.let { " ($it%)" } ?: ""
                                        Text(
                                            text = "Tanque: $litersTxt$pctTxt",
                                            color = secondaryText.copy(alpha = 0.82f),
                                            fontFamily = vwFont,
                                            fontWeight = FontWeight.Normal,
                                            fontSize = (13.5f * vwScale).sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Right: Vehicle Photo OR Digital Speedometer (tap to cycle)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable {
                                            val maxStates = if (nativeGpsEnabled) 3 else 2
                                            stageCycle = (stageCycle + 1) % maxStates
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (effectiveCycle == 1) {
                                        val liveSpeed = obd.speedKmh
                                            ?: (navigationState as? NavigationState.Idle)?.speedKmh
                                            ?: homeThemeData.gpsTelemetry.currentSpeedKmh
                                        val speedSp = ((if (isCompact) 66f else 84f) * vwScale).coerceIn(52f, 102f)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "$liveSpeed",
                                                color = primaryText,
                                                fontFamily = theme.numericFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = speedSp.sp,
                                                lineHeight = (speedSp * 1.04f).sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "km/h",
                                                color = vwCyan,
                                                fontFamily = theme.uiFont,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = (17f * vwScale).sp,
                                                maxLines = 1
                                            )
                                        }
                                    } else {
                                        val customFile = vehicle.vehicleImagePath
                                            ?.takeIf { it.isNotBlank() }
                                            ?.let { File(it) }
                                            ?.takeIf { it.exists() }
                                        when {
                                            customFile != null -> AsyncImage(
                                                model = customFile,
                                                contentDescription = vehicle.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.88f)
                                                    .fillMaxHeight(0.82f)
                                            )
                                            !vehicle.hideDefaultVehicleImage -> Image(
                                                painter = painterResource(id = R.drawable.default_vehicle),
                                                contentDescription = vehicle.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.88f)
                                                    .fillMaxHeight(0.82f)
                                            )
                                            else -> Text(
                                                text = vehicle.name,
                                                color = primaryText,
                                                fontFamily = theme.displayFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 28.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom 4-column VW telemetry bar — seamless blend without harsh divider, white icons & clean OEM typography
                Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 8.dp))

                val isLongTerm = activeTab == VwTopTab.LONG_TERM
                val distKm = if (isLongTerm) obd.longTermDistanceKm else obd.tripDistanceKm
                val elapsedSec = if (isLongTerm) obd.longTermElapsedSeconds else obd.tripElapsedSeconds
                val avgFuel = if (isLongTerm) obd.longTermAverageFuelKmL else obd.averageFuelKmL
                val avgSpeed = if (isLongTerm) obd.longTermAverageSpeedKmh else obd.tripAverageSpeedKmh
                val bottomIconTint = primaryText.copy(alpha = 0.88f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VwBottomMetricCell(
                        icon = Icons.Outlined.Route,
                        value = formatVwDecimal(distKm, if (distKm >= 100.0) 0 else 1),
                        unit = "km",
                        label = "Distância",
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        iconTint = bottomIconTint,
                        isCompact = isCompact,
                        fontScale = vwScale,
                        modifier = Modifier.weight(1f)
                    )
                    VwBottomMetricCell(
                        icon = Icons.Outlined.Schedule,
                        value = formatVwHoursMinutes(elapsedSec),
                        unit = "h",
                        label = "Tempo",
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        iconTint = bottomIconTint,
                        isCompact = isCompact,
                        fontScale = vwScale,
                        modifier = Modifier.weight(1f)
                    )
                    VwBottomMetricCell(
                        icon = Icons.Outlined.LocalGasStation,
                        value = avgFuel?.let { formatVwDecimal(it, 1) } ?: "--",
                        unit = "km/l",
                        label = "Consumo",
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        iconTint = bottomIconTint,
                        isCompact = isCompact,
                        fontScale = vwScale,
                        modifier = Modifier.weight(1f)
                    )
                    VwBottomMetricCell(
                        icon = Icons.Outlined.Speed,
                        value = "${avgSpeed.toInt()}",
                        unit = "km/h",
                        label = "Velocidade média",
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        iconTint = bottomIconTint,
                        isCompact = isCompact,
                        fontScale = vwScale,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VwDockButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: androidx.compose.ui.unit.Dp = 34.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun VwBottomMetricCell(
    icon: ImageVector,
    value: String,
    unit: String,
    label: String,
    primaryText: Color,
    secondaryText: Color,
    iconTint: Color,
    isCompact: Boolean,
    fontScale: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    val vwFont = FontFamily.SansSerif
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(if (isCompact) 22.dp else 26.dp)
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    color = primaryText,
                    fontFamily = vwFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = ((if (isCompact) 22f else 27f) * fontScale).sp,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unit,
                    color = secondaryText,
                    fontFamily = vwFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = ((if (isCompact) 14f else 17f) * fontScale).sp,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
        Text(
            text = label,
            color = secondaryText,
            fontFamily = vwFont,
            fontWeight = FontWeight.Normal,
            fontSize = ((if (isCompact) 14f else 16.5f) * fontScale).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VwMusicStage(
    mediaState: MediaState,
    primaryText: Color,
    secondaryText: Color,
    vwCyan: Color,
    dividerColor: Color,
    isCompact: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val coverSize = if (isCompact) 140.dp else 190.dp

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isCompact) 12.dp else 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 18.dp else 28.dp)
    ) {
        Box(
            modifier = Modifier
                .size(coverSize)
                .clip(RoundedCornerShape(20.dp))
                .background(vwCyan.copy(alpha = 0.2f))
                .clickable(onClick = onOpenMusicApp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = mediaState.albumArt
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = mediaState.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                DefaultMediaCoverArtwork(
                    accentOverride = vwCyan,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = (mediaState.sourceLabel ?: "PLAYER DE MÚSICA").uppercase(),
                color = vwCyan,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                letterSpacing = 0.9.sp
            )
            Text(
                text = mediaState.title.ifBlank { "Nenhuma música tocando" },
                color = primaryText,
                fontFamily = theme.displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = if (isCompact) 22.sp else 28.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mediaState.artist.ifBlank { "Toque em Play ou abra o player" },
                color = secondaryText,
                fontFamily = theme.uiFont,
                fontSize = if (isCompact) 14.sp else 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    onClick = onPrevious,
                    shape = CircleShape,
                    color = primaryText.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, dividerColor),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = primaryText)
                    }
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = vwCyan,
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color(0xFF061326),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Surface(
                    onClick = onNext,
                    shape = CircleShape,
                    color = primaryText.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, dividerColor),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima", tint = primaryText)
                    }
                }
                Surface(
                    onClick = onOpenMusicApp,
                    shape = RoundedCornerShape(12.dp),
                    color = primaryText.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, dividerColor)
                ) {
                    Text(
                        text = "Abrir Player",
                        color = primaryText,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

private fun formatVwDecimal(v: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", v).replace('.', ',')

private fun formatVwHoursMinutes(totalSeconds: Double): String {
    val sec = totalSeconds.toLong().coerceAtLeast(0L)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return String.format(Locale.US, "%d:%02d", h, m)
}
