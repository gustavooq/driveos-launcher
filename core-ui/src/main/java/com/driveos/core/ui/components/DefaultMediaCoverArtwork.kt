package com.driveos.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.theme.LocalDriveOsTheme
import kotlin.math.min

/**
 * Five built-in vector fallback media covers (0 KB binary weight, crisp at any resolution).
 * Shared between `:app` (Home MediaCard) and `:feature-music` (PlayerScreen & ArtworkImage)
 * via string [styleId] (`vinyl_dark`, `neon_waves`, `equalizer_minimal`, `night_cockpit`, `driveos_gradient`).
 */
val LocalDefaultMediaCoverStyle = compositionLocalOf { "vinyl_dark" }

@Composable
fun DefaultMediaCoverArtwork(
    styleId: String = LocalDefaultMediaCoverStyle.current,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null
) {
    val theme = LocalDriveOsTheme.current
    val accent = accentOverride ?: theme.accent

    Box(
        modifier = modifier.background(Color(0xFF0C121D)),
        contentAlignment = Alignment.Center
    ) {
        when (styleId) {
            "neon_waves" -> NeonWavesCover(accent = accent, modifier = Modifier.fillMaxSize())
            "equalizer_minimal" -> EqualizerMinimalCover(accent = accent, modifier = Modifier.fillMaxSize())
            "night_cockpit" -> NightCockpitCover(accent = accent, modifier = Modifier.fillMaxSize())
            "driveos_gradient" -> DriveOsGradientCover(accent = accent, modifier = Modifier.fillMaxSize())
            else -> VinylDarkCover(accent = accent, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun VinylDarkCover(accent: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF121824), Color(0xFF070A10))
            )
        )
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(size.width, size.height) * 0.40f

        drawCircle(color = Color(0xFF1B2230), radius = r, center = Offset(cx, cy))
        listOf(0.86f, 0.72f, 0.58f, 0.44f).forEach { f ->
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = r * f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4f)
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent, accent.copy(alpha = 0.55f)),
                center = Offset(cx, cy),
                radius = r * 0.34f
            ),
            radius = r * 0.33f,
            center = Offset(cx, cy)
        )
        drawCircle(color = Color(0xFF090D14), radius = r * 0.09f, center = Offset(cx, cy))
    }
}

@Composable
private fun NeonWavesCover(accent: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF081224), Color(0xFF0F1E3A), Color(0xFF060B14))
            )
        )
        val w = size.width
        val h = size.height
        val waves = listOf(
            Triple(0.42f, accent.copy(alpha = 0.85f), 4.5f),
            Triple(0.52f, Color(0xFF38BDF8).copy(alpha = 0.75f), 3.2f),
            Triple(0.62f, accent.copy(alpha = 0.42f), 2.4f)
        )
        waves.forEach { (yFrac, color, stroke) ->
            val path = Path().apply {
                moveTo(0f, h * yFrac)
                cubicTo(
                    w * 0.28f, h * (yFrac - 0.18f),
                    w * 0.65f, h * (yFrac + 0.18f),
                    w, h * (yFrac - 0.04f)
                )
            }
            drawPath(path = path, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun EqualizerMinimalCover(accent: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF10151F), Color(0xFF192233))
            )
        )
        val barHeights = listOf(0.28f, 0.56f, 0.78f, 0.44f, 0.68f, 0.34f, 0.52f)
        val barCount = barHeights.size
        val totalW = size.width * 0.62f
        val startX = (size.width - totalW) / 2f
        val slotW = totalW / barCount
        val barW = slotW * 0.55f
        val baseY = size.height * 0.76f
        val maxH = size.height * 0.52f

        barHeights.forEachIndexed { idx, frac ->
            val bh = maxH * frac
            val x = startX + idx * slotW + (slotW - barW) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(accent, accent.copy(alpha = 0.35f)),
                    startY = baseY - bh,
                    endY = baseY
                ),
                topLeft = Offset(x, baseY - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun NightCockpitCover(accent: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF060B16), Color(0xFF0D1B32), Color(0xFF05080F))
            )
        )
        val cx = size.width / 2f
        val cy = size.height * 0.58f
        val r = min(size.width, size.height) * 0.36f

        // Dual subtle tachometer arc aesthetic
        drawArc(
            color = Color.White.copy(alpha = 0.14f),
            startAngle = 140f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 6f, cap = StrokeCap.Round)
        )
        drawArc(
            brush = Brush.sweepGradient(listOf(accent, Color(0xFF38BDF8), accent)),
            startAngle = 140f,
            sweepAngle = 175f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 6.5f, cap = StrokeCap.Round)
        )
        // Horizon light line
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.65f), Color.Transparent)),
            start = Offset(size.width * 0.12f, size.height * 0.80f),
            end = Offset(size.width * 0.88f, size.height * 0.80f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun DriveOsGradientCover(accent: Color, modifier: Modifier) {
    val theme = LocalDriveOsTheme.current
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(accent.copy(alpha = 0.85f), Color(0xFF0F172A), Color(0xFF070C17))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "DriveOS",
            color = Color.White.copy(alpha = 0.90f),
            fontFamily = theme.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            letterSpacing = 1.2.sp
        )
    }
}
