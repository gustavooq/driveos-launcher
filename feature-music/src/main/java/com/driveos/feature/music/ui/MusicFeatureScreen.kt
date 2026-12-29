package com.driveos.feature.music.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.driveos.feature.music.model.AppScreen
import com.driveos.feature.music.model.FolderViewMode
import com.driveos.feature.music.model.LibraryTab
import com.driveos.feature.music.ui.screens.LibraryScreen
import com.driveos.feature.music.ui.screens.PermissionScreen
import com.driveos.feature.music.ui.screens.PlayerScreen

enum class MusicEntryScreen {
    AUTO,
    PLAYER,
    LIBRARY
}

internal object MusicPermissionHelper {
    fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching { context.startActivity(intent) }
    }

    fun findActivity(context: Context): Activity? {
        var current = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}

@Composable
fun MusicFeatureScreen(
    entryScreen: MusicEntryScreen = MusicEntryScreen.AUTO,
    playerFontScale: Float = 1.0f,
    onBackToLauncher: () -> Unit,
    onOpenMusicSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel: MusicFeatureViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val requiredPermission = remember { MusicPermissionHelper.requiredAudioPermission() }
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestedOnce = true
        viewModel.onPermissionStatus(granted)
    }

    LaunchedEffect(Unit) {
        viewModel.ensurePlaybackConnected()
        viewModel.onPermissionStatus(MusicPermissionHelper.hasAudioPermission(context))
    }

    LaunchedEffect(entryScreen) {
        viewModel.applyEntryScreen(entryScreen)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionStatus(MusicPermissionHelper.hasAudioPermission(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!state.hasPermission) {
        BackHandler(onBack = onBackToLauncher)
        val activity = remember(context) { MusicPermissionHelper.findActivity(context) }
        val showSettingsButton = permissionRequestedOnce && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, requiredPermission)

        PermissionScreen(
            showSettingsButton = showSettingsButton,
            onRequestPermission = {
                permissionRequestedOnce = true
                permissionLauncher.launch(requiredPermission)
            },
            onOpenSettings = { MusicPermissionHelper.openAppSettings(context) },
            onBackToLauncher = onBackToLauncher
        )
        return
    }

    when (state.currentScreen) {
        AppScreen.PLAYER -> {
            BackHandler {
                viewModel.navigateTo(AppScreen.LIBRARY)
            }
            val queueTracks = remember(state.playback.queueTrackIds, state.allRawTracks) {
                viewModel.tracksForQueue(state.playback.queueTrackIds)
            }
            PlayerScreen(
                state = state,
                queueTracks = queueTracks,
                playerFontScale = playerFontScale,
                onBackToLibrary = { viewModel.navigateTo(AppScreen.LIBRARY) },
                onBackToLauncher = onBackToLauncher,
                onOpenSettings = onOpenMusicSettings,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onPreviousFolder = viewModel::skipToPreviousFolder,
                onNextFolder = viewModel::skipToNextFolder,
                onSeekTo = viewModel::seekTo,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onJumpToQueueIndex = viewModel::jumpToQueueIndex
            )
        }

        AppScreen.LIBRARY -> {
            BackHandler {
                when {
                    state.isSearchOpen -> viewModel.closeSearch()
                    state.drillDown != null -> viewModel.closeDrillDown()
                    state.libraryTab == LibraryTab.FOLDERS &&
                        state.settings.folderViewMode == FolderViewMode.TREE &&
                        state.treePath.isNotEmpty() -> {
                        viewModel.jumpToTreeDepth(state.treePath.size - 1)
                    }
                    else -> onBackToLauncher()
                }
            }
            LibraryScreen(
                state = state,
                onSelectTab = viewModel::selectLibraryTab,
                onBackToLauncher = onBackToLauncher,
                onOpenSettings = onOpenMusicSettings,
                onOpenPlayer = { viewModel.navigateTo(AppScreen.PLAYER) },
                onSearchChange = viewModel::updateSearchQuery,
                onToggleSearch = viewModel::toggleSearch,
                onCloseSearch = viewModel::closeSearch,
                onCycleSort = viewModel::cycleSortOrder,
                onOpenDrillDown = viewModel::openDrillDown,
                onCloseDrillDown = viewModel::closeDrillDown,
                onEnterTreeSegment = viewModel::enterTreeSegment,
                onJumpTreeDepth = viewModel::jumpToTreeDepth,
                onPlayFromContext = viewModel::playFromContext,
                onToggleFavorite = viewModel::toggleFavorite,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext
            )
        }
    }
}
