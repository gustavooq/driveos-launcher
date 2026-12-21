package com.driveos.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.core.ui.theme.contrastingTextColor
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import java.io.File

@Composable
fun MediaCard(
    mediaState: MediaState,
    idleApp: AppInfo?,
    defaultMusicSource: String = LauncherSettings.NATIVE_MUSIC_TOKEN,
    useDynamicLighting: Boolean,
    useOemIcons: Boolean,
    customFallbackCoverPath: String?,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onPlayIdleApp: (String) -> Unit,
    modifier: Modifier = Modifier,
    fullscreen: Boolean = false
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val targetPrimary = if (useDynamicLighting && mediaState.isActive && mediaState.accentColor != null) {
        Color(mediaState.accentColor)
    } else {
        theme.accent
    }
    val targetSecondary = if (useDynamicLighting && mediaState.isActive && mediaState.secondaryAccentColor != null) {
        Color(mediaState.secondaryAccentColor)
    } else {
        targetPrimary.copy(alpha = 0.65f)
    }

    val animatedAccent by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(durationMillis = 550),
        label = "media_primary_accent"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 550),
        label = "media_secondary_accent"
    )
    val onAnimatedAccent = contrastingTextColor(animatedAccent)

    val hasFullGlow = useDynamicLighting && mediaState.isActive
    val borderBrush = Brush.linearGradient(
        colors = if (hasFullGlow) {
            listOf(animatedAccent.copy(alpha = 0.72f), animatedSecondary.copy(alpha = 0.40f))
        } else {
            listOf(animatedAccent.copy(alpha = 0.28f), palette.border)
        }
    )

    val fullCardBackground = if (hasFullGlow) {
        Brush.linearGradient(
            colors = listOf(
                animatedAccent.copy(alpha = if (theme.isDark) 0.48f else 0.30f),
                animatedSecondary.copy(alpha = if (theme.isDark) 0.34f else 0.20f),
                palette.surface.copy(alpha = 0.92f)
            )
        )
    } else {
        Brush.radialGradient(
            colors = listOf(
                animatedAccent.copy(alpha = 0.10f),
                Color.Transparent
            )
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(if (hasFullGlow) 1.5.dp else 1.dp, borderBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(fullCardBackground)
                .padding(if (fullscreen) 40.dp else 22.dp)
        ) {
            if (mediaState.isActive) {
                if (fullscreen) {
                    FullscreenActiveMediaContent(
                        mediaState = mediaState,
                        accent = animatedAccent,
                        onAccent = onAnimatedAccent,
                        customFallbackCoverPath = customFallbackCoverPath,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onOpenMusicApp = onOpenMusicApp
                    )
                } else {
                    ActiveMediaContent(
                        mediaState = mediaState,
                        accent = animatedAccent,
                        onAccent = onAnimatedAccent,
                        customFallbackCoverPath = customFallbackCoverPath,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onOpenMusicApp = onOpenMusicApp
                    )
                }
            } else {
                IdleMediaContent(
                    idleApp = idleApp,
                    defaultMusicSource = defaultMusicSource,
                    useOemIcons = useOemIcons,
                    accent = animatedAccent,
                    onAccent = onAnimatedAccent,
                    onOpenMusicApp = onOpenMusicApp,
                    onPlayIdleApp = onPlayIdleApp
                )
            }
        }
    }
}

@Composable
fun CompactMediaCard(
    mediaState: MediaState,
    idleApp: AppInfo?,
    defaultMusicSource: String = LauncherSettings.NATIVE_MUSIC_TOKEN,
    useDynamicLighting: Boolean,
    useOemIcons: Boolean = false,
    customFallbackCoverPath: String?,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onPlayIdleApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val isNativeMusicIdle = defaultMusicSource == LauncherSettings.NATIVE_MUSIC_TOKEN

    val targetPrimary = if (useDynamicLighting && mediaState.isActive && mediaState.accentColor != null) {
        Color(mediaState.accentColor)
    } else {
        theme.accent
    }
    val animatedAccent by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(durationMillis = 500),
        label = "compact_media_accent"
    )
    val onAnimatedAccent = contrastingTextColor(animatedAccent)

    val hasGlow = useDynamicLighting && mediaState.isActive
    val bgBrush = if (hasGlow) {
        Brush.horizontalGradient(
            colors = listOf(
                animatedAccent.copy(alpha = if (theme.isDark) 0.42f else 0.25f),
                palette.surface.copy(alpha = 0.90f)
            )
        )
    } else {
        Brush.horizontalGradient(colors = listOf(Color.Transparent, Color.Transparent))
    }

    val idleTargetSource: String? = when {
        isNativeMusicIdle -> LauncherSettings.NATIVE_MUSIC_TOKEN
        idleApp != null -> idleApp.packageName
        else -> null
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(palette.cardCornerRadius),
        color = palette.surface,
        border = BorderStroke(
            width = if (hasGlow) 1.5.dp else 1.dp,
            color = if (hasGlow) animatedAccent.copy(alpha = 0.6f) else palette.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = {
                        if (mediaState.isActive) onOpenMusicApp()
                        else if (idleTargetSource != null) onPlayIdleApp(idleTargetSource)
                    }),
                contentAlignment = Alignment.Center
            ) {
                if (!mediaState.isActive && isNativeMusicIdle) {
                    NativeMusicIcon(
                        useOemIcons = useOemIcons,
                        size = 52.dp
                    )
                } else {
                    AlbumArtOrFallback(
                        mediaState = mediaState,
                        customFallbackCoverPath = customFallbackCoverPath,
                        accent = animatedAccent,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenMusicApp)
            ) {
                val titleText = when {
                    mediaState.isActive -> mediaState.title
                    isNativeMusicIdle -> "Música"
                    else -> idleApp?.label ?: "Sem música"
                }
                Text(
                    text = titleText,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (15 * theme.scaleFactor).sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                val subtitle = when {
                    mediaState.isActive && mediaState.artist.isNotBlank() -> mediaState.artist
                    mediaState.isActive && !mediaState.sourceLabel.isNullOrBlank() -> mediaState.sourceLabel
                    else -> ""
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = (12 * theme.scaleFactor).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Surface(
                    onClick = {
                        if (mediaState.isActive) onTogglePlayPause()
                        else if (idleTargetSource != null) onPlayIdleApp(idleTargetSource)
                    },
                    shape = CircleShape,
                    color = animatedAccent,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Tocar/Pausar",
                            tint = onAnimatedAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Próxima",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveMediaContent(
    mediaState: MediaState,
    accent: Color,
    onAccent: Color,
    customFallbackCoverPath: String?,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(onClick = onOpenMusicApp),
            contentAlignment = Alignment.Center
        ) {
            AlbumArtOrFallback(
                mediaState = mediaState,
                customFallbackCoverPath = customFallbackCoverPath,
                accent = accent,
                modifier = Modifier
                    .fillMaxHeight(0.88f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(18.dp))
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenMusicApp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = mediaState.title,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = (22 * theme.scaleFactor).sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
            val subtitle = mediaState.artist.ifBlank { mediaState.sourceLabel.orEmpty() }
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (16 * theme.scaleFactor).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(58.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Anterior",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }

            Surface(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                color = accent,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (mediaState.isPlaying) "Pausar" else "Tocar",
                        tint = onAccent,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(58.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Próxima",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

@Composable
private fun FullscreenActiveMediaContent(
    mediaState: MediaState,
    accent: Color,
    onAccent: Color,
    customFallbackCoverPath: String?,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(48.dp)
    ) {
        AlbumArtOrFallback(
            mediaState = mediaState,
            customFallbackCoverPath = customFallbackCoverPath,
            accent = accent,
            modifier = Modifier
                .fillMaxHeight(0.84f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(28.dp))
                .clickable(onClick = onOpenMusicApp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            if (!mediaState.sourceLabel.isNullOrBlank()) {
                Text(
                    text = mediaState.sourceLabel.uppercase(),
                    color = accent,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (14 * theme.scaleFactor).sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Text(
                text = mediaState.title,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = (42 * theme.scaleFactor).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onOpenMusicApp)
            )
            if (mediaState.artist.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = mediaState.artist,
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (24 * theme.scaleFactor).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(36.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(68.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(46.dp)
                    )
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = accent,
                    modifier = Modifier.size(88.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Tocar/Pausar",
                            tint = onAccent,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(68.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Próxima",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleMediaContent(
    idleApp: AppInfo?,
    defaultMusicSource: String,
    useOemIcons: Boolean,
    accent: Color,
    onAccent: Color,
    onOpenMusicApp: () -> Unit,
    onPlayIdleApp: (String) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val isNativeMusicIdle = defaultMusicSource == LauncherSettings.NATIVE_MUSIC_TOKEN

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when {
            isNativeMusicIdle -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenMusicApp)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NativeMusicIcon(
                            useOemIcons = useOemIcons,
                            size = 76.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Música",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = (20 * theme.scaleFactor).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        onClick = { onPlayIdleApp(LauncherSettings.NATIVE_MUSIC_TOKEN) },
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier.size(74.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Tocar Música",
                                tint = onAccent,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }
                }
            }
            idleApp == null -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DefaultAlbumArt(
                        accent = accent,
                        modifier = Modifier
                            .size(110.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Nenhuma música tocando",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (18 * theme.scaleFactor).sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
            else -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenMusicApp)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (idleApp.icon != null || useOemIcons) {
                            OemAppIcon(
                                app = idleApp,
                                useOemIcons = useOemIcons,
                                size = 76.dp,
                                modifier = Modifier.clip(RoundedCornerShape(18.dp))
                            )
                        } else {
                            DefaultAlbumArt(
                                accent = accent,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = idleApp.label,
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = (20 * theme.scaleFactor).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        onClick = { onPlayIdleApp(idleApp.packageName) },
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier.size(74.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Tocar",
                                tint = onAccent,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumArtOrFallback(
    mediaState: MediaState,
    customFallbackCoverPath: String?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cachedFile = mediaState.cachedArtworkPath?.takeIf { it.isNotBlank() }?.let { File(it) }
    val customFile = customFallbackCoverPath?.takeIf { it.isNotBlank() }?.let { File(it) }

    when {
        mediaState.albumArt != null -> Image(
            bitmap = mediaState.albumArt.asImageBitmap(),
            contentDescription = "Capa do álbum",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        cachedFile != null && cachedFile.exists() -> AsyncImage(
            model = ImageRequest.Builder(context)
                .data(cachedFile)
                .allowHardware(false)
                .allowRgb565(false)
                .build(),
            contentDescription = "Capa do álbum",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        !mediaState.albumArtUri.isNullOrBlank() -> AsyncImage(
            model = mediaState.albumArtUri,
            contentDescription = "Capa do álbum",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        customFile != null && customFile.exists() -> AsyncImage(
            model = ImageRequest.Builder(context)
                .data(customFile)
                .allowHardware(false)
                .allowRgb565(false)
                .build(),
            contentDescription = "Capa padrão",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        else -> DefaultAlbumArt(accent = accent, modifier = modifier)
    }
}

@Composable
fun DefaultAlbumArt(
    accent: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val baseDark = if (theme.isDark) Color(0xFF1A1F2B) else Color(0xFFE3E8F0)

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = if (theme.isDark) 0.45f else 0.28f),
                    baseDark
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.76f)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color.Black.copy(alpha = 0.28f), radius = radius, center = center)
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = radius * 0.78f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = radius * 0.56f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(color = accent.copy(alpha = 0.75f), radius = radius * 0.30f, center = center)
            drawCircle(color = baseDark, radius = radius * 0.09f, center = center)
        }
    }
}
