package com.driveos.launcher.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.driveos.core.telemetry.HomeThemeData
import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.telemetry.ObdHomeTelemetry
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.R
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.BmwAccentPreset
import com.driveos.launcher.data.model.BmwClockCardMode
import com.driveos.launcher.data.model.BmwVehicleMetric
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.data.model.NavigationState
import com.driveos.launcher.data.weather.OpenMeteoWeatherClient
import com.driveos.launcher.data.weather.WeatherSnapshot
import com.driveos.launcher.ui.components.OemAppIcon
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class BmwPalette(
    val accent: Color,
    val accentBright: Color,
    val glow: Color,
    val border: Color,
    val cardBg: Color,
    val dockBg: Color,
    val primaryText: Color,
    val secondaryText: Color
)

/**
 * Lightweight 100% Compose/Vector BMW iDrive inspired Home theme (PRO):
 * - 3 columns: Navigation | Clock+(Weather/OBD/Minimal) + My Vehicle (3 configurable OBD slots) | Now Playing
 * - Floating glass bottom dock with user Favorites + Music + GPS + Apps + Settings
 */
@Composable
fun BmwIdriveDashboardPage(
    settings: LauncherSettings,
    homeThemeData: HomeThemeData,
    navigationState: NavigationState,
    mediaState: MediaState,
    installedApps: List<AppInfo>,
    latestLocation: LocationSnapshot,
    nativeGpsEnabled: Boolean,
    isMapSurfaceActive: Boolean,
    nativeMapContent: (@Composable (isActive: Boolean, onCycleCardMode: () -> Unit, onExpandFullscreen: () -> Unit) -> Unit)?,
    onHomeClick: () -> Unit,
    onWorkClick: () -> Unit,
    onOpenMapClick: () -> Unit,
    onOpenNativeGps: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onOpenNativeMusic: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val isDark = theme.isDark
    val obd = homeThemeData.obdTelemetry
    val vehicle = homeThemeData.vehicleProfile

    val bmw = remember(settings.bmwAccentPreset, isDark) {
        val (accent, bright, glow, border) = when (settings.bmwAccentPreset) {
            BmwAccentPreset.AMBER -> listOf(
                Color(0xFFD97706),
                Color(0xFFFBBF24),
                Color(0x52F59E0B),
                Color(0x4AFBBF24)
            )
            BmwAccentPreset.M_SPORT -> listOf(
                Color(0xFFE11D48),
                Color(0xFF38BDF8),
                Color(0x52E11D48),
                Color(0x52F43F5E)
            )
            BmwAccentPreset.BLUE -> listOf(
                Color(0xFF2563EB),
                Color(0xFF38BDF8),
                Color(0x5C2563EB),
                Color(0x4238BDF8)
            )
        }
        BmwPalette(
            accent = accent,
            accentBright = bright,
            glow = glow,
            border = if (isDark) border else accent.copy(alpha = 0.28f),
            cardBg = if (isDark) Color(0xC80A1428) else Color(0xE8FFFFFF),
            dockBg = if (isDark) Color(0xDF081020) else Color(0xF2FFFFFF),
            primaryText = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
            secondaryText = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
        )
    }

    // Live clock & date
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(settings.clockFormat) {
        val timeFmt = SimpleDateFormat(
            if (settings.clockFormat == ClockFormat.H12) "hh:mm" else "HH:mm",
            Locale.getDefault()
        )
        val dateFmt = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("pt", "BR"))
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            dateText = dateFmt.format(now).replaceFirstChar { it.uppercase() }
            delay(10_000L)
        }
    }

    // Optional keyless weather fetch (only when Clock card is set to WEATHER and GPS has fix)
    var weather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    LaunchedEffect(settings.bmwClockCardMode, latestLocation.hasFix, latestLocation.latitude, latestLocation.longitude) {
        if (settings.bmwClockCardMode == BmwClockCardMode.WEATHER && latestLocation.hasFix) {
            weather = OpenMeteoWeatherClient.fetchWeather(latestLocation.latitude, latestLocation.longitude)
        }
    }

    val bgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(listOf(Color(0xFF030711), Color(0xFF061024), Color(0xFF040914)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFF1F5F9), Color(0xFFE2EBF7), Color(0xFFEEF2F7)))
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .drawBehind {
                val c1 = Offset(size.width * 0.50f, size.height * 0.58f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bmw.glow, Color.Transparent),
                        center = c1,
                        radius = size.maxDimension * 0.42f
                    ),
                    radius = size.maxDimension * 0.42f,
                    center = c1
                )
            }
    ) {
        val isCompact = maxWidth < 860.dp || maxHeight < 500.dp
        val gap = if (isCompact) 8.dp else 12.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isCompact) 10.dp else 16.dp,
                    vertical = if (isCompact) 6.dp else 10.dp
                ),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            // Top subtle status header with M-stripes + OBD badge + time
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.width(4.dp).height(11.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF38BDF8)))
                        Box(Modifier.width(4.dp).height(11.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF1D4ED8)))
                        Box(Modifier.width(4.dp).height(11.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFE11D48)))
                    }
                    Text(
                        text = "DRIVEOS • iDRIVE",
                        color = bmw.secondaryText,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.1.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (obd.isConnected) {
                        Text(
                            text = "● OBD",
                            color = Color(0xFF34D399),
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    }
                    Text(
                        text = timeText,
                        color = bmw.primaryText,
                        fontFamily = theme.numericFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    )
                }
            }

            // 3 Main Columns
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                // COLUMN 1: NAVEGAÇÃO
                Surface(
                    shape = RoundedCornerShape(if (isCompact) 14.dp else 18.dp),
                    color = bmw.cardBg,
                    border = BorderStroke(1.dp, bmw.border),
                    modifier = Modifier
                        .weight(1.04f)
                        .fillMaxHeight()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (nativeGpsEnabled) onOpenNativeGps() else onOpenMapClick() }
                                .padding(horizontal = 12.dp, vertical = if (isCompact) 8.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isCompact) 28.dp else 34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bmw.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Navigation,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Navegação",
                                        color = bmw.primaryText,
                                        fontFamily = theme.uiFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (isCompact) 13.sp else 15.sp,
                                        maxLines = 1
                                    )
                                    val sub = when (navigationState) {
                                        is NavigationState.Active -> navigationState.streetName.ifBlank { "Em rota" }
                                        is NavigationState.Idle -> if (nativeGpsEnabled) "GPS Nativo ativo" else "Toque para abrir mapa"
                                    }
                                    Text(
                                        text = sub,
                                        color = bmw.accentBright,
                                        fontFamily = theme.uiFont,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = bmw.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (nativeGpsEnabled && nativeMapContent != null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                nativeMapContent(
                                    isMapSurfaceActive,
                                    onOpenNativeGps,
                                    onOpenNativeGps
                                )
                            }
                        } else {
                            // Clean fallback when Native GPS is disabled: live speed + Casa/Trabalho shortcuts
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val speed = obd.speedKmh
                                    ?: (navigationState as? NavigationState.Idle)?.speedKmh
                                    ?: 0
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$speed",
                                        color = bmw.primaryText,
                                        fontFamily = theme.numericFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (isCompact) 48.sp else 62.sp,
                                        lineHeight = if (isCompact) 50.sp else 64.sp
                                    )
                                    Text(
                                        text = "km/h",
                                        color = bmw.accentBright,
                                        fontFamily = theme.uiFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BmwNavQuickChip(
                                        icon = Icons.Outlined.Home,
                                        label = "Casa",
                                        bmw = bmw,
                                        onClick = onHomeClick,
                                        modifier = Modifier.weight(1f)
                                    )
                                    BmwNavQuickChip(
                                        icon = Icons.Outlined.WorkOutline,
                                        label = "Trabalho",
                                        bmw = bmw,
                                        onClick = onWorkClick,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // COLUMN 2: CLOCK + (WEATHER/OBD/MINIMAL) & MY VEHICLE (3 CONFIGURABLE SLOTS)
                Column(
                    modifier = Modifier
                        .weight(1.16f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    // Top Center Card: Clock + Configurable info
                    Surface(
                        shape = RoundedCornerShape(if (isCompact) 14.dp else 18.dp),
                        color = bmw.cardBg,
                        border = BorderStroke(1.dp, bmw.border),
                        modifier = Modifier
                            .weight(0.92f)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (isCompact) 12.dp else 16.dp, vertical = if (isCompact) 10.dp else 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column {
                                    Text(
                                        text = timeText,
                                        color = bmw.primaryText,
                                        fontFamily = theme.numericFont,
                                        fontWeight = FontWeight.Light,
                                        fontSize = if (isCompact) 38.sp else 48.sp,
                                        lineHeight = if (isCompact) 40.sp else 50.sp
                                    )
                                    Text(
                                        text = dateText,
                                        color = bmw.secondaryText,
                                        fontFamily = theme.uiFont,
                                        fontSize = if (isCompact) 11.sp else 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(60.dp)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(Brush.horizontalGradient(listOf(bmw.accentBright, Color.Transparent)))
                                    )
                                }

                                when (settings.bmwClockCardMode) {
                                    BmwClockCardMode.WEATHER -> {
                                        val w = weather
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = if (w != null) "${w.conditionSymbol} ${w.temperatureC}°C" else "⛅ --°C",
                                                color = bmw.primaryText,
                                                fontFamily = theme.numericFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = if (isCompact) 20.sp else 26.sp
                                            )
                                            Text(
                                                text = w?.conditionLabel ?: "Aguardando GPS",
                                                color = bmw.primaryText,
                                                fontFamily = theme.uiFont,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 11.5.sp
                                            )
                                            if (w != null) {
                                                Text(
                                                    text = "Sensação ${w.apparentTempC}°",
                                                    color = bmw.secondaryText,
                                                    fontFamily = theme.uiFont,
                                                    fontSize = 10.5.sp
                                                )
                                            }
                                        }
                                    }

                                    BmwClockCardMode.OBD_SPEED -> {
                                        val spd = obd.speedKmh
                                            ?: (navigationState as? NavigationState.Idle)?.speedKmh
                                            ?: 0
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "$spd km/h",
                                                color = bmw.accentBright,
                                                fontFamily = theme.numericFont,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = if (isCompact) 22.sp else 28.sp
                                            )
                                            val consTxt = obd.instantFuelKmL?.let {
                                                String.format(Locale.US, "%.1f km/L", it).replace('.', ',')
                                            } ?: "-- km/L"
                                            Text(
                                                text = "Consumo: $consTxt",
                                                color = bmw.primaryText,
                                                fontFamily = theme.uiFont,
                                                fontSize = 11.5.sp
                                            )
                                            Text(
                                                text = obd.rpm?.let { "$it rpm" } ?: "OBD-II",
                                                color = bmw.secondaryText,
                                                fontFamily = theme.numericFont,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }

                                    BmwClockCardMode.CLOCK_ONLY -> Unit
                                }
                            }

                            if (settings.bmwClockCardMode == BmwClockCardMode.WEATHER) {
                                val forecast = weather?.forecast.orEmpty()
                                if (forecast.isNotEmpty()) {
                                    HorizontalDivider(thickness = 0.7.dp, color = bmw.border.copy(alpha = 0.5f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        forecast.forEach { day ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(day.conditionSymbol, fontSize = 14.sp)
                                                Column {
                                                    Text(
                                                        text = day.dayLabel,
                                                        color = bmw.primaryText,
                                                        fontFamily = theme.uiFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 11.sp
                                                    )
                                                    Text(
                                                        text = "${day.maxTempC}° / ${day.minTempC}°",
                                                        color = bmw.secondaryText,
                                                        fontFamily = theme.numericFont,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Center Card: My Vehicle + 3 Configurable OBD-II Slots
                    Surface(
                        shape = RoundedCornerShape(if (isCompact) 14.dp else 18.dp),
                        color = bmw.cardBg,
                        border = BorderStroke(1.dp, bmw.border),
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (isCompact) 12.dp else 14.dp, vertical = if (isCompact) 8.dp else 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Meu Veículo",
                                        color = bmw.primaryText,
                                        fontFamily = theme.uiFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (isCompact) 13.sp else 14.5.sp
                                    )
                                    Text(
                                        text = "${vehicle.name} • ${String.format(Locale.US, "%.1fL", vehicle.displacementLiters).replace('.', ',')}",
                                        color = bmw.secondaryText,
                                        fontFamily = theme.uiFont,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = bmw.secondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                val customFile = vehicle.vehicleImagePath
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { File(it) }
                                    ?.takeIf { it.exists() }
                                when {
                                    customFile != null -> AsyncImage(
                                        model = customFile,
                                        contentDescription = vehicle.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(0.92f)
                                    )
                                    !vehicle.hideDefaultVehicleImage -> Image(
                                        painter = painterResource(id = R.drawable.default_vehicle),
                                        contentDescription = vehicle.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(0.92f)
                                    )
                                    else -> Text(
                                        text = vehicle.name,
                                        color = bmw.primaryText,
                                        fontFamily = theme.displayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 0.7.dp, color = bmw.border.copy(alpha = 0.55f))
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    settings.bmwVehicleSlot1,
                                    settings.bmwVehicleSlot2,
                                    settings.bmwVehicleSlot3
                                ).forEach { metric ->
                                    BmwVehicleMetricCell(
                                        metric = metric,
                                        obd = obd,
                                        bmw = bmw,
                                        isCompact = isCompact,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // COLUMN 3: TOCANDO AGORA
                Surface(
                    shape = RoundedCornerShape(if (isCompact) 14.dp else 18.dp),
                    color = bmw.cardBg,
                    border = BorderStroke(1.dp, bmw.border),
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isCompact) 10.dp else 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenMusicApp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tocando agora",
                                color = bmw.primaryText,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isCompact) 13.sp else 14.5.sp
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = bmw.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenMusicApp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCompact) 62.dp else 78.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(bmw.accent.copy(alpha = 0.25f)),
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
                                    Icon(
                                        imageVector = Icons.Outlined.MusicNote,
                                        contentDescription = null,
                                        tint = bmw.accentBright,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mediaState.title.ifBlank { "Música" },
                                    color = bmw.primaryText,
                                    fontFamily = theme.displayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompact) 15.sp else 17.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = mediaState.artist.ifBlank { "Toque para escolher" },
                                    color = bmw.secondaryText,
                                    fontFamily = theme.uiFont,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Glowing center Play/Pause + Prev/Next
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onPrevious),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Anterior",
                                    tint = bmw.primaryText,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(if (isCompact) 54.dp else 64.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(listOf(bmw.accentBright, bmw.accent))
                                    )
                                    .clickable(onClick = onTogglePlayPause),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onNext),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Próxima",
                                    tint = bmw.primaryText,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onOpenMusicApp,
                            shape = RoundedCornerShape(10.dp),
                            color = bmw.primaryText.copy(alpha = 0.07f),
                            border = BorderStroke(1.dp, bmw.border.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = mediaState.sourceLabel ?: "Abrir Player",
                                color = bmw.secondaryText,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // FLOATING GLASS BOTTOM DOCK (Favorites + Apps + Settings)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(if (isCompact) 20.dp else 26.dp),
                    color = bmw.dockBg,
                    border = BorderStroke(1.dp, bmw.border)
                ) {
                    val appMap = remember(installedApps) { installedApps.associateBy { it.componentName } }
                    val favoriteEntries = remember(settings.favoriteApps) {
                        settings.favoriteApps.entries.sortedBy { it.key }.take(5)
                    }
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = if (isCompact) 14.dp else 22.dp, vertical = if (isCompact) 5.dp else 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        favoriteEntries.forEach { (_, token) ->
                            when (token) {
                                LauncherSettings.NATIVE_MUSIC_TOKEN -> BmwDockItem(
                                    label = "Música",
                                    isCompact = isCompact,
                                    bmw = bmw,
                                    onClick = onOpenNativeMusic
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(bmw.accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                LauncherSettings.NATIVE_GPS_TOKEN -> BmwDockItem(
                                    label = "GPS",
                                    isCompact = isCompact,
                                    bmw = bmw,
                                    onClick = onOpenNativeGps
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFF0F766E)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Navigation, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                else -> {
                                    val app = appMap[token]
                                    if (app != null) {
                                        BmwDockItem(
                                            label = app.label,
                                            isCompact = isCompact,
                                            bmw = bmw,
                                            onClick = { onLaunchApp(app.componentName) }
                                        ) {
                                            OemAppIcon(
                                                app = app,
                                                useOemIcons = settings.useOemIcons,
                                                size = if (isCompact) 32.dp else 38.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        BmwDockItem(
                            label = "Apps",
                            isCompact = isCompact,
                            bmw = bmw,
                            onClick = onOpenDrawer
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF334155)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Apps, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }

                        BmwDockItem(
                            label = "Ajustes",
                            isCompact = isCompact,
                            bmw = bmw,
                            onClick = onOpenSettings
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF1E293B)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Settings, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BmwNavQuickChip(
    icon: ImageVector,
    label: String,
    bmw: BmwPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bmw.primaryText.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, bmw.border.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = bmw.accentBright, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = bmw.primaryText,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BmwVehicleMetricCell(
    metric: BmwVehicleMetric,
    obd: ObdHomeTelemetry,
    bmw: BmwPalette,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val (icon, label, value, valueColor) = when (metric) {
        BmwVehicleMetric.RANGE -> Quad(
            Icons.Outlined.LocalGasStation,
            "Autonomia",
            obd.estimatedRangeKm?.let { "$it km" } ?: "-- km",
            bmw.primaryText
        )
        BmwVehicleMetric.COOLANT -> Quad(
            Icons.Outlined.Thermostat,
            "Água",
            obd.coolantTempC?.let { "$it °C" } ?: "-- °C",
            if ((obd.coolantTempC ?: 0) >= 105) Color(0xFFEF4444) else bmw.primaryText
        )
        BmwVehicleMetric.BATTERY -> Quad(
            Icons.Outlined.BatteryChargingFull,
            "Bateria",
            obd.batteryVoltage?.let { String.format(Locale.US, "%.1f V", it).replace('.', ',') } ?: "-- V",
            bmw.primaryText
        )
        BmwVehicleMetric.TANK_LITERS -> Quad(
            Icons.Outlined.WaterDrop,
            "Tanque",
            obd.fuelLiters?.let { String.format(Locale.US, "%.1f L", it).replace('.', ',') } ?: "-- L",
            bmw.primaryText
        )
        BmwVehicleMetric.AVG_FUEL -> Quad(
            Icons.Outlined.Speed,
            "Consumo",
            obd.averageFuelKmL?.let { String.format(Locale.US, "%.1f km/L", it).replace('.', ',') } ?: "--",
            bmw.primaryText
        )
        BmwVehicleMetric.STATUS -> {
            val hasAlert = obd.activeAlerts.isNotEmpty()
            Quad(
                Icons.Outlined.Build,
                "Status",
                if (hasAlert) "Alerta!" else if (obd.isConnected) "Tudo OK" else "Standby",
                if (hasAlert) Color(0xFFEF4444) else Color(0xFF34D399)
            )
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (isCompact) 22.dp else 26.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(bmw.primaryText.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = bmw.accentBright,
                modifier = Modifier.size(if (isCompact) 14.dp else 16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = bmw.secondaryText,
                fontFamily = theme.uiFont,
                fontSize = 9.5.sp,
                maxLines = 1
            )
            Text(
                text = value,
                color = valueColor,
                fontFamily = theme.numericFont,
                fontWeight = FontWeight.Bold,
                fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun BmwDockItem(
    label: String,
    isCompact: Boolean,
    bmw: BmwPalette,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(if (isCompact) 32.dp else 38.dp)
                .clip(RoundedCornerShape(if (isCompact) 9.dp else 11.dp)),
            contentAlignment = Alignment.Center
        ) {
            iconContent()
        }
        Text(
            text = label,
            color = bmw.primaryText.copy(alpha = 0.88f),
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.Medium,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
