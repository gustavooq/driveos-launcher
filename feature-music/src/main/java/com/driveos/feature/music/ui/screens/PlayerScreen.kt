package com.driveos.feature.music.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.core.ui.theme.contrastingTextColor
import com.driveos.feature.music.model.RepeatMode
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.ui.MusicUiState
import com.driveos.feature.music.ui.components.ArtworkImage
import com.driveos.feature.music.ui.util.TimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    state: MusicUiState,
    queueTracks: List<Track>,
    playerFontScale: Float = 1.0f,
    onBackToLibrary: () -> Unit,
    onBackToLauncher: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onPreviousFolder: () -> Unit = {},
    onNextFolder: () -> Unit = {}
) {
    val view = LocalView.current
    DisposableEffect(view, state.settings.keepScreenOnInPlayer) {
        val prev = view.keepScreenOn
        view.keepScreenOn = state.settings.keepScreenOnInPlayer
        onDispose {
            view.keepScreenOn = prev
        }
    }

    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = (theme.scaleFactor * playerFontScale).coerceIn(0.82f, 1.28f)
    val isDark = theme.isDark

    var showQueueSheet by remember { mutableStateOf(false) }

    val playback = state.playback
    val useGradient = state.settings.albumGradientInPlayer && state.playerAccentColor != null
    val baseBg = palette.background
    val topGradientColor = remember(state.playerAccentColor, isDark, baseBg) {
        val raw = state.playerAccentColor?.let(::Color) ?: baseBg
        if (isDark) {
            val darkAnchor = Color(0xFF0A0C10)
            var fraction = 0.70f
            var blended = lerp(raw, darkAnchor, fraction)
            while (blended.luminance() > 0.10f && fraction < 1f) {
                fraction = (fraction + 0.06f).coerceAtMost(1f)
                blended = lerp(raw, darkAnchor, fraction)
            }
            blended
        } else {
            lerp(raw, Color.White, 0.72f)
        }
    }

    val bgBrush = if (useGradient) {
        Brush.verticalGradient(
            0f to topGradientColor,
            0.78f to baseBg,
            1f to baseBg
        )
    } else {
        Brush.verticalGradient(listOf(baseBg, baseBg))
    }

    val onMain = if (useGradient && isDark) Color.White else palette.textPrimary
    val onSub = if (useGradient && isDark) Color.White.copy(alpha = 0.78f) else palette.textSecondary
    val playBg = if (useGradient && isDark) Color.White else theme.accent
    val playFg = contrastingTextColor(playBg)
    val favColor = if (isDark) Color(0xFFFF6B8A) else Color(0xFFD92652)
    val oemControlBg = if (useGradient && isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        palette.surface.copy(alpha = 0.92f)
    }
    val oemControlBorder = BorderStroke(
        1.dp,
        if (useGradient && isDark) Color.White.copy(alpha = 0.18f) else palette.border
    )
    val activeToggleBg = if (useGradient && isDark) theme.accent else theme.accentSoft
    val activeToggleBorder = BorderStroke(1.dp, theme.accent.copy(alpha = if (useGradient && isDark) 1f else 0.55f))
    val activeToggleTint = if (useGradient && isDark) theme.onAccent else theme.accent

    val isFav = playback.currentTrackId?.let { it in state.favoriteIds } == true
    val title = playback.title.ifBlank { "Nenhuma música selecionada" }
    val artist = playback.artist.ifBlank { "Escolha uma faixa na biblioteca" }

    var isDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    val durationMs = playback.durationMs.coerceAtLeast(0L)
    val sliderMax = durationMs.toFloat().coerceAtLeast(1f)
    val sliderValue = if (isDragging) dragPosition else playback.positionMs.toFloat().coerceIn(0f, sliderMax)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .safeDrawingPadding()
    ) {
        val isLargeScreen = maxWidth >= 600.dp
        val isLandscapeCar = maxWidth > maxHeight
        val isCompactHeight = maxHeight < 480.dp
        val isCompactWidth = maxWidth < 760.dp
        val isCompact = isCompactHeight || isCompactWidth
        val topBtnSize = if (isCompactHeight) 42.dp else if (isLargeScreen) 50.dp else 46.dp
        val topIconSize = if (isCompactHeight) 20.dp else if (isLargeScreen) 24.dp else 22.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // OEM Top Bar: Back to Library + Quick Painel | Context Pill | Queue + Settings Gear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isCompact) 14.dp else 24.dp,
                        vertical = if (isCompactHeight) 6.dp else 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
            ) {
                Surface(
                    onClick = onBackToLibrary,
                    shape = RoundedCornerShape(14.dp),
                    color = oemControlBg,
                    border = oemControlBorder,
                    modifier = Modifier.size(topBtnSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar para Biblioteca",
                            tint = onMain,
                            modifier = Modifier.size(topIconSize)
                        )
                    }
                }

                Surface(
                    onClick = onBackToLauncher,
                    shape = RoundedCornerShape(14.dp),
                    color = oemControlBg,
                    border = oemControlBorder,
                    modifier = Modifier.height(topBtnSize)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = "Painel",
                            tint = onMain,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Painel",
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (13 * s).coerceAtMost(17f).sp,
                            color = onMain,
                            maxLines = 1
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = oemControlBg,
                        border = oemControlBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 18.dp, vertical = if (isCompactHeight) 4.dp else 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!isCompactHeight) {
                                Text(
                                    text = "TOCANDO DE",
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.2.sp,
                                    color = onSub
                                )
                            }
                            Text(
                                text = state.contextLabel,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = (13 * s).coerceAtMost(17f).sp,
                                color = onMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    onClick = { showQueueSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = oemControlBg,
                    border = oemControlBorder,
                    modifier = Modifier.size(topBtnSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Fila de reprodução",
                            tint = onMain,
                            modifier = Modifier.size(topIconSize)
                        )
                    }
                }

                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    color = oemControlBg,
                    border = oemControlBorder,
                    modifier = Modifier.size(topBtnSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Configurações de música",
                            tint = onMain,
                            modifier = Modifier.size(topIconSize)
                        )
                    }
                }
            }

            if (isLandscapeCar) {
                val secBtnSize = if (isCompact) 44.dp else 54.dp
                val secIconSize = if (isCompact) 22.dp else 26.dp
                val skipBtnSize = if (isCompact) 54.dp else 66.dp
                val skipIconSize = if (isCompact) 30.dp else 36.dp
                val playBtnSize = if (isCompact) 66.dp else 82.dp
                val playIconSize = if (isCompact) 36.dp else 44.dp
                val favBtnSize = if (isCompact) 48.dp else 56.dp
                val favIconSize = if (isCompact) 24.dp else 28.dp

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isCompact) 16.dp else 28.dp,
                            vertical = if (isCompactHeight) 4.dp else 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 18.dp else 28.dp)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        val artCap = if (isCompactHeight) 260.dp else 340.dp
                        val artSize = minOf(maxWidth, maxHeight, artCap)
                        Surface(
                            shape = RoundedCornerShape(if (isCompact) 20.dp else 28.dp),
                            border = BorderStroke(1.dp, onMain.copy(alpha = 0.14f)),
                            color = Color.Transparent,
                            modifier = Modifier.size(artSize)
                        ) {
                            ArtworkImage(
                                contentUri = playback.contentUri,
                                artworkUri = playback.artworkUri,
                                contentDescription = title,
                                shape = RoundedCornerShape(if (isCompact) 20.dp else 28.dp),
                                iconSize = if (isCompact) 56.dp else 80.dp,
                                sizePx = 768,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.62f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(
                            if (isCompactHeight) 8.dp else 14.dp,
                            Alignment.CenterVertically
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontFamily = theme.displayFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = ((if (isCompactHeight) 21 else 26) * s).coerceAtMost(32f).sp,
                                    color = onMain,
                                    maxLines = if (isCompactHeight) 1 else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = artist,
                                    fontFamily = theme.uiFont,
                                    fontSize = ((if (isCompactHeight) 14 else 17) * s).coerceAtMost(20f).sp,
                                    color = onSub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = { playback.currentTrackId?.let(onToggleFavorite) },
                                enabled = playback.currentTrackId != null,
                                shape = RoundedCornerShape(14.dp),
                                color = oemControlBg,
                                border = oemControlBorder,
                                modifier = Modifier.size(favBtnSize)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favoritar",
                                        tint = if (isFav) favColor else onSub,
                                        modifier = Modifier.size(favIconSize)
                                    )
                                }
                            }
                        }

                        Column {
                            Slider(
                                value = sliderValue,
                                valueRange = 0f..sliderMax,
                                onValueChange = {
                                    isDragging = true
                                    dragPosition = it
                                },
                                onValueChangeFinished = {
                                    onSeekTo(dragPosition.toLong())
                                    isDragging = false
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = playBg,
                                    activeTrackColor = playBg,
                                    inactiveTrackColor = onSub.copy(alpha = 0.28f)
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = TimeFormatter.formatDuration(sliderValue.toLong()),
                                    fontFamily = theme.numericFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompactHeight) 14.sp else 16.sp,
                                    color = onSub
                                )
                                Text(
                                    text = TimeFormatter.formatDuration(durationMs),
                                    fontFamily = theme.numericFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompactHeight) 14.sp else 16.sp,
                                    color = onSub
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onToggleShuffle,
                                shape = CircleShape,
                                color = if (playback.shuffleEnabled) activeToggleBg else oemControlBg,
                                border = if (playback.shuffleEnabled) activeToggleBorder else oemControlBorder,
                                modifier = Modifier.size(secBtnSize)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Aleatório",
                                        tint = if (playback.shuffleEnabled) activeToggleTint else onSub,
                                        modifier = Modifier.size(secIconSize)
                                    )
                                }
                            }

                            Surface(
                                onClick = onSkipPrevious,
                                shape = CircleShape,
                                color = oemControlBg,
                                border = oemControlBorder,
                                modifier = Modifier.size(skipBtnSize)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = "Anterior",
                                        tint = onMain,
                                        modifier = Modifier.size(skipIconSize)
                                    )
                                }
                            }

                            Surface(
                                onClick = onTogglePlayPause,
                                shape = CircleShape,
                                color = playBg,
                                modifier = Modifier.size(playBtnSize)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playback.isPlaying) "Pausar" else "Tocar",
                                        tint = playFg,
                                        modifier = Modifier.size(playIconSize)
                                    )
                                }
                            }

                            Surface(
                                onClick = onSkipNext,
                                shape = CircleShape,
                                color = oemControlBg,
                                border = oemControlBorder,
                                modifier = Modifier.size(skipBtnSize)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Próxima",
                                        tint = onMain,
                                        modifier = Modifier.size(skipIconSize)
                                    )
                                }
                            }

                            Surface(
                                onClick = onCycleRepeat,
                                shape = CircleShape,
                                color = if (playback.repeatMode != RepeatMode.OFF) activeToggleBg else oemControlBg,
                                border = if (playback.repeatMode != RepeatMode.OFF) activeToggleBorder else oemControlBorder,
                                modifier = Modifier.size(secBtnSize)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playback.repeatMode == RepeatMode.ONE) {
                                            Icons.Rounded.RepeatOne
                                        } else {
                                            Icons.Rounded.Repeat
                                        },
                                        contentDescription = "Repetir",
                                        tint = if (playback.repeatMode != RepeatMode.OFF) activeToggleTint else onSub,
                                        modifier = Modifier.size(secIconSize)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onBackToLibrary,
                                shape = RoundedCornerShape(14.dp),
                                color = oemControlBg,
                                border = oemControlBorder,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = if (isCompactHeight) 42.dp else 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (isCompact) 12.dp else 16.dp,
                                        vertical = if (isCompactHeight) 8.dp else 10.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                ) {
                                    Icon(
                                        Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = onMain,
                                        modifier = Modifier.size(if (isCompactHeight) 18.dp else 22.dp)
                                    )
                                    Text(
                                        text = "Escolher Música",
                                        fontFamily = theme.uiFont,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = ((if (isCompactHeight) 13 else 14) * s).coerceAtMost(18f).sp,
                                        color = onMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                onClick = onPreviousFolder,
                                enabled = state.visibleFolders.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                color = oemControlBg,
                                border = oemControlBorder,
                                modifier = Modifier.heightIn(min = if (isCompactHeight) 42.dp else 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (isCompact) 12.dp else 14.dp,
                                        vertical = if (isCompactHeight) 8.dp else 10.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Folder,
                                        contentDescription = "Pasta anterior",
                                        tint = onMain,
                                        modifier = Modifier.size(if (isCompactHeight) 20.dp else 22.dp)
                                    )
                                    Icon(
                                        Icons.Rounded.Remove,
                                        contentDescription = null,
                                        tint = onMain,
                                        modifier = Modifier.size(if (isCompactHeight) 16.dp else 18.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = onNextFolder,
                                enabled = state.visibleFolders.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                color = oemControlBg,
                                border = oemControlBorder,
                                modifier = Modifier.heightIn(min = if (isCompactHeight) 42.dp else 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (isCompact) 12.dp else 14.dp,
                                        vertical = if (isCompactHeight) 8.dp else 10.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Folder,
                                        contentDescription = "Próxima pasta",
                                        tint = onMain,
                                        modifier = Modifier.size(if (isCompactHeight) 20.dp else 22.dp)
                                    )
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = onMain,
                                        modifier = Modifier.size(if (isCompactHeight) 16.dp else 18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val favBtnSize = if (isLargeScreen) 58.dp else 52.dp
                val secBtnSize = if (isLargeScreen) 58.dp else 50.dp
                val skipBtnSize = if (isLargeScreen) 72.dp else 62.dp
                val playBtnSize = if (isLargeScreen) 90.dp else 78.dp

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = if (isLargeScreen) 32.dp else 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(1.dp, onMain.copy(alpha = 0.14f)),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = if (isLargeScreen) 420.dp else 320.dp)
                                .aspectRatio(1f)
                        ) {
                            ArtworkImage(
                                contentUri = playback.contentUri,
                                artworkUri = playback.artworkUri,
                                contentDescription = title,
                                shape = RoundedCornerShape(28.dp),
                                iconSize = if (isLargeScreen) 88.dp else 72.dp,
                                sizePx = 768,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontFamily = theme.displayFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = ((if (isLargeScreen) 26 else 22) * s).coerceAtMost(32f).sp,
                                color = onMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artist,
                                fontFamily = theme.uiFont,
                                fontSize = ((if (isLargeScreen) 18 else 15) * s).coerceAtMost(21f).sp,
                                color = onSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = { playback.currentTrackId?.let(onToggleFavorite) },
                            enabled = playback.currentTrackId != null,
                            shape = RoundedCornerShape(16.dp),
                            color = oemControlBg,
                            border = oemControlBorder,
                            modifier = Modifier.size(favBtnSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favoritar",
                                    tint = if (isFav) favColor else onSub,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Slider(
                        value = sliderValue,
                        valueRange = 0f..sliderMax,
                        onValueChange = {
                            isDragging = true
                            dragPosition = it
                        },
                        onValueChangeFinished = {
                            onSeekTo(dragPosition.toLong())
                            isDragging = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = playBg,
                            activeTrackColor = playBg,
                            inactiveTrackColor = onSub.copy(alpha = 0.28f)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = TimeFormatter.formatDuration(sliderValue.toLong()),
                            fontFamily = theme.numericFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isLargeScreen) 17.sp else 15.sp,
                            color = onSub
                        )
                        Text(
                            text = TimeFormatter.formatDuration(durationMs),
                            fontFamily = theme.numericFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isLargeScreen) 17.sp else 15.sp,
                            color = onSub
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleShuffle,
                            shape = CircleShape,
                            color = if (playback.shuffleEnabled) activeToggleBg else oemControlBg,
                            border = if (playback.shuffleEnabled) activeToggleBorder else oemControlBorder,
                            modifier = Modifier.size(secBtnSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Aleatório",
                                    tint = if (playback.shuffleEnabled) activeToggleTint else onSub,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onSkipPrevious,
                            shape = CircleShape,
                            color = oemControlBg,
                            border = oemControlBorder,
                            modifier = Modifier.size(skipBtnSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Anterior",
                                    tint = onMain,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            color = playBg,
                            modifier = Modifier.size(playBtnSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playback.isPlaying) "Pausar" else "Tocar",
                                    tint = playFg,
                                    modifier = Modifier.size(46.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onSkipNext,
                            shape = CircleShape,
                            color = oemControlBg,
                            border = oemControlBorder,
                            modifier = Modifier.size(skipBtnSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Próxima",
                                    tint = onMain,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onCycleRepeat,
                            shape = CircleShape,
                            color = if (playback.repeatMode != RepeatMode.OFF) activeToggleBg else oemControlBg,
                            border = if (playback.repeatMode != RepeatMode.OFF) activeToggleBorder else oemControlBorder,
                            modifier = Modifier.size(secBtnSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playback.repeatMode == RepeatMode.ONE) {
                                        Icons.Rounded.RepeatOne
                                    } else {
                                        Icons.Rounded.Repeat
                                    },
                                    contentDescription = "Repetir",
                                    tint = if (playback.repeatMode != RepeatMode.OFF) activeToggleTint else onSub,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }

    if (showQueueSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = sheetState,
            containerColor = palette.surfaceElevated,
            contentColor = palette.textPrimary,
            dragHandle = {
                BottomSheetDefaults.DragHandle(color = palette.textTertiary.copy(alpha = 0.5f))
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(
                        text = "Fila de Reprodução",
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (20 * s).coerceAtMost(25f).sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${state.contextLabel} • ${queueTracks.size} faixas",
                        fontFamily = theme.uiFont,
                        fontSize = (13 * s).coerceAtMost(17f).sp,
                        color = palette.textSecondary
                    )
                }
                HorizontalDivider(color = palette.border)

                if (queueTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "A fila está vazia.",
                            fontFamily = theme.uiFont,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                    ) {
                        itemsIndexed(queueTracks, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
                            val isCurrent = index == playback.currentQueueIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJumpToQueueIndex(index)
                                        showQueueSheet = false
                                    }
                                    .background(if (isCurrent) theme.accentSoft else Color.Transparent)
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                ArtworkImage(
                                    contentUri = track.contentUri,
                                    artworkUri = track.artworkUri,
                                    contentDescription = track.title,
                                    shape = RoundedCornerShape(12.dp),
                                    iconSize = 24.dp,
                                    sizePx = 192,
                                    modifier = Modifier.size(50.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        fontFamily = theme.uiFont,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = (15 * s).coerceAtMost(19f).sp,
                                        color = if (isCurrent) theme.accent else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        fontFamily = theme.uiFont,
                                        fontSize = (13 * s).coerceAtMost(16f).sp,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (isCurrent) "Tocando" else TimeFormatter.formatDuration(track.durationMs),
                                    fontFamily = if (isCurrent) theme.uiFont else theme.numericFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (isCurrent) theme.accent else palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
