package com.driveos.feature.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.music.data.LibraryLogic
import com.driveos.feature.music.model.FolderViewMode
import com.driveos.feature.music.model.LibraryDrillDown
import com.driveos.feature.music.model.LibraryTab
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.model.TreeEntry
import com.driveos.feature.music.ui.MusicUiState
import com.driveos.feature.music.ui.components.ArtworkImage
import com.driveos.feature.music.ui.util.TimeFormatter
import kotlinx.coroutines.launch

private fun tabIcon(tab: LibraryTab, selected: Boolean): ImageVector = when (tab) {
    LibraryTab.SONGS -> Icons.Rounded.MusicNote
    LibraryTab.FOLDERS -> Icons.Rounded.Folder
    LibraryTab.ALBUMS -> Icons.Rounded.Album
    LibraryTab.FAVORITES -> if (selected) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
    LibraryTab.ARTISTS -> Icons.Rounded.Person
}

@Composable
fun LibraryScreen(
    state: MusicUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onBackToLauncher: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlayer: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onCycleSort: () -> Unit,
    onOpenDrillDown: (LibraryDrillDown) -> Unit,
    onCloseDrillDown: () -> Unit,
    onEnterTreeSegment: (String) -> Unit,
    onJumpTreeDepth: (Int) -> Unit,
    onPlayFromContext: (List<Track>, Int, String) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = theme.scaleFactor
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .safeDrawingPadding()
    ) {
        val isLargeScreen = maxWidth >= 600.dp
        val isWideTablet = maxWidth >= 840.dp
        val showSideRail = maxWidth >= 520.dp || maxWidth > maxHeight
        val isCompactHeight = maxHeight < 480.dp
        val albumColumns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        val content: @Composable (showMenuButton: Boolean) -> Unit = { showMenuButton ->
            Column(modifier = Modifier.fillMaxSize()) {
                LibraryHeader(
                    title = state.drillDown?.label ?: state.libraryTab.label,
                    isSearchOpen = state.isSearchOpen,
                    searchQuery = state.searchQuery,
                    sortLabel = state.sortOrder.label,
                    isLargeScreen = isLargeScreen,
                    showMenuButton = showMenuButton,
                    showBackButton = state.drillDown != null,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onBackClick = onCloseDrillDown,
                    onSearchChange = onSearchChange,
                    onCloseSearch = onCloseSearch,
                    onCycleSort = onCycleSort
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            color = theme.accent,
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.Center)
                        )
                    } else {
                        LibraryContent(
                            state = state,
                            isLargeScreen = isLargeScreen,
                            albumColumns = albumColumns,
                            onOpenDrillDown = onOpenDrillDown,
                            onEnterTreeSegment = onEnterTreeSegment,
                            onJumpTreeDepth = onJumpTreeDepth,
                            onPlayFromContext = onPlayFromContext,
                            onToggleFavorite = onToggleFavorite
                        )
                    }
                }

                if (state.playback.currentTrackId != null) {
                    MiniPlayerBar(
                        title = state.playback.title,
                        artist = state.playback.artist,
                        contentUri = state.playback.contentUri,
                        artworkUri = state.playback.artworkUri,
                        isPlaying = state.playback.isPlaying,
                        isLargeScreen = isLargeScreen,
                        isCompactHeight = isCompactHeight,
                        progress = if (state.playback.durationMs > 0L) {
                            (state.playback.positionMs.toFloat() / state.playback.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        onClick = onOpenPlayer,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext
                    )
                }
            }
        }

        if (showSideRail) {
            val railWidth = when {
                isWideTablet -> 114.dp
                maxWidth >= 680.dp -> 100.dp
                else -> 84.dp
            }
            Row(modifier = Modifier.fillMaxSize()) {
                OemSideRail(
                    railWidth = railWidth,
                    isCompactHeight = isCompactHeight,
                    selectedTab = state.libraryTab,
                    isSearchActive = state.isSearchOpen || state.searchQuery.isNotBlank(),
                    onBackToLauncher = onBackToLauncher,
                    onToggleSearch = onToggleSearch,
                    onSelectTab = onSelectTab,
                    onOpenSettings = onOpenSettings
                )

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(palette.border.copy(alpha = 0.7f))
                )

                Box(modifier = Modifier.weight(1f)) {
                    content(false)
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(300.dp),
                        drawerContainerColor = palette.surface
                    ) {
                        Column(modifier = Modifier.fillMaxHeight()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = theme.accent,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = theme.onAccent,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Música",
                                        fontFamily = theme.displayFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = (20 * s).coerceAtMost(24f).sp,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "${state.visibleTracks.size} faixas locais",
                                        fontFamily = theme.uiFont,
                                        fontSize = (12 * s).coerceAtMost(15f).sp,
                                        color = palette.textSecondary
                                    )
                                }
                            }

                            HorizontalDivider(color = palette.border.copy(alpha = 0.65f))

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Spacer(modifier = Modifier.height(8.dp))

                                OemDrawerItem(
                                    label = "Painel",
                                    icon = Icons.Rounded.GridView,
                                    selected = false,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        onBackToLauncher()
                                    }
                                )

                                OemDrawerItem(
                                    label = "Buscar",
                                    icon = Icons.Rounded.Search,
                                    selected = state.isSearchOpen || state.searchQuery.isNotBlank(),
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        onToggleSearch()
                                    }
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    color = palette.border.copy(alpha = 0.5f)
                                )

                                LibraryTab.entries.forEach { tab ->
                                    val selected = state.libraryTab == tab
                                    OemDrawerItem(
                                        label = tab.label,
                                        icon = tabIcon(tab, selected),
                                        selected = selected,
                                        badgeCount = if (tab == LibraryTab.FAVORITES && state.favoriteIds.isNotEmpty()) {
                                            state.favoriteIds.size
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            onSelectTab(tab)
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = palette.border.copy(alpha = 0.65f)
                            )

                            OemDrawerItem(
                                label = "Configurações",
                                icon = Icons.Rounded.Settings,
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    onOpenSettings()
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            ) {
                content(true)
            }
        }
    }
}

@Composable
private fun OemSideRail(
    railWidth: Dp,
    isCompactHeight: Boolean,
    selectedTab: LibraryTab,
    isSearchActive: Boolean,
    onBackToLauncher: () -> Unit,
    onToggleSearch: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenSettings: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(palette.surface)
            .padding(vertical = if (isCompactHeight) 6.dp else 10.dp, horizontal = if (isCompactHeight) 6.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Prominent launcher return button pinned at top of OEM side rail
        Surface(
            onClick = onBackToLauncher,
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isCompactHeight) 44.dp else 56.dp)
        ) {
            Column(
                modifier = Modifier.padding(vertical = if (isCompactHeight) 5.dp else 7.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = "Painel",
                    tint = theme.accent,
                    modifier = Modifier.size(if (isCompactHeight) 20.dp else 24.dp)
                )
                Text(
                    text = "Painel",
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = ((if (isCompactHeight) 10 else 11) * theme.scaleFactor).coerceAtMost(14f).sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isCompactHeight) 5.dp else 7.dp),
            color = palette.border.copy(alpha = 0.65f)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 4.dp)
        ) {
            OemRailButton(
                label = "Buscar",
                icon = Icons.Rounded.Search,
                selected = isSearchActive,
                isCompactHeight = isCompactHeight,
                onClick = onToggleSearch
            )

            LibraryTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                OemRailButton(
                    label = tab.label,
                    icon = tabIcon(tab, selected),
                    selected = selected,
                    isCompactHeight = isCompactHeight,
                    onClick = { onSelectTab(tab) }
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isCompactHeight) 5.dp else 7.dp),
            color = palette.border.copy(alpha = 0.65f)
        )

        OemRailButton(
            label = "Config.",
            icon = Icons.Rounded.Settings,
            selected = false,
            isCompactHeight = isCompactHeight,
            onClick = onOpenSettings
        )
    }
}

@Composable
private fun OemRailButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    isCompactHeight: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val bgColor = if (selected) theme.accentSoft else Color.Transparent
    val borderStroke = if (selected) {
        BorderStroke(1.dp, theme.accent.copy(alpha = 0.48f))
    } else {
        null
    }
    val iconTint = if (selected) theme.accent else palette.textSecondary
    val textColor = if (selected) palette.textPrimary else palette.textSecondary

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (isCompactHeight) 44.dp else 54.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isCompactHeight) 44.dp else 54.dp)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(3.5.dp)
                        .height(if (isCompactHeight) 22.dp else 28.dp)
                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                        .background(theme.accent)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(vertical = if (isCompactHeight) 4.dp else 6.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(if (isCompactHeight) 20.dp else 24.dp)
                )
                Text(
                    text = label,
                    fontFamily = theme.uiFont,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = ((if (isCompactHeight) 10 else 11) * theme.scaleFactor).coerceAtMost(14f).sp,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OemDrawerItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int? = null,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) theme.accentSoft else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, theme.accent.copy(alpha = 0.42f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .heightIn(min = 52.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) theme.accent else palette.textSecondary,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = label,
                fontFamily = theme.uiFont,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = (15 * theme.scaleFactor).coerceAtMost(19f).sp,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (badgeCount != null) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = palette.surfaceElevated,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text(
                        text = badgeCount.toString(),
                        fontFamily = theme.numericFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    title: String,
    isSearchOpen: Boolean,
    searchQuery: String,
    sortLabel: String,
    isLargeScreen: Boolean,
    showMenuButton: Boolean,
    showBackButton: Boolean,
    onMenuClick: () -> Unit,
    onBackClick: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onCycleSort: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = theme.scaleFactor

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isLargeScreen) 20.dp else 14.dp,
                vertical = if (isLargeScreen) 12.dp else 10.dp
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val navBtnSize = if (isLargeScreen) 52.dp else 46.dp
            val navIconSize = if (isLargeScreen) 28.dp else 24.dp

            when {
                showBackButton -> {
                    Surface(
                        onClick = onBackClick,
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.size(navBtnSize)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Voltar",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(navIconSize)
                            )
                        }
                    }
                }
                showMenuButton -> {
                    Surface(
                        onClick = onMenuClick,
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.size(navBtnSize)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Menu,
                                contentDescription = "Menu",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(navIconSize)
                            )
                        }
                    }
                }
            }

            Text(
                text = title,
                fontFamily = theme.displayFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = ((if (isLargeScreen) 24 else 20) * s).coerceAtMost(30f).sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Surface(
                onClick = onCycleSort,
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.heightIn(min = if (isLargeScreen) 48.dp else 42.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (isLargeScreen) 16.dp else 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(if (isLargeScreen) 22.dp else 20.dp)
                    )
                    Text(
                        text = sortLabel,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (14 * s).coerceAtMost(18f).sp,
                        color = palette.textPrimary
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isSearchOpen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                textStyle = TextStyle(
                    fontFamily = theme.uiFont,
                    fontSize = (15 * s).coerceAtMost(19f).sp,
                    color = palette.textPrimary
                ),
                placeholder = {
                    Text(
                        text = "Buscar música, artista, álbum ou pasta...",
                        fontFamily = theme.uiFont,
                        fontSize = (14 * s).coerceAtMost(18f).sp,
                        color = palette.textTertiary
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(if (isLargeScreen) 24.dp else 22.dp)
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = onCloseSearch,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Fechar busca",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(if (isLargeScreen) 24.dp else 22.dp)
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = theme.accent,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface,
                    focusedBorderColor = theme.accent,
                    unfocusedBorderColor = palette.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }
    }
}

@Composable
private fun LibraryContent(
    state: MusicUiState,
    isLargeScreen: Boolean,
    albumColumns: Int,
    onOpenDrillDown: (LibraryDrillDown) -> Unit,
    onEnterTreeSegment: (String) -> Unit,
    onJumpTreeDepth: (Int) -> Unit,
    onPlayFromContext: (List<Track>, Int, String) -> Unit,
    onToggleFavorite: (Long) -> Unit
) {
    val palette = LocalDriveOsTheme.current.palette
    val query = state.searchQuery
    val drillDown = state.drillDown

    if (drillDown != null) {
        val contextTracks = remember(state.visibleTracks, drillDown, query, state.sortOrder, state.settings) {
            val base = when (drillDown) {
                is LibraryDrillDown.Folder -> state.visibleTracks.filter { it.folderPath == drillDown.path }
                is LibraryDrillDown.Album -> state.visibleTracks.filter { it.album == drillDown.name }
                is LibraryDrillDown.Artist -> state.visibleTracks.filter { it.artist == drillDown.name }
            }
            val filtered = LibraryLogic.filterTracks(base, state.settings, query = query)
            LibraryLogic.sortTracks(filtered, state.sortOrder)
        }
        val contextLabel = when (drillDown) {
            is LibraryDrillDown.Folder -> "Pasta: ${drillDown.label}"
            is LibraryDrillDown.Album -> "Álbum: ${drillDown.label}"
            is LibraryDrillDown.Artist -> "Artista: ${drillDown.label}"
        }
        TrackList(
            tracks = contextTracks,
            currentTrackId = state.playback.currentTrackId,
            favoriteIds = state.favoriteIds,
            isLargeScreen = isLargeScreen,
            emptyMessage = "Nenhuma música encontrada aqui.",
            onTrackClick = { idx -> onPlayFromContext(contextTracks, idx, contextLabel) },
            onToggleFavorite = onToggleFavorite
        )
        return
    }

    when (state.libraryTab) {
        LibraryTab.SONGS -> {
            val tracks = remember(state.visibleTracks, query, state.sortOrder, state.settings) {
                val filtered = LibraryLogic.filterTracks(state.visibleTracks, state.settings, query = query)
                LibraryLogic.sortTracks(filtered, state.sortOrder)
            }
            TrackList(
                tracks = tracks,
                currentTrackId = state.playback.currentTrackId,
                favoriteIds = state.favoriteIds,
                isLargeScreen = isLargeScreen,
                emptyMessage = "Nenhuma música encontrada com os filtros atuais.",
                onTrackClick = { idx -> onPlayFromContext(tracks, idx, "Todas as músicas") },
                onToggleFavorite = onToggleFavorite
            )
        }

        LibraryTab.FAVORITES -> {
            val favTracks = remember(state.visibleTracks, state.favoriteIds, query, state.sortOrder, state.settings) {
                val filtered = LibraryLogic.filterTracks(
                    tracks = state.visibleTracks,
                    settings = state.settings,
                    query = query,
                    favoritesOnly = true,
                    favoriteIds = state.favoriteIds
                )
                LibraryLogic.sortTracks(filtered, state.sortOrder)
            }
            TrackList(
                tracks = favTracks,
                currentTrackId = state.playback.currentTrackId,
                favoriteIds = state.favoriteIds,
                isLargeScreen = isLargeScreen,
                emptyMessage = "Nenhuma música favorita ainda.\nToque no coração ao lado de uma faixa.",
                onTrackClick = { idx -> onPlayFromContext(favTracks, idx, "Favoritos") },
                onToggleFavorite = onToggleFavorite
            )
        }

        LibraryTab.FOLDERS -> {
            val normQ = remember(query) { LibraryLogic.normalizeForSearch(query) }
            val filteredFolders = remember(state.visibleFolders, normQ) {
                if (normQ.isEmpty()) state.visibleFolders
                else state.visibleFolders.filter {
                    LibraryLogic.normalizeForSearch(it.name).contains(normQ) ||
                        LibraryLogic.normalizeForSearch(it.path).contains(normQ)
                }
            }

            if (state.settings.folderViewMode == FolderViewMode.DIRECT) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = if (isLargeScreen) 20.dp else 14.dp,
                        vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredFolders.isEmpty()) {
                        item { EmptyStateText("Nenhuma pasta encontrada.") }
                    }
                    items(filteredFolders, key = { "${it.storageLabel}|${it.path}" }) { folder ->
                        FolderRow(
                            title = folder.name,
                            subtitle = "${folder.trackCount} faixas • ${folder.path}",
                            isPrimary = true,
                            isLargeScreen = isLargeScreen,
                            onClick = { onOpenDrillDown(LibraryDrillDown.Folder(folder.path, folder.name)) }
                        )
                    }
                }
            } else {
                val entries = remember(filteredFolders, state.treePath) {
                    LibraryLogic.buildTreeEntries(filteredFolders, state.treePath)
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = if (isLargeScreen) 20.dp else 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BreadcrumbChip(
                            label = "Início",
                            selected = state.treePath.isEmpty(),
                            onClick = { onJumpTreeDepth(0) }
                        )
                        state.treePath.forEachIndexed { idx, segment ->
                            Text("/", color = palette.textTertiary)
                            BreadcrumbChip(
                                label = segment,
                                selected = idx == state.treePath.lastIndex,
                                onClick = { onJumpTreeDepth(idx + 1) }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            horizontal = if (isLargeScreen) 20.dp else 14.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (entries.isEmpty()) {
                            item { EmptyStateText("Nenhuma pasta encontrada.") }
                        }
                        items(entries) { entry ->
                            when (entry) {
                                is TreeEntry.DirectoryNode -> FolderRow(
                                    title = entry.segment,
                                    subtitle = "${entry.folderCount} pasta(s) • ${entry.trackCount} faixas",
                                    isPrimary = false,
                                    isLargeScreen = isLargeScreen,
                                    onClick = { onEnterTreeSegment(entry.segment) }
                                )
                                is TreeEntry.LeafFolderNode -> FolderRow(
                                    title = entry.folder.name,
                                    subtitle = "${entry.folder.trackCount} faixas",
                                    isPrimary = true,
                                    isLargeScreen = isLargeScreen,
                                    onClick = {
                                        onOpenDrillDown(
                                            LibraryDrillDown.Folder(entry.folder.path, entry.folder.name)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        LibraryTab.ALBUMS -> {
            val theme = LocalDriveOsTheme.current
            val s = theme.scaleFactor
            val normQ = remember(query) { LibraryLogic.normalizeForSearch(query) }
            val filteredAlbums = remember(state.albums, normQ) {
                if (normQ.isEmpty()) state.albums
                else state.albums.filter {
                    LibraryLogic.normalizeForSearch(it.name).contains(normQ) ||
                        LibraryLogic.normalizeForSearch(it.artist).contains(normQ)
                }
            }
            if (filteredAlbums.isEmpty()) {
                EmptyStateText("Nenhum álbum encontrado.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(albumColumns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(if (isLargeScreen) 20.dp else 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(filteredAlbums, key = { it.name }) { album ->
                        Surface(
                            onClick = { onOpenDrillDown(LibraryDrillDown.Album(album.name)) },
                            shape = RoundedCornerShape(20.dp),
                            color = palette.surface,
                            border = BorderStroke(palette.cardBorderWidth, palette.border)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                ArtworkImage(
                                    contentUri = album.sampleContentUri,
                                    artworkUri = album.sampleArtworkUri,
                                    contentDescription = album.name,
                                    shape = RoundedCornerShape(14.dp),
                                    iconSize = if (isLargeScreen) 48.dp else 38.dp,
                                    sizePx = 384,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = album.name,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = ((if (isLargeScreen) 15 else 14) * s).coerceAtMost(19f).sp,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${album.artist} • ${album.trackCount}",
                                    fontFamily = theme.uiFont,
                                    fontSize = (12 * s).coerceAtMost(16f).sp,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        LibraryTab.ARTISTS -> {
            val theme = LocalDriveOsTheme.current
            val s = theme.scaleFactor
            val normQ = remember(query) { LibraryLogic.normalizeForSearch(query) }
            val filteredArtists = remember(state.artists, normQ) {
                if (normQ.isEmpty()) state.artists
                else state.artists.filter { LibraryLogic.normalizeForSearch(it.name).contains(normQ) }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = if (isLargeScreen) 20.dp else 14.dp,
                    vertical = 8.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredArtists.isEmpty()) {
                    item { EmptyStateText("Nenhum artista encontrado.") }
                }
                items(filteredArtists, key = { it.name }) { artist ->
                    Surface(
                        onClick = { onOpenDrillDown(LibraryDrillDown.Artist(artist.name)) },
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(palette.cardBorderWidth, palette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = if (isLargeScreen) 78.dp else 68.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isLargeScreen) 54.dp else 46.dp)
                                    .clip(CircleShape)
                                    .background(theme.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = theme.accent,
                                    modifier = Modifier.size(if (isLargeScreen) 30.dp else 26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.name,
                                    fontFamily = theme.uiFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = ((if (isLargeScreen) 16 else 15) * s).coerceAtMost(21f).sp,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${artist.trackCount} músicas",
                                    fontFamily = theme.uiFont,
                                    fontSize = (13 * s).coerceAtMost(17f).sp,
                                    color = palette.textSecondary
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = palette.textTertiary,
                                modifier = Modifier.size(if (isLargeScreen) 28.dp else 24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) theme.accentSoft else palette.surface,
        border = BorderStroke(
            1.dp,
            if (selected) theme.accent.copy(alpha = 0.55f) else palette.border
        )
    ) {
        Text(
            text = label,
            fontFamily = theme.uiFont,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = (13 * theme.scaleFactor).coerceAtMost(17f).sp,
            color = if (selected) theme.accent else palette.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    isLargeScreen: Boolean,
    emptyMessage: String,
    onTrackClick: (Int) -> Unit,
    onToggleFavorite: (Long) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = theme.scaleFactor
    val favColor = if (theme.isDark) Color(0xFFFF6B8A) else Color(0xFFD92652)

    if (tracks.isEmpty()) {
        EmptyStateText(emptyMessage)
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = if (isLargeScreen) 18.dp else 12.dp,
            vertical = 8.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isLargeScreen) 8.dp else 6.dp)
    ) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            val isCurrent = track.id == currentTrackId
            val isFav = track.id in favoriteIds
            Surface(
                onClick = { onTrackClick(index) },
                shape = RoundedCornerShape(18.dp),
                color = if (isCurrent) theme.accentSoft else Color.Transparent,
                border = if (isCurrent) {
                    BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f))
                } else {
                    null
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (isLargeScreen) 76.dp else 66.dp)
                        .padding(
                            horizontal = if (isLargeScreen) 14.dp else 10.dp,
                            vertical = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isLargeScreen) 14.dp else 12.dp)
                ) {
                    ArtworkImage(
                        contentUri = track.contentUri,
                        artworkUri = track.artworkUri,
                        contentDescription = track.title,
                        shape = RoundedCornerShape(14.dp),
                        iconSize = if (isLargeScreen) 28.dp else 24.dp,
                        sizePx = 192,
                        modifier = Modifier.size(if (isLargeScreen) 56.dp else 50.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = ((if (isLargeScreen) 16 else 15) * s).coerceAtMost(20f).sp,
                            color = if (isCurrent) theme.accent else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            fontFamily = theme.uiFont,
                            fontSize = ((if (isLargeScreen) 13 else 12) * s).coerceAtMost(17f).sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = TimeFormatter.formatDuration(track.durationMs),
                        fontFamily = theme.numericFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (if (isLargeScreen) 16 else 14).sp,
                        color = palette.textSecondary
                    )
                    IconButton(
                        onClick = { onToggleFavorite(track.id) },
                        modifier = Modifier.size(if (isLargeScreen) 52.dp else 46.dp)
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favoritar",
                            tint = if (isFav) favColor else palette.textTertiary,
                            modifier = Modifier.size(if (isLargeScreen) 28.dp else 24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(
    title: String,
    subtitle: String,
    isPrimary: Boolean,
    isLargeScreen: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = theme.scaleFactor

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(palette.cardBorderWidth, palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isLargeScreen) 78.dp else 68.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isLargeScreen) 54.dp else 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isPrimary) theme.accentSoft else palette.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(if (isLargeScreen) 30.dp else 26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = ((if (isLargeScreen) 16 else 15) * s).coerceAtMost(21f).sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontFamily = theme.uiFont,
                    fontSize = (13 * s).coerceAtMost(17f).sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(if (isLargeScreen) 28.dp else 24.dp)
            )
        }
    }
}

@Composable
private fun MiniPlayerBar(
    title: String,
    artist: String,
    contentUri: String?,
    artworkUri: String?,
    isPlaying: Boolean,
    isLargeScreen: Boolean,
    isCompactHeight: Boolean,
    progress: Float,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val s = theme.scaleFactor

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isLargeScreen && !isCompactHeight) 20.dp else 12.dp,
                vertical = if (isCompactHeight) 6.dp else if (isLargeScreen) 10.dp else 8.dp
            )
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isLargeScreen && !isCompactHeight) 16.dp else 12.dp,
                        vertical = if (isCompactHeight) 7.dp else 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ArtworkImage(
                    contentUri = contentUri,
                    artworkUri = artworkUri,
                    contentDescription = title,
                    shape = RoundedCornerShape(12.dp),
                    iconSize = if (isLargeScreen) 26.dp else 22.dp,
                    sizePx = 192,
                    modifier = Modifier.size(if (isLargeScreen) 54.dp else 46.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.ifBlank { "Reproduzindo" },
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = ((if (isLargeScreen) 16 else 14) * s).coerceAtMost(20f).sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist,
                        fontFamily = theme.uiFont,
                        fontSize = (13 * s).coerceAtMost(17f).sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = theme.accent,
                    modifier = Modifier.size(if (isLargeScreen) 52.dp else 46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Tocar",
                            tint = theme.onAccent,
                            modifier = Modifier.size(if (isLargeScreen) 30.dp else 26.dp)
                        )
                    }
                }
                Surface(
                    onClick = onSkipNext,
                    shape = CircleShape,
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(if (isLargeScreen) 50.dp else 44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Próxima",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(if (isLargeScreen) 28.dp else 24.dp)
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = theme.accent,
                trackColor = palette.border.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun EmptyStateText(message: String) {
    val theme = LocalDriveOsTheme.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            fontFamily = theme.uiFont,
            fontSize = (15 * theme.scaleFactor).coerceAtMost(19f).sp,
            color = theme.palette.textSecondary
        )
    }
}
