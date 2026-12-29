package com.driveos.launcher.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.R
import com.driveos.launcher.data.model.NavigationState
import java.io.File

@Composable
fun NavigationCard(
    state: NavigationState,
    vehicleImagePath: String?,
    hideDefaultVehicleImage: Boolean,
    onOpenActiveNav: () -> Unit,
    onHomeClick: () -> Unit,
    onWorkClick: () -> Unit,
    onOpenMapClick: () -> Unit,
    modifier: Modifier = Modifier,
    suppressSpeedometer: Boolean = false,
    useAudioControlsOnHome: Boolean = false,
    isMediaMuted: Boolean = false,
    onVolumeDown: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onVolumeUp: () -> Unit = {},
    nativeGpsEnabled: Boolean = false,
    isMapSurfaceActive: Boolean = false,
    nativeMapContent: (@Composable (onCycleCardMode: () -> Unit, onExpandFullscreen: () -> Unit) -> Unit)? = null,
    onExpandNativeGps: () -> Unit = {}
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    // 0 = Foto do Carro, 1 = Velocímetro, 2 = Mapa GPS (only when nativeGpsEnabled == true)
    var cardCycleIndex by remember(nativeGpsEnabled) { mutableIntStateOf(0) }
    val cycleCount = if (nativeGpsEnabled && nativeMapContent != null) 3 else 2
    val onCycleCardMode: () -> Unit = {
        cardCycleIndex = (cardCycleIndex + 1) % cycleCount
    }

    val showingNativeMap =
        state !is NavigationState.Active &&
            nativeGpsEnabled &&
            nativeMapContent != null &&
            cardCycleIndex == 2

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(palette.cardCornerRadius))
            .then(
                when {
                    state is NavigationState.Active -> Modifier.clickable(onClick = onOpenActiveNav)
                    !showingNativeMap -> Modifier.clickable(onClick = onCycleCardMode)
                    else -> Modifier
                }
            ),
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(palette.cardBorderWidth, palette.border)
    ) {
        val visualKey = when (state) {
            is NavigationState.Active -> "active"
            is NavigationState.Idle -> when {
                showingNativeMap -> "native_map"
                cardCycleIndex == 1 -> if (state.isGpsLostWhileMoving) "gps_lost" else "speed"
                suppressSpeedometer -> "vehicle"
                state.showVehicleImage -> "vehicle"
                state.isGpsLostWhileMoving -> "gps_lost"
                else -> "speed"
            }
        }

        Crossfade(
            targetState = visualKey,
            animationSpec = tween(durationMillis = 350),
            label = "nav_card_crossfade"
        ) { mode ->
            when (mode) {
                "active" -> {
                    val active = state as? NavigationState.Active
                    if (active != null) {
                        ActiveNavigationContent(state = active)
                    }
                }
                "native_map" -> {
                    nativeMapContent?.invoke(onCycleCardMode, onExpandNativeGps)
                }
                else -> {
                    val idle = state as? NavigationState.Idle ?: NavigationState.Idle()
                    IdleNavigationContent(
                        mode = mode,
                        state = idle,
                        vehicleImagePath = vehicleImagePath,
                        hideDefaultVehicleImage = hideDefaultVehicleImage,
                        useAudioControlsOnHome = useAudioControlsOnHome,
                        isMediaMuted = isMediaMuted,
                        onHomeClick = onHomeClick,
                        onWorkClick = onWorkClick,
                        onOpenMapClick = onOpenMapClick,
                        onVolumeDown = onVolumeDown,
                        onToggleMute = onToggleMute,
                        onVolumeUp = onVolumeUp
                    )
                }
            }
        }
    }
}

@Composable
fun SpeedometerCard(
    state: NavigationState,
    modifier: Modifier = Modifier,
    fullscreen: Boolean = false
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val idle = state as? NavigationState.Idle
    val showDashed = idle != null && !idle.hasGpsSignal
    val speedText = when {
        idle == null -> "--"
        !idle.hasGpsSignal -> "--"
        else -> idle.speedKmh.toString()
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(palette.cardBorderWidth, palette.border)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            SpeedometerDisplay(
                speedText = speedText,
                isMuted = showDashed,
                showGpsOff = showDashed,
                numberSizeSp = if (fullscreen) 220 else 132
            )
        }
    }
}

@Composable
private fun ActiveNavigationContent(state: NavigationState.Active) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    if (state.isFallbackOnly) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.Navigation,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(88.dp)
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = state.streetName,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (32 * theme.scaleFactor).sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Toque para abrir a navegação completa",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (18 * theme.scaleFactor).sp
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (state.maneuverIcon != null) {
                    Image(
                        bitmap = state.maneuverIcon.asImageBitmap(),
                        contentDescription = "Manobra",
                        modifier = Modifier.size(116.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Navigation,
                        contentDescription = "Manobra",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(112.dp)
                    )
                }

                if (!state.distanceToTurn.isNullOrBlank()) {
                    Text(
                        text = state.distanceToTurn,
                        color = palette.textPrimary,
                        fontFamily = theme.numericFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = (96 * theme.scaleFactor).sp,
                        lineHeight = (92 * theme.scaleFactor).sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = state.streetName,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = (36 * theme.scaleFactor).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!state.remainingInfo.isNullOrBlank()) {
            HorizontalDivider(color = palette.border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = state.remainingInfo,
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (20 * theme.scaleFactor).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun IdleNavigationContent(
    mode: String,
    state: NavigationState.Idle,
    vehicleImagePath: String?,
    hideDefaultVehicleImage: Boolean,
    useAudioControlsOnHome: Boolean,
    isMediaMuted: Boolean,
    onHomeClick: () -> Unit,
    onWorkClick: () -> Unit,
    onOpenMapClick: () -> Unit,
    onVolumeDown: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeUp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when (mode) {
                "vehicle" -> VehiclePreview(
                    vehicleImagePath = vehicleImagePath,
                    hideDefaultVehicleImage = hideDefaultVehicleImage
                )
                "gps_lost" -> SpeedometerDisplay(speedText = "--", isMuted = true, showGpsOff = true)
                else -> SpeedometerDisplay(speedText = state.speedKmh.toString(), isMuted = false, showGpsOff = false)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (useAudioControlsOnHome) {
                NavShortcutPill(
                    label = "Volume -",
                    icon = Icons.AutoMirrored.Outlined.VolumeDown,
                    onClick = onVolumeDown,
                    modifier = Modifier.weight(1f)
                )
                NavShortcutPill(
                    label = if (isMediaMuted) "Com som" else "Mudo",
                    icon = if (isMediaMuted) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                    onClick = onToggleMute,
                    modifier = Modifier.weight(1f)
                )
                NavShortcutPill(
                    label = "Volume +",
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    onClick = onVolumeUp,
                    modifier = Modifier.weight(1f)
                )
            } else {
                NavShortcutPill(
                    label = "Casa",
                    icon = Icons.Outlined.Home,
                    onClick = onHomeClick,
                    modifier = Modifier.weight(1f)
                )
                NavShortcutPill(
                    label = "Trabalho",
                    icon = Icons.Outlined.WorkOutline,
                    onClick = onWorkClick,
                    modifier = Modifier.weight(1f)
                )
                NavShortcutPill(
                    label = "Abrir Mapa",
                    icon = Icons.Outlined.LocationOn,
                    onClick = onOpenMapClick,
                    modifier = Modifier.weight(1.15f)
                )
            }
        }
    }
}

@Composable
private fun VehiclePreview(
    vehicleImagePath: String?,
    hideDefaultVehicleImage: Boolean
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val file = vehicleImagePath?.let { File(it) }

    when {
        file != null && file.exists() -> {
            val context = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(file)
                    .allowHardware(false)
                    .allowRgb565(false)
                    .build(),
                contentDescription = "Veículo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .fillMaxHeight(0.84f)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        !hideDefaultVehicleImage -> {
            Image(
                painter = painterResource(id = R.drawable.default_vehicle),
                contentDescription = "Veículo padrão",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .fillMaxHeight(0.84f)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        else -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.DirectionsCar,
                    contentDescription = "Veículo",
                    tint = palette.textSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(148.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Adicione a foto PNG do veículo em Configurações → Veículo",
                    color = palette.textTertiary,
                    fontFamily = theme.uiFont,
                    fontSize = (14 * theme.scaleFactor).sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun SpeedometerDisplay(
    speedText: String,
    isMuted: Boolean,
    showGpsOff: Boolean,
    numberSizeSp: Int = 148
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val textColor = if (isMuted) palette.textSecondary else palette.textPrimary

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (showGpsOff) {
            Icon(
                imageVector = Icons.Outlined.GpsOff,
                contentDescription = "Sem sinal GPS",
                tint = palette.textTertiary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Text(
            text = speedText,
            color = textColor,
            fontFamily = theme.numericFont,
            fontWeight = FontWeight.Bold,
            fontSize = (numberSizeSp * theme.scaleFactor).sp,
            lineHeight = ((numberSizeSp - 14) * theme.scaleFactor).sp,
            maxLines = 1
        )
        Text(
            text = "km/h",
            color = palette.textSecondary,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.Medium,
            fontSize = (if (numberSizeSp > 180) 32 else 24).let { (it * theme.scaleFactor).sp }
        )
    }
}

@Composable
private fun NavShortcutPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(29.dp),
        border = BorderStroke(1.dp, palette.border),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = palette.surfaceElevated.copy(alpha = 0.65f),
            contentColor = palette.textPrimary
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.Medium,
            fontSize = (15 * theme.scaleFactor).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
