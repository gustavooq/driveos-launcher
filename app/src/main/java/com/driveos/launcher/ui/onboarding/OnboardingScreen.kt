package com.driveos.launcher.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.viewmodel.PermissionsStatus

/**
 * Lean onboarding requesting only the 3 essential Launcher permissions plus optional local audio
 * access for the integrated "Música" player. OBD permissions remain strictly on-demand inside OBD-II.
 */
@Composable
fun OnboardingScreen(
    permissions: PermissionsStatus,
    onRequestNotificationAccess: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onFinish: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bem-vindo ao DriveOS",
                    color = palette.textPrimary,
                    fontFamily = theme.displayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = (30 * theme.scaleFactor).coerceAtMost(36f).sp
                )
                TextButton(onClick = onFinish) {
                    Text(
                        text = "Pular",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = (16 * theme.scaleFactor).coerceAtMost(20f).sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Configure as 3 permissões essenciais do launcher e, se desejar, libere o áudio local para o player Música.",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = (15 * theme.scaleFactor).coerceAtMost(18f).sp
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OnboardingPermissionCard(
                icon = Icons.Outlined.Notifications,
                title = "Acesso a Notificações",
                description = "Exibe rotas do Maps/Waze e controla apps externos de mídia.",
                badgeLabel = null,
                isGranted = permissions.hasNotificationAccess,
                actionLabel = "Permitir",
                isPrimary = true,
                onClick = onRequestNotificationAccess,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            OnboardingPermissionCard(
                icon = Icons.Outlined.LocationOn,
                title = "Localização (GPS)",
                description = "Ativa o velocímetro em tempo real e os atalhos de rota.",
                badgeLabel = null,
                isGranted = permissions.hasLocationPermission,
                actionLabel = "Permitir",
                isPrimary = true,
                onClick = onRequestLocationPermission,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            OnboardingPermissionCard(
                icon = Icons.Outlined.Home,
                title = "Launcher Padrão",
                description = "Abre o DriveOS automaticamente ao ligar a multimídia.",
                badgeLabel = null,
                isGranted = permissions.isDefaultLauncher,
                actionLabel = "Definir",
                isPrimary = false,
                onClick = onRequestDefaultLauncher,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            OnboardingPermissionCard(
                icon = Icons.Outlined.LibraryMusic,
                title = "Músicas Locais",
                description = "Acessa arquivos de áudio do armazenamento ou pen drive no player Música.",
                badgeLabel = "Opcional",
                isGranted = permissions.hasAudioPermission,
                actionLabel = "Permitir",
                isPrimary = false,
                onClick = onRequestAudioPermission,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Bluetooth e alertas OBD-II são configurados apenas se você usar o painel OBD-II.",
                color = palette.textTertiary,
                fontFamily = theme.uiFont,
                fontSize = (13 * theme.scaleFactor).coerceAtMost(15f).sp,
                modifier = Modifier.weight(1f).padding(end = 16.dp)
            )
            Button(
                onClick = onFinish,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = theme.onAccent
                ),
                modifier = Modifier.height(52.dp)
            ) {
                Text(
                    text = "Continuar",
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (16 * theme.scaleFactor).coerceAtMost(19f).sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun OnboardingPermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    badgeLabel: String?,
    isGranted: Boolean,
    actionLabel: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(palette.cardBorderWidth, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) palette.ok else palette.textPrimary,
                    modifier = Modifier.size(46.dp)
                )
                if (!badgeLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = theme.accentSoft,
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = badgeLabel,
                            color = theme.accent,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (11 * theme.scaleFactor).coerceAtMost(13f).sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (17 * theme.scaleFactor).coerceAtMost(21f).sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (13 * theme.scaleFactor).coerceAtMost(16f).sp,
                    textAlign = TextAlign.Center
                )
            }

            if (isGranted) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = palette.ok.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.ok.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Permitido ✓",
                        color = palette.ok,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (14 * theme.scaleFactor).coerceAtMost(17f).sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            } else if (isPrimary) {
                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = actionLabel,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (14 * theme.scaleFactor).coerceAtMost(17f).sp
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onClick,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = actionLabel,
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (14 * theme.scaleFactor).coerceAtMost(17f).sp
                    )
                }
            }
        }
    }
}
