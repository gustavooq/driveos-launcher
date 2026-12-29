package com.driveos.core.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.theme.LocalDriveOsTheme

@Composable
fun OemNumericValue(
    value: String,
    unit: String = "",
    fontSize: TextUnit = 38.sp,
    unitFontSize: TextUnit = 14.sp,
    color: Color? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = theme.numericFont,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                fontFeatureSettings = "tnum",
                color = color ?: theme.palette.textPrimary,
                lineHeight = fontSize
            ),
            maxLines = 1,
            softWrap = false
        )
        if (unit.isNotBlank()) {
            Text(
                text = unit,
                modifier = Modifier.padding(bottom = 4.dp),
                style = TextStyle(
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = unitFontSize,
                    color = theme.palette.textSecondary
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun OemArcGauge(
    label: String,
    formattedValue: String,
    unit: String,
    fraction: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    warningFraction: Float? = null,
    subtitle: String? = null,
    strokeWidth: Dp = 11.dp,
    fontScale: Float = 1.0f,
    animate: Boolean = true
) {
    val theme = LocalDriveOsTheme.current
    val clamped = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    val displayFraction = if (animate) {
        val animated by animateFloatAsState(
            targetValue = clamped,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "gauge_sweep"
        )
        animated
    } else {
        clamped
    }
    val trackColor = theme.palette.border
    val warnColor = theme.palette.critical.copy(alpha = 0.55f)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val minDim = minOf(maxWidth.value, maxHeight.value)
        val valueSp = (minDim * 0.21f * fontScale).coerceIn(22f, 50f)
        val labelSp = (11f * fontScale).coerceIn(9.5f, 14f)
        val unitSp = (13f * fontScale).coerceIn(10.5f, 16f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val diameter = minOf(size.width, size.height) - strokePx * 1.4f
            if (diameter <= 16f) return@Canvas
            val topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f + strokePx * 0.25f
            )
            val arcSize = Size(diameter, diameter)
            val startAngle = 135f
            val sweepTotal = 270f

            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            if (warningFraction != null && warningFraction in 0.05f..0.98f) {
                val warnStart = startAngle + sweepTotal * warningFraction
                val warnSweep = sweepTotal * (1f - warningFraction)
                drawArc(
                    color = warnColor,
                    startAngle = warnStart,
                    sweepAngle = warnSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 0.5f, cap = StrokeCap.Round)
                )
            }

            val activeSweep = sweepTotal * displayFraction
            if (activeSweep > 0.5f) {
                drawArc(
                    color = accentColor,
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 10.dp, start = 14.dp, end = 14.dp)
        ) {
            Text(
                text = label.uppercase(),
                color = theme.palette.textSecondary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = labelSp.sp,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formattedValue,
                style = TextStyle(
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = valueSp.sp,
                    fontFeatureSettings = "tnum",
                    color = theme.palette.textPrimary,
                    lineHeight = (valueSp * 1.05f).sp
                ),
                maxLines = 1,
                softWrap = false
            )
            if (unit.isNotBlank()) {
                Text(
                    text = unit,
                    color = theme.palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = unitSp.sp,
                    maxLines = 1
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = theme.palette.textTertiary,
                    fontFamily = theme.uiFont,
                    fontSize = (11f * fontScale).coerceIn(9.5f, 13f).sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun OemProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    animate: Boolean = true
) {
    val theme = LocalDriveOsTheme.current
    val clamped = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    val displayFraction = if (animate) {
        val animated by animateFloatAsState(
            targetValue = clamped,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "bar_progress"
        )
        animated
    } else {
        clamped
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(theme.palette.border)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(displayFraction)
                .height(height)
                .clip(RoundedCornerShape(999.dp))
                .background(color)
        )
    }
}
