package com.driveos.feature.music.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.components.OemCard
import com.driveos.core.ui.theme.LocalDriveOsTheme

@Composable
fun PermissionScreen(
    showSettingsButton: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackToLauncher: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = theme.scaleFactor

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        OemCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            contentPadding = PaddingValues(32.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = theme.accentSoft,
                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Música Local",
                    color = palette.textPrimary,
                    fontFamily = theme.displayFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (24 * s).coerceAtMost(30f).sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Para encontrar e tocar suas músicas armazenadas no aparelho ou USB, permita o acesso aos arquivos de áudio.",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (15 * s).coerceAtMost(19f).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(palette.buttonCornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    )
                ) {
                    Text(
                        text = "Permitir acesso às músicas",
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (15 * s).coerceAtMost(19f).sp
                    )
                }

                if (showSettingsButton) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(palette.buttonCornerRadius),
                        border = BorderStroke(1.dp, palette.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = palette.textPrimary
                        )
                    ) {
                        Text(
                            text = "Abrir Configurações do app",
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = (14 * s).coerceAtMost(18f).sp
                        )
                    }
                }

                OutlinedButton(
                    onClick = onBackToLauncher,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(palette.buttonCornerRadius),
                    border = BorderStroke(1.dp, palette.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textSecondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Voltar ao Painel",
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (14 * s).coerceAtMost(18f).sp
                    )
                }
            }
        }
    }
}
