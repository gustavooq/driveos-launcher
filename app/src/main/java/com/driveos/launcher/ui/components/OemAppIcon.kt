package com.driveos.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.LauncherSettings

enum class OemIconType {
    NATIVE_MUSIC,
    MAPS,
    WAZE,
    SPOTIFY,
    VIDEO_MUSIC,
    PHONE,
    CHAT,
    RADIO,
    BROWSER,
    SETTINGS,
    CAMERA,
    CALENDAR,
    CALCULATOR,
    BLUETOOTH,
    FILES
}

fun resolveOemIconType(packageName: String, label: String): OemIconType? {
    val pkg = packageName.lowercase()
    val lbl = label.lowercase()
    return when {
        pkg == LauncherSettings.NATIVE_MUSIC_TOKEN -> OemIconType.NATIVE_MUSIC
        pkg.contains("google.android.apps.maps") || lbl == "maps" || lbl == "google maps" -> OemIconType.MAPS
        pkg.contains("waze") || lbl.contains("waze") -> OemIconType.WAZE
        pkg.contains("spotify") || pkg.contains("deezer") || pkg.contains("music") || lbl.contains("spotify") -> OemIconType.SPOTIFY
        pkg.contains("youtube") || lbl.contains("youtube") -> OemIconType.VIDEO_MUSIC
        pkg.contains("whatsapp") || pkg.contains("telegram") || lbl.contains("whatsapp") -> OemIconType.CHAT
        pkg.contains("dialer") || pkg.contains("telecom") || pkg.contains("phone") || lbl.contains("telefone") -> OemIconType.PHONE
        pkg.contains("radio") || pkg.contains(".fm") || lbl.contains("rádio") || lbl.contains("radio") -> OemIconType.RADIO
        pkg.contains("chrome") || pkg.contains("browser") || lbl.contains("chrome") -> OemIconType.BROWSER
        pkg.contains("settings") || lbl.contains("configura") -> OemIconType.SETTINGS
        pkg.contains("camera") || lbl.contains("câmera") || lbl.contains("camera") -> OemIconType.CAMERA
        pkg.contains("calendar") || lbl.contains("agenda") -> OemIconType.CALENDAR
        pkg.contains("calculator") || lbl.contains("calculadora") -> OemIconType.CALCULATOR
        pkg.contains("bluetooth") || lbl.contains("bluetooth") -> OemIconType.BLUETOOTH
        pkg.contains("documentsui") || pkg.contains("file") || lbl.contains("arquivos") -> OemIconType.FILES
        else -> null
    }
}

private fun OemIconType.toVector(): ImageVector = when (this) {
    OemIconType.NATIVE_MUSIC -> Icons.Outlined.MusicNote
    OemIconType.MAPS -> Icons.Outlined.Place
    OemIconType.WAZE -> Icons.Outlined.Navigation
    OemIconType.SPOTIFY -> Icons.Outlined.GraphicEq
    OemIconType.VIDEO_MUSIC -> Icons.Outlined.PlayCircleOutline
    OemIconType.PHONE -> Icons.Outlined.Phone
    OemIconType.CHAT -> Icons.Outlined.ChatBubbleOutline
    OemIconType.RADIO -> Icons.Outlined.Radio
    OemIconType.BROWSER -> Icons.Outlined.Language
    OemIconType.SETTINGS -> Icons.Outlined.Settings
    OemIconType.CAMERA -> Icons.Outlined.PhotoCamera
    OemIconType.CALENDAR -> Icons.Outlined.CalendarToday
    OemIconType.CALCULATOR -> Icons.Outlined.Calculate
    OemIconType.BLUETOOTH -> Icons.Outlined.Bluetooth
    OemIconType.FILES -> Icons.Outlined.Folder
}

@Composable
fun NativeMusicIcon(
    useOemIcons: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    if (useOemIcons) {
        Surface(
            modifier = modifier.size(size),
            shape = CircleShape,
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = "Música",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(size * 0.50f)
                )
            }
        }
        return
    }

    val shape = RoundedCornerShape(size * 0.24f)
    Surface(
        modifier = modifier.size(size),
        shape = shape,
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, theme.accent.copy(alpha = if (theme.isDark) 0.52f else 0.42f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            theme.accent.copy(alpha = if (theme.isDark) 0.28f else 0.18f),
                            palette.surfaceElevated
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(size * 0.62f)
                    .clip(CircleShape)
                    .background(theme.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Música",
                    tint = theme.accent,
                    modifier = Modifier.size(size * 0.40f)
                )
            }
        }
    }
}

@Composable
fun OemAppIcon(
    app: AppInfo,
    useOemIcons: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    if (app.componentName == LauncherSettings.NATIVE_MUSIC_TOKEN || app.packageName == LauncherSettings.NATIVE_MUSIC_TOKEN) {
        NativeMusicIcon(
            useOemIcons = useOemIcons,
            size = size,
            modifier = modifier
        )
        return
    }

    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    if (!useOemIcons) {
        if (app.icon != null) {
            AsyncImage(
                model = app.icon,
                contentDescription = app.label,
                modifier = modifier.size(size)
            )
        }
        return
    }

    val iconType = remember(app.packageName, app.label) {
        resolveOemIconType(app.packageName, app.label)
    }
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (iconType != null) {
                Icon(
                    imageVector = iconType.toVector(),
                    contentDescription = app.label,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(size * 0.50f)
                )
            } else if (app.icon != null) {
                AsyncImage(
                    model = app.icon,
                    contentDescription = app.label,
                    colorFilter = grayscaleFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(size * 0.18f)
                )
            }
        }
    }
}
