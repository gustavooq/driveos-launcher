package com.driveos.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.data.model.ClockAlignment
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.ClockSize
import com.driveos.launcher.service.system.SystemStatus

@Composable
fun StatusCard(
    systemStatus: SystemStatus,
    clockFormat: ClockFormat,
    clockAlignment: ClockAlignment,
    clockSize: ClockSize,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val timeText = if (clockFormat == ClockFormat.H12) systemStatus.clockText12 else systemStatus.clockText24
    val showAmPm = clockFormat == ClockFormat.H12
    val timeSizeSp = (clockSize.fontSp * theme.scaleFactor).sp

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(palette.cardBorderWidth, palette.border)
    ) {
        if (clockAlignment == ClockAlignment.CENTER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ClockTimeRow(
                        timeText = timeText,
                        amPmLabel = systemStatus.amPmLabel,
                        showAmPm = showAmPm,
                        fontSize = timeSizeSp
                    )
                    if (clockSize != ClockSize.EXTRA_LARGE && systemStatus.dayOfWeek.isNotBlank()) {
                        Text(
                            text = systemStatus.dayOfWeek,
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = (14 * theme.scaleFactor).sp,
                            maxLines = 1
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ClockTimeRow(
                    timeText = timeText,
                    amPmLabel = systemStatus.amPmLabel,
                    showAmPm = showAmPm,
                    fontSize = timeSizeSp
                )
                if (clockSize != ClockSize.EXTRA_LARGE) {
                    Text(
                        text = systemStatus.dayOfWeek,
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (18 * theme.scaleFactor).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FullscreenClockCard(
    systemStatus: SystemStatus,
    clockFormat: ClockFormat,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val timeText = if (clockFormat == ClockFormat.H12) systemStatus.clockText12 else systemStatus.clockText24

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(palette.cardBorderWidth, palette.border)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ClockTimeRow(
                    timeText = timeText,
                    amPmLabel = systemStatus.amPmLabel,
                    showAmPm = clockFormat == ClockFormat.H12,
                    fontSize = (192 * theme.scaleFactor).sp,
                    amPmSize = (42 * theme.scaleFactor).sp
                )
                Text(
                    text = "${systemStatus.dayOfWeek} • ${systemStatus.dateShort}",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (28 * theme.scaleFactor).sp
                )
            }
        }
    }
}

@Composable
private fun ClockTimeRow(
    timeText: String,
    amPmLabel: String,
    showAmPm: Boolean,
    fontSize: TextUnit,
    amPmSize: TextUnit = 16.sp
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = timeText,
            color = palette.textPrimary,
            fontFamily = theme.numericFont,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            maxLines = 1
        )
        if (showAmPm) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = amPmLabel,
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = amPmSize,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}
