package com.driveos.launcher.ui.welcome

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.R
import com.driveos.launcher.data.model.WelcomeAnimationStyle
import kotlinx.coroutines.delay
import java.io.File
import java.util.Calendar

fun greetingForHour(hourOfDay: Int): String = when (hourOfDay) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}

@Composable
fun WelcomeSplashOverlay(
    vehicleProfile: UnifiedVehicleProfile,
    animationStyle: WelcomeAnimationStyle = WelcomeAnimationStyle.DRIVEOS_SHIMMER,
    onFinished: () -> Unit
) {
    if (animationStyle == WelcomeAnimationStyle.DRIVEOS_SHIMMER) {
        DriveOsShimmerSplash(onFinished = onFinished)
        return
    }
    ClassicWelcomeSplash(
        vehicleProfile = vehicleProfile,
        onFinished = onFinished
    )
}

@Composable
private fun DriveOsShimmerSplash(onFinished: () -> Unit) {
    val theme = LocalDriveOsTheme.current
    val alphaAnim = remember { Animatable(0f) }
    val sweepAnim = remember { Animatable(-0.35f) }

    LaunchedEffect(Unit) {
        alphaAnim.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        sweepAnim.animateTo(1.35f, animationSpec = tween(920, easing = FastOutSlowInEasing))
        delay(220L)
        alphaAnim.animateTo(0f, animationSpec = tween(180, easing = FastOutSlowInEasing))
        onFinished()
    }

    val p = sweepAnim.value
    val metallicBrush = Brush.linearGradient(
        colorStops = arrayOf(
            (p - 0.28f).coerceIn(0f, 1f) to Color(0xFF6B778C),
            (p - 0.08f).coerceIn(0f, 1f) to Color(0xFFD8E2F0),
            p.coerceIn(0f, 1f) to Color.White,
            (p + 0.08f).coerceIn(0f, 1f) to Color(0xFFB8C6DB),
            (p + 0.28f).coerceIn(0f, 1f) to Color(0xFF5D697D)
        ),
        start = Offset(0f, 0f),
        end = Offset(900f, 220f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF06080D))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            theme.accent.copy(alpha = 0.14f * alphaAnim.value),
                            Color.Transparent
                        ),
                        radius = 650f
                    )
                )
        )
        Column(
            modifier = Modifier.graphicsLayer {
                alpha = alphaAnim.value
                scaleX = 0.96f + 0.04f * alphaAnim.value
                scaleY = 0.96f + 0.04f * alphaAnim.value
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "DriveOS",
                style = TextStyle(
                    brush = metallicBrush,
                    fontFamily = theme.displayFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 72.sp,
                    letterSpacing = 3.sp
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "AUTOMOTIVE LAUNCHER",
                color = Color(0xFF8B99B0).copy(alpha = 0.72f),
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                letterSpacing = 4.sp
            )
        }
    }
}

@Composable
private fun ClassicWelcomeSplash(
    vehicleProfile: UnifiedVehicleProfile,
    onFinished: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val context = LocalContext.current

    val greeting = remember {
        greetingForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }

    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.92f) }

    LaunchedEffect(Unit) {
        alphaAnim.animateTo(1f, animationSpec = tween(650, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        scaleAnim.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(2500L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            theme.accent.copy(alpha = if (theme.isDark) 0.16f else 0.10f),
                            Color.Transparent
                        ),
                        radius = 700f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 36.dp)
                .graphicsLayer {
                    alpha = alphaAnim.value
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val logoFile = vehicleProfile.brandLogoPath?.takeIf { it.isNotBlank() }?.let { File(it) }
                if (logoFile != null && logoFile.exists()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(logoFile)
                            .allowHardware(false)
                            .allowRgb565(false)
                            .build(),
                        contentDescription = "Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Text(
                    text = greeting,
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = (20 * theme.scaleFactor).sp
                )
                if (vehicleProfile.name.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = vehicleProfile.name,
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = (36 * theme.scaleFactor).sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val vehicleFile = vehicleProfile.vehicleImagePath?.takeIf { it.isNotBlank() }?.let { File(it) }
                when {
                    vehicleFile != null && vehicleFile.exists() -> AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(vehicleFile)
                            .allowHardware(false)
                            .allowRgb565(false)
                            .build(),
                        contentDescription = "Veículo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxHeight(0.88f)
                    )
                    !vehicleProfile.hideDefaultVehicleImage -> Image(
                        painter = painterResource(id = R.drawable.default_vehicle),
                        contentDescription = "Veículo padrão",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxHeight(0.86f)
                    )
                    else -> Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = "Veículo",
                        tint = palette.textSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(160.dp)
                    )
                }
            }

            Text(
                text = "Toque para pular",
                color = palette.textTertiary,
                fontFamily = theme.uiFont,
                fontSize = (13 * theme.scaleFactor).sp
            )
        }
    }
}
