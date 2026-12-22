package com.driveos.feature.gps.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator

@Composable
fun GpsFullscreenScreen(
    coordinator: GpsFeatureCoordinator,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val dbStatus by coordinator.databaseStatus.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize()) {
        MonochromeMapSurface(
            coordinator = coordinator,
            isCardMode = false,
            isActive = true,
            modifier = Modifier.fillMaxSize()
        )

        // Top controls
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, theme.palette.border)
            ) {
                Text(
                    text = "${dbStatus.activeCount} radares ativos",
                    color = theme.palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            Surface(
                onClick = onOpenSettings,
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
                border = BorderStroke(1.dp, theme.palette.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Configurações GPS",
                        tint = theme.palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Back button positioned bottom-right-shifted or top-left when no radar badge
        Surface(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            shape = RoundedCornerShape(999.dp),
            color = if (theme.isDark) Color(0xCC161B22) else Color(0xE6FFFFFF),
            border = BorderStroke(1.dp, theme.palette.border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Voltar",
                    tint = theme.palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Voltar ao Painel",
                    color = theme.palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
            }
        }
    }
}
