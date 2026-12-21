package com.driveos.launcher.ui.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.driveos.core.telemetry.FuelType
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.ui.components.OemBottomSheetPanel
import com.driveos.core.ui.components.OemCard
import com.driveos.core.ui.components.OemSectionTitle
import com.driveos.core.ui.components.OemSegmentedControl
import com.driveos.core.ui.components.OemSettingRow
import com.driveos.core.ui.theme.DriveOsPalettes
import com.driveos.core.ui.theme.FontPreset
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.core.ui.theme.ReadingScale
import com.driveos.core.ui.theme.ThemeColorMode
import com.driveos.core.ui.theme.contrastingTextColor
import com.driveos.feature.music.ui.MusicSettingsSection
import com.driveos.feature.obd.service.PermissionSummary
import com.driveos.feature.obd.ui.ObdSettingsSection
import com.driveos.launcher.R
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.ClockAlignment
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.ClockSize
import com.driveos.launcher.data.model.HomeDisplayMode
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.NotificationDiagnosticEntry
import com.driveos.launcher.data.model.PrimaryCardSlot
import com.driveos.launcher.data.model.SecondaryBottomSlot
import com.driveos.launcher.data.model.SecondaryTopSlot
import com.driveos.launcher.ui.components.DefaultAlbumArt
import com.driveos.launcher.ui.components.NativeMusicIcon
import com.driveos.launcher.viewmodel.PermissionsStatus
import com.driveos.launcher.viewmodel.SettingsTab
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    initialTab: SettingsTab,
    settings: LauncherSettings,
    vehicleProfile: UnifiedVehicleProfile,
    permissions: PermissionsStatus,
    obdPermissions: PermissionSummary,
    installedApps: List<AppInfo>,
    diagnosticLogs: List<NotificationDiagnosticEntry>,
    hasDndAccess: Boolean,
    isFetchingHomeLocation: Boolean,
    isFetchingWorkLocation: Boolean,
    homeSavedFeedback: Boolean,
    workSavedFeedback: Boolean,
    onBack: () -> Unit,
    onUseAlbumAccentChange: (Boolean) -> Unit,
    onFixedAccentChange: (Long) -> Unit,
    onUseOemIconsChange: (Boolean) -> Unit,
    onFontPresetChange: (FontPreset) -> Unit,
    onImportFont: (Uri) -> Unit,
    onReadingScaleChange: (ReadingScale) -> Unit,
    onSwapHomeSidesChange: (Boolean) -> Unit,
    onPrimaryCardSlotChange: (PrimaryCardSlot) -> Unit,
    onSecondaryTopSlotChange: (SecondaryTopSlot) -> Unit,
    onSecondaryBottomSlotChange: (SecondaryBottomSlot) -> Unit,
    onClockFormatChange: (ClockFormat) -> Unit,
    onClockAlignmentChange: (ClockAlignment) -> Unit,
    onClockSizeChange: (ClockSize) -> Unit,
    onThemeChange: (String) -> Unit,
    onThemeColorModeChange: (ThemeColorMode) -> Unit,
    onHomeDisplayModeChange: (HomeDisplayMode) -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    onDefaultNavChange: (String) -> Unit,
    onSaveHomeAddress: (String) -> Unit,
    onSaveWorkAddress: (String) -> Unit,
    onUseCurrentLocationHome: () -> Unit,
    onUseCurrentLocationWork: () -> Unit,
    onImportVehicleImage: (Uri) -> Unit,
    onRemoveVehicleImage: () -> Unit,
    onRestoreDefaultVehicleImage: () -> Unit,
    onWelcomeEnabledChange: (Boolean) -> Unit,
    onVehicleNameChange: (String) -> Unit,
    onImportBrandLogo: (Uri) -> Unit,
    onRemoveBrandLogo: () -> Unit,
    onUpdateVehicleMechanical: (
        displacementLiters: Double?,
        fuelType: FuelType?,
        fuelCalibrationPercent: Int?,
        volumetricEfficiency: Double?,
        coolantWarningC: Int?,
        coolantCriticalC: Int?,
        coldEngineRpmLimit: Int?,
        redlineRpm: Int?
    ) -> Unit,
    onDrivingModeBlockPopupsChange: (Boolean) -> Unit,
    onOpenMapsNotificationSettings: () -> Unit,
    onDefaultMusicSourceChange: (String) -> Unit,
    onImportFallbackCover: (Uri) -> Unit,
    onRemoveFallbackCover: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onObdFeedback: (String) -> Unit,
    onSendBugReportEmail: () -> Unit,
    onClearDiagnostics: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    var editingOemTheme by remember { mutableStateOf(false) }
    var showMusicPickerSheet by remember { mutableStateOf(false) }
    var showDiagnosticsSheet by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showMusicPickerSheet -> showMusicPickerSheet = false
            showDiagnosticsSheet -> showDiagnosticsSheet = false
            editingOemTheme -> editingOemTheme = false
            else -> onBack()
        }
    }

    val visibleTabs = remember(permissions.hasAnyMissing) {
        buildList {
            add(SettingsTab.PANEL)
            add(SettingsTab.MUSIC)
            add(SettingsTab.OBD)
            add(SettingsTab.APPEARANCE)
            add(SettingsTab.VEHICLE)
            add(SettingsTab.THEMES)
            add(SettingsTab.INFO)
            if (permissions.hasAnyMissing) {
                add(SettingsTab.PERMISSIONS)
            }
        }
    }

    var selectedTab by remember { mutableStateOf(initialTab) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab
        editingOemTheme = false
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportFont(uri) }

    val vehicleImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportVehicleImage(uri) }

    val brandLogoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBrandLogo(uri) }

    val fallbackCoverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportFallbackCover(uri) }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            val sidebarBg = if (theme.isDark) Color(0xFF12151B) else Color(0xFFE5E9F0)
            Column(
                modifier = Modifier
                    .weight(0.27f)
                    .fillMaxHeight()
                    .background(sidebarBg)
                    .padding(vertical = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar",
                            tint = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Configurações",
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (20 * theme.scaleFactor).coerceAtMost(24f).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    visibleTabs.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val icon = when (tab) {
                            SettingsTab.PANEL -> Icons.Outlined.Dashboard
                            SettingsTab.MUSIC -> Icons.Outlined.LibraryMusic
                            SettingsTab.OBD -> Icons.Outlined.Speed
                            SettingsTab.APPEARANCE -> Icons.Outlined.Palette
                            SettingsTab.VEHICLE -> Icons.Outlined.DirectionsCar
                            SettingsTab.THEMES -> Icons.Outlined.Tune
                            SettingsTab.INFO -> Icons.Outlined.Info
                            SettingsTab.PERMISSIONS -> Icons.Outlined.Security
                        }
                        SidebarNavItem(
                            label = tab.label,
                            icon = icon,
                            selected = isSelected,
                            showDot = tab == SettingsTab.PERMISSIONS && permissions.hasAnyMissing,
                            onClick = {
                                selectedTab = tab
                                editingOemTheme = false
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(palette.border.copy(alpha = 0.7f))
            )

            Column(
                modifier = Modifier
                    .weight(0.73f)
                    .fillMaxHeight()
                    .padding(horizontal = 32.dp, vertical = 22.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (selectedTab == SettingsTab.THEMES && editingOemTheme) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        IconButton(onClick = { editingOemTheme = false }, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Voltar",
                                tint = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tema OEM Clean",
                            color = palette.textPrimary,
                            fontFamily = theme.displayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = (26 * theme.scaleFactor).coerceAtMost(32f).sp
                        )
                    }
                    OemThemeConfigSection(
                        settings = settings,
                        onThemeColorModeChange = onThemeColorModeChange,
                        onHomeDisplayModeChange = onHomeDisplayModeChange
                    )
                } else {
                    Text(
                        text = selectedTab.label,
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = (26 * theme.scaleFactor).coerceAtMost(32f).sp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )

                    when (selectedTab) {
                        SettingsTab.PANEL -> PanelSection(
                            settings = settings,
                            onPrimaryCardSlotChange = onPrimaryCardSlotChange,
                            onSecondaryTopSlotChange = onSecondaryTopSlotChange,
                            onSecondaryBottomSlotChange = onSecondaryBottomSlotChange,
                            onClockFormatChange = onClockFormatChange,
                            onClockAlignmentChange = onClockAlignmentChange,
                            onClockSizeChange = onClockSizeChange,
                            onFullscreenChange = onFullscreenChange,
                            onSwapHomeSidesChange = onSwapHomeSidesChange
                        )

                        SettingsTab.MUSIC -> MusicTabSection(
                            settings = settings,
                            installedApps = installedApps,
                            onOpenMusicPicker = { showMusicPickerSheet = true },
                            onImportFallbackCoverClick = { fallbackCoverPicker.launch(arrayOf("image/*")) },
                            onRemoveFallbackCover = onRemoveFallbackCover,
                            onRequestAudioPermission = onRequestAudioPermission
                        )

                        SettingsTab.OBD -> ObdSettingsSection(
                            onRequestBluetoothPermission = onRequestBluetoothPermission,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onFeedback = onObdFeedback
                        )

                        SettingsTab.APPEARANCE -> AppearanceSection(
                            settings = settings,
                            onUseAlbumAccentChange = onUseAlbumAccentChange,
                            onFixedAccentChange = onFixedAccentChange,
                            onUseOemIconsChange = onUseOemIconsChange,
                            onFontPresetChange = onFontPresetChange,
                            onImportFontClick = { fontPicker.launch(arrayOf("font/*", "application/octet-stream")) },
                            onReadingScaleChange = onReadingScaleChange
                        )

                        SettingsTab.VEHICLE -> VehicleSection(
                            settings = settings,
                            vehicleProfile = vehicleProfile,
                            hasDndAccess = hasDndAccess,
                            isFetchingHomeLocation = isFetchingHomeLocation,
                            isFetchingWorkLocation = isFetchingWorkLocation,
                            homeSavedFeedback = homeSavedFeedback,
                            workSavedFeedback = workSavedFeedback,
                            onImportVehicleClick = { vehicleImagePicker.launch(arrayOf("image/png", "image/*")) },
                            onRemoveVehicleImage = onRemoveVehicleImage,
                            onRestoreDefaultVehicleImage = onRestoreDefaultVehicleImage,
                            onWelcomeEnabledChange = onWelcomeEnabledChange,
                            onVehicleNameChange = onVehicleNameChange,
                            onImportBrandLogoClick = { brandLogoPicker.launch(arrayOf("image/png", "image/*")) },
                            onRemoveBrandLogo = onRemoveBrandLogo,
                            onDefaultNavChange = onDefaultNavChange,
                            onSaveHomeAddress = onSaveHomeAddress,
                            onSaveWorkAddress = onSaveWorkAddress,
                            onUseCurrentLocationHome = onUseCurrentLocationHome,
                            onUseCurrentLocationWork = onUseCurrentLocationWork,
                            onDrivingModeBlockPopupsChange = onDrivingModeBlockPopupsChange,
                            onOpenMapsNotificationSettings = onOpenMapsNotificationSettings,
                            onUpdateVehicleMechanical = onUpdateVehicleMechanical
                        )

                        SettingsTab.THEMES -> ThemesSection(
                            selectedThemeId = settings.themeId,
                            settings = settings,
                            onSelectTheme = onThemeChange,
                            onOpenOemThemeConfig = { editingOemTheme = true }
                        )

                        SettingsTab.INFO -> InfoSection(
                            onOpenPermissionsTab = { selectedTab = SettingsTab.PERMISSIONS },
                            onSendBugReportEmail = onSendBugReportEmail,
                            onOpenHiddenDiagnostics = { showDiagnosticsSheet = true }
                        )

                        SettingsTab.PERMISSIONS -> PermissionsSection(
                            permissions = permissions,
                            obdPermissions = obdPermissions,
                            onRequestNotificationAccess = onRequestNotificationAccess,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onRequestDefaultLauncher = onRequestDefaultLauncher,
                            onRequestAudioPermission = onRequestAudioPermission,
                            onRequestBluetoothPermission = onRequestBluetoothPermission,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onOpenOverlaySettings = onOpenOverlaySettings
                        )
                    }
                }
            }
        }

        if (showMusicPickerSheet) {
            MusicSourcePickerSheet(
                installedApps = installedApps,
                selectedSource = settings.defaultMusicSource,
                useOemIcons = settings.useOemIcons,
                onSelect = { source ->
                    onDefaultMusicSourceChange(source)
                    showMusicPickerSheet = false
                },
                onDismiss = { showMusicPickerSheet = false }
            )
        }

        if (showDiagnosticsSheet) {
            DiagnosticsSheet(
                entries = diagnosticLogs,
                onClear = onClearDiagnostics,
                onDismiss = { showDiagnosticsSheet = false }
            )
        }
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showDot: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) palette.surfaceElevated.copy(alpha = 0.85f) else Color.Transparent)
            .clickable(onClick = onClick)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.5.dp)
                    .height(44.dp)
                    .background(theme.accent)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.textPrimary else palette.textTertiary,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                color = if (selected) palette.textPrimary else palette.textSecondary,
                fontFamily = theme.uiFont,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = (15 * theme.scaleFactor).coerceAtMost(19f).sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(palette.critical)
                )
            }
        }
    }
}

@Composable
private fun driveOsSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = LocalDriveOsTheme.current.accent,
    checkedThumbColor = LocalDriveOsTheme.current.onAccent,
    checkedBorderColor = LocalDriveOsTheme.current.accent,
    uncheckedThumbColor = LocalDriveOsTheme.current.palette.textSecondary,
    uncheckedTrackColor = LocalDriveOsTheme.current.palette.surfaceElevated,
    uncheckedBorderColor = LocalDriveOsTheme.current.palette.border
)

@Composable
private fun PanelSection(
    settings: LauncherSettings,
    onPrimaryCardSlotChange: (PrimaryCardSlot) -> Unit,
    onSecondaryTopSlotChange: (SecondaryTopSlot) -> Unit,
    onSecondaryBottomSlotChange: (SecondaryBottomSlot) -> Unit,
    onClockFormatChange: (ClockFormat) -> Unit,
    onClockAlignmentChange: (ClockAlignment) -> Unit,
    onClockSizeChange: (ClockSize) -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    onSwapHomeSidesChange: (Boolean) -> Unit
) {
    val switchColors = driveOsSwitchColors()

    OemSettingRow(title = "Card Grande") {
        OemSegmentedControl(
            options = PrimaryCardSlot.entries,
            selected = settings.primaryCardSlot,
            labelProvider = { it.label },
            onSelect = onPrimaryCardSlotChange
        )
    }

    OemSettingRow(title = "Card Superior") {
        OemSegmentedControl(
            options = SecondaryTopSlot.entries,
            selected = settings.secondaryTopSlot,
            labelProvider = { it.label },
            onSelect = onSecondaryTopSlotChange
        )
    }

    OemSettingRow(title = "Card Inferior") {
        OemSegmentedControl(
            options = SecondaryBottomSlot.entries,
            selected = settings.secondaryBottomSlot,
            labelProvider = { it.label },
            onSelect = onSecondaryBottomSlotChange
        )
    }

    OemSettingRow(title = "Relógio") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OemSegmentedControl(
                options = ClockFormat.entries,
                selected = settings.clockFormat,
                labelProvider = { it.label },
                onSelect = onClockFormatChange
            )
            OemSegmentedControl(
                options = ClockAlignment.entries,
                selected = settings.clockAlignment,
                labelProvider = { if (it == ClockAlignment.LEFT) "Esquerda" else "Centro" },
                onSelect = onClockAlignmentChange
            )
            OemSegmentedControl(
                options = ClockSize.entries,
                selected = settings.clockSize,
                labelProvider = { if (it == ClockSize.EXTRA_LARGE) "Extra" else it.label },
                onSelect = onClockSizeChange
            )
        }
    }

    OemSettingRow(title = "Modo Tela Cheia") {
        Switch(
            checked = settings.fullscreenMode,
            onCheckedChange = onFullscreenChange,
            colors = switchColors
        )
    }

    OemSettingRow(title = "Inverter", showDivider = false) {
        Switch(
            checked = settings.swapHomeSides,
            onCheckedChange = onSwapHomeSidesChange,
            colors = switchColors
        )
    }
}

@Composable
private fun MusicTabSection(
    settings: LauncherSettings,
    installedApps: List<AppInfo>,
    onOpenMusicPicker: () -> Unit,
    onImportFallbackCoverClick: () -> Unit,
    onRemoveFallbackCover: () -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val isNativeSelected = settings.defaultMusicSource == LauncherSettings.NATIVE_MUSIC_TOKEN
    val selectedMusicApp = remember(settings.defaultMusicSource, installedApps) {
        if (isNativeSelected) null
        else installedApps.firstOrNull { it.packageName == settings.defaultMusicSource }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OemCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
            OemSectionTitle(
                title = "Fonte do Launcher",
                subtitle = "Escolha o player padrão exibido quando nenhuma mídia estiver ativa."
            )
            Spacer(modifier = Modifier.height(6.dp))

            OemSettingRow(
                title = "Fonte de música padrão",
                onClick = onOpenMusicPicker
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isNativeSelected) {
                        NativeMusicIcon(useOemIcons = settings.useOemIcons, size = 24.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else if (selectedMusicApp?.icon != null) {
                        AsyncImage(
                            model = selectedMusicApp.icon,
                            contentDescription = null,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isNativeSelected) "Música (nativo)" else selectedMusicApp?.label ?: "Música (nativo)",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            OemSettingRow(title = "Capa padrão (sem foto)", showDivider = false) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val file = settings.customFallbackCoverPath?.let { File(it) }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        if (file != null && file.exists()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(file)
                                    .allowHardware(false)
                                    .allowRgb565(false)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            DefaultAlbumArt(accent = theme.accent, modifier = Modifier.fillMaxSize())
                        }
                    }
                    OutlinedButton(
                        onClick = onImportFallbackCoverClick,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Trocar", color = palette.textPrimary, fontFamily = theme.uiFont, fontSize = 13.sp)
                    }
                    if (settings.customFallbackCoverPath != null) {
                        TextButton(onClick = onRemoveFallbackCover) {
                            Text("Restaurar", color = palette.critical, fontFamily = theme.uiFont, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        MusicSettingsSection(onRequestAudioPermission = onRequestAudioPermission)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSection(
    settings: LauncherSettings,
    onUseAlbumAccentChange: (Boolean) -> Unit,
    onFixedAccentChange: (Long) -> Unit,
    onUseOemIconsChange: (Boolean) -> Unit,
    onFontPresetChange: (FontPreset) -> Unit,
    onImportFontClick: () -> Unit,
    onReadingScaleChange: (ReadingScale) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val switchColors = driveOsSwitchColors()

    OemSettingRow(title = "Cor dinâmica pela capa do álbum") {
        Switch(
            checked = settings.useAlbumAccentColor,
            onCheckedChange = onUseAlbumAccentChange,
            colors = switchColors
        )
    }

    OemSettingRow(title = "Cor de acento") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DriveOsPalettes.accentSwatches.forEach { (name, hex) ->
                val isSelected = settings.fixedAccentColorHex == hex
                val swatchColor = Color(hex)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) palette.textPrimary else palette.border,
                            shape = CircleShape
                        )
                        .padding(if (isSelected) 3.dp else 0.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .clickable { onFixedAccentChange(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = name,
                            tint = contrastingTextColor(swatchColor),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    OemSettingRow(
        title = "Padronizar Ícones",
        subtitle = "Ícones monocromáticos em Favoritos e na Gaveta"
    ) {
        Switch(
            checked = settings.useOemIcons,
            onCheckedChange = onUseOemIconsChange,
            colors = switchColors
        )
    }

    OemSettingRow(title = "Tipografia") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val options = buildList {
                add(FontPreset.OEM_CLEAN)
                add(FontPreset.GEOMETRIC)
                add(FontPreset.CONDENSED)
                add(FontPreset.TECH)
                if (settings.customFontPath != null) add(FontPreset.CUSTOM)
            }
            OemSegmentedControl(
                options = options,
                selected = settings.fontPreset,
                labelProvider = { if (it == FontPreset.CUSTOM) "Custom" else it.label },
                onSelect = onFontPresetChange
            )
            OutlinedButton(
                onClick = onImportFontClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Text("Importar .ttf", color = palette.textPrimary, fontFamily = theme.uiFont, fontSize = 13.sp)
            }
        }
    }

    OemSettingRow(title = "Escala de leitura", showDivider = false) {
        OemSegmentedControl(
            options = ReadingScale.entries,
            selected = settings.readingScale,
            labelProvider = { it.label },
            onSelect = onReadingScaleChange
        )
    }
}

@Composable
private fun VehicleSection(
    settings: LauncherSettings,
    vehicleProfile: UnifiedVehicleProfile,
    hasDndAccess: Boolean,
    isFetchingHomeLocation: Boolean,
    isFetchingWorkLocation: Boolean,
    homeSavedFeedback: Boolean,
    workSavedFeedback: Boolean,
    onImportVehicleClick: () -> Unit,
    onRemoveVehicleImage: () -> Unit,
    onRestoreDefaultVehicleImage: () -> Unit,
    onWelcomeEnabledChange: (Boolean) -> Unit,
    onVehicleNameChange: (String) -> Unit,
    onImportBrandLogoClick: () -> Unit,
    onRemoveBrandLogo: () -> Unit,
    onDefaultNavChange: (String) -> Unit,
    onSaveHomeAddress: (String) -> Unit,
    onSaveWorkAddress: (String) -> Unit,
    onUseCurrentLocationHome: () -> Unit,
    onUseCurrentLocationWork: () -> Unit,
    onDrivingModeBlockPopupsChange: (Boolean) -> Unit,
    onOpenMapsNotificationSettings: () -> Unit,
    onUpdateVehicleMechanical: (
        displacementLiters: Double?,
        fuelType: FuelType?,
        fuelCalibrationPercent: Int?,
        volumetricEfficiency: Double?,
        coolantWarningC: Int?,
        coolantCriticalC: Int?,
        coldEngineRpmLimit: Int?,
        redlineRpm: Int?
    ) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val context = LocalContext.current
    val switchColors = driveOsSwitchColors()

    var vehicleNameText by remember(vehicleProfile.name) { mutableStateOf(vehicleProfile.name) }
    var homeText by remember(settings.homeAddress) { mutableStateOf(settings.homeAddress) }
    var workText by remember(settings.workAddress) { mutableStateOf(settings.workAddress) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Identidade visual & Boas-vindas
        OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
            OemSectionTitle(
                title = "Identidade & Boas-vindas",
                subtitle = "Foto, marca e saudação exibidos na Home e ao iniciar."
            )
            Spacer(modifier = Modifier.height(6.dp))

            OemSettingRow(title = "Foto do veículo") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        val file = vehicleProfile.vehicleImagePath?.takeIf { it.isNotBlank() }?.let { File(it) }
                        when {
                            file != null && file.exists() -> AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(file)
                                    .allowHardware(false)
                                    .allowRgb565(false)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                            !vehicleProfile.hideDefaultVehicleImage -> Image(
                                painter = painterResource(id = R.drawable.default_vehicle),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                            else -> Icon(
                                Icons.Outlined.DirectionsCar,
                                contentDescription = null,
                                tint = palette.textTertiary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onImportVehicleClick,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text("Trocar PNG", color = palette.textPrimary, fontFamily = theme.uiFont, fontSize = 13.sp)
                    }
                    if (vehicleProfile.vehicleImagePath != null || !vehicleProfile.hideDefaultVehicleImage) {
                        TextButton(onClick = onRemoveVehicleImage) {
                            Text("Remover", color = palette.critical, fontFamily = theme.uiFont, fontSize = 13.sp)
                        }
                    } else {
                        TextButton(onClick = onRestoreDefaultVehicleImage) {
                            Text("Restaurar", color = theme.accent, fontFamily = theme.uiFont, fontSize = 13.sp)
                        }
                    }
                }
            }

            OemSettingRow(
                title = "Nome e tela de boas-vindas",
                subtitle = "Usado também no relatório de diagnóstico OBD-II.",
                showDivider = false
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = vehicleNameText,
                        onValueChange = { vehicleNameText = it },
                        placeholder = { Text("Ex.: Onix LT", color = palette.textTertiary, fontSize = 13.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.width(136.dp)
                    )
                    OutlinedButton(
                        onClick = { onVehicleNameChange(vehicleNameText) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text("Salvar", color = palette.textPrimary, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = if (vehicleProfile.brandLogoPath == null) onImportBrandLogoClick else onRemoveBrandLogo,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = if (vehicleProfile.brandLogoPath == null) "Logo" else "Tirar logo",
                            color = if (vehicleProfile.brandLogoPath == null) palette.textPrimary else palette.critical,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = vehicleProfile.welcomeEnabled,
                        onCheckedChange = onWelcomeEnabledChange,
                        colors = switchColors
                    )
                }
            }
        }

        // 2. Motor & Perfil OBD-II (Flex)
        OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
            OemSectionTitle(
                title = "Motor & Calibração (OBD-II / Flex)",
                subtitle = "Compartilhado com o computador de bordo (MAP/MAF) e os alertas inteligentes."
            )
            Spacer(modifier = Modifier.height(10.dp))

            OemSegmentedControl(
                options = FuelType.entries,
                selected = vehicleProfile.fuelType,
                labelProvider = { it.label },
                onSelect = { selected ->
                    onUpdateVehicleMechanical(null, selected, null, null, null, null, null, null)
                },
                fillWidth = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            ProfileStepperRow(
                label = "Cilindrada do motor",
                valueText = String.format(Locale.US, "%.1f L", vehicleProfile.displacementLiters).replace('.', ','),
                onDecrement = {
                    val next = ((vehicleProfile.displacementLiters * 10).roundToInt() - 1).coerceAtLeast(6) / 10.0
                    onUpdateVehicleMechanical(next, null, null, null, null, null, null, null)
                },
                onIncrement = {
                    val next = ((vehicleProfile.displacementLiters * 10).roundToInt() + 1).coerceAtMost(80) / 10.0
                    onUpdateVehicleMechanical(next, null, null, null, null, null, null, null)
                }
            )
            ProfileStepperRow(
                label = "Calibração de consumo (bomba vs app)",
                valueText = "${vehicleProfile.fuelCalibrationPercent}%",
                onDecrement = {
                    val next = (vehicleProfile.fuelCalibrationPercent - 2).coerceAtLeast(50)
                    onUpdateVehicleMechanical(null, null, next, null, null, null, null, null)
                },
                onIncrement = {
                    val next = (vehicleProfile.fuelCalibrationPercent + 2).coerceAtMost(150)
                    onUpdateVehicleMechanical(null, null, next, null, null, null, null, null)
                }
            )
            ProfileStepperRow(
                label = "Eficiência volumétrica (VE)",
                valueText = "${(vehicleProfile.volumetricEfficiency * 100).roundToInt()}%",
                onDecrement = {
                    val nextPct = ((vehicleProfile.volumetricEfficiency * 100).roundToInt() - 2).coerceAtLeast(40)
                    onUpdateVehicleMechanical(null, null, null, nextPct / 100.0, null, null, null, null)
                },
                onIncrement = {
                    val nextPct = ((vehicleProfile.volumetricEfficiency * 100).roundToInt() + 2).coerceAtMost(120)
                    onUpdateVehicleMechanical(null, null, null, nextPct / 100.0, null, null, null, null)
                }
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = palette.border.copy(alpha = 0.7f),
                modifier = Modifier.padding(vertical = 8.dp)
            )

            ProfileStepperRow(
                label = "Aviso de temperatura alta",
                valueText = "${vehicleProfile.coolantWarningC} °C",
                onDecrement = {
                    val next = (vehicleProfile.coolantWarningC - 1).coerceAtLeast(85)
                    onUpdateVehicleMechanical(null, null, null, null, next, null, null, null)
                },
                onIncrement = {
                    val maxWarn = (vehicleProfile.coolantCriticalC - 4).coerceAtLeast(85)
                    val next = (vehicleProfile.coolantWarningC + 1).coerceAtMost(maxWarn)
                    onUpdateVehicleMechanical(null, null, null, null, next, null, null, null)
                }
            )
            ProfileStepperRow(
                label = "Alerta crítico de superaquecimento",
                valueText = "${vehicleProfile.coolantCriticalC} °C",
                onDecrement = {
                    val minCrit = vehicleProfile.coolantWarningC + 4
                    val next = (vehicleProfile.coolantCriticalC - 1).coerceAtLeast(minCrit)
                    onUpdateVehicleMechanical(null, null, null, null, null, next, null, null)
                },
                onIncrement = {
                    val next = (vehicleProfile.coolantCriticalC + 1).coerceAtMost(135)
                    onUpdateVehicleMechanical(null, null, null, null, null, next, null, null)
                }
            )
            ProfileStepperRow(
                label = "Limite de RPM com motor frio (< 60 °C)",
                valueText = "${vehicleProfile.coldEngineRpmLimit} rpm",
                onDecrement = {
                    val next = (vehicleProfile.coldEngineRpmLimit - 250).coerceAtLeast(2000)
                    onUpdateVehicleMechanical(null, null, null, null, null, null, next, null)
                },
                onIncrement = {
                    val maxCold = (vehicleProfile.redlineRpm - 500).coerceAtLeast(2000)
                    val next = (vehicleProfile.coldEngineRpmLimit + 250).coerceAtMost(maxCold)
                    onUpdateVehicleMechanical(null, null, null, null, null, null, next, null)
                }
            )
            ProfileStepperRow(
                label = "Faixa vermelha (Redline)",
                valueText = "${vehicleProfile.redlineRpm} rpm",
                showDivider = false,
                onDecrement = {
                    val minRedline = maxOf(4000, vehicleProfile.coldEngineRpmLimit + 500)
                    val next = (vehicleProfile.redlineRpm - 500).coerceAtLeast(minRedline)
                    onUpdateVehicleMechanical(null, null, null, null, null, null, null, next)
                },
                onIncrement = {
                    val next = (vehicleProfile.redlineRpm + 500).coerceAtMost(9000)
                    onUpdateVehicleMechanical(null, null, null, null, null, null, null, next)
                }
            )
        }

        // 3. Navegação & Modo Direção
        OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
            OemSectionTitle(
                title = "Navegação & Modo Direção",
                subtitle = "Aplicativo padrão, destinos rápidos e supressão de pop-ups."
            )
            Spacer(modifier = Modifier.height(6.dp))

            OemSettingRow(title = "Navegação padrão") {
                OemSegmentedControl(
                    options = listOf(LauncherSettings.MAPS_PACKAGE, LauncherSettings.WAZE_PACKAGE),
                    selected = settings.defaultNavPackage,
                    labelProvider = { if (it == LauncherSettings.WAZE_PACKAGE) "Waze" else "Google Maps" },
                    onSelect = onDefaultNavChange
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = "Atalhos Casa e Trabalho",
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (15 * theme.scaleFactor).coerceAtMost(19f).sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                CompactAddressRow(
                    placeholder = "Casa (Ex.: Av. Paulista, 1000)",
                    value = homeText,
                    isFetching = isFetchingHomeLocation,
                    savedFeedback = homeSavedFeedback,
                    onValueChange = { homeText = it },
                    onSave = { onSaveHomeAddress(homeText) },
                    onUseCurrentLocation = onUseCurrentLocationHome
                )
                Spacer(modifier = Modifier.height(8.dp))
                CompactAddressRow(
                    placeholder = "Trabalho (Ex.: Rua Augusta, 500)",
                    value = workText,
                    isFetching = isFetchingWorkLocation,
                    savedFeedback = workSavedFeedback,
                    onValueChange = { workText = it },
                    onSave = { onSaveWorkAddress(workText) },
                    onUseCurrentLocation = onUseCurrentLocationWork
                )
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.7f))
            }

            OemSettingRow(
                title = "Modo Direção — bloquear pop-ups",
                subtitle = if (hasDndAccess) {
                    "Oculta banners do Maps sem cortar som"
                } else {
                    "Requer permissão Não Perturbe (toque para ativar)"
                },
                showDivider = false
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextButton(onClick = onOpenMapsNotificationSettings) {
                        Text(
                            text = "Notificações do Maps >",
                            color = theme.accent,
                            fontFamily = theme.uiFont,
                            fontSize = 13.sp
                        )
                    }
                    Switch(
                        checked = settings.drivingModeBlockPopups,
                        onCheckedChange = onDrivingModeBlockPopupsChange,
                        colors = switchColors
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStepperRow(
    label: String,
    valueText: String,
    showDivider: Boolean = true,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .clickable(onClick = onDecrement),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Remove,
                        contentDescription = "Diminuir",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = valueText,
                    color = palette.textPrimary,
                    fontFamily = theme.numericFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = (17 * theme.scaleFactor).coerceAtMost(21f).sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(84.dp)
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .clickable(onClick = onIncrement),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "Aumentar",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.55f))
        }
    }
}

@Composable
private fun CompactAddressRow(
    placeholder: String,
    value: String,
    isFetching: Boolean,
    savedFeedback: Boolean,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onUseCurrentLocation: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = palette.textTertiary, fontSize = 13.sp) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = theme.accent,
                unfocusedBorderColor = palette.border,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary
            ),
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = onSave,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (savedFeedback) palette.ok else palette.border),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (savedFeedback) palette.ok.copy(alpha = 0.14f) else Color.Transparent
            ),
            modifier = Modifier.height(48.dp)
        ) {
            Text(
                text = if (savedFeedback) "Salvo ✓" else "Salvar",
                color = if (savedFeedback) palette.ok else palette.textPrimary,
                fontFamily = theme.uiFont,
                fontSize = 13.sp
            )
        }
        OutlinedButton(
            onClick = onUseCurrentLocation,
            enabled = !isFetching,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.height(48.dp)
        ) {
            if (isFetching) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.accent)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Obtendo...", color = palette.textPrimary, fontSize = 13.sp)
            } else {
                Icon(Icons.Outlined.GpsFixed, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Local atual", color = palette.textPrimary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ThemesSection(
    selectedThemeId: String,
    settings: LauncherSettings,
    onSelectTheme: (String) -> Unit,
    onOpenOemThemeConfig: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val isSelected = selectedThemeId == "oem_clean"

    Surface(
        onClick = { onSelectTheme("oem_clean") },
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) theme.accent else palette.border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OEM Clean",
                    color = palette.textPrimary,
                    fontFamily = theme.displayFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (18 * theme.scaleFactor).coerceAtMost(24f).sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Painel minimalista de alto contraste inspirado em Polestar/Tesla.",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${settings.themeColorMode.label} • ${settings.homeDisplayMode.label}",
                    color = theme.accent,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) theme.accent else theme.accentSoft,
                    border = BorderStroke(1.dp, theme.accent)
                ) {
                    Text(
                        text = if (isSelected) "Ativo" else "Usar",
                        color = if (isSelected) theme.onAccent else palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onOpenOemThemeConfig,
                    shape = CircleShape,
                    color = palette.surfaceElevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Configurar tema OEM",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    val dashColor = palette.border
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .drawBehind {
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f))
                )
            }
            .padding(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Mais temas em breve",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Novos temas e layouts poderão ser adicionados sem alterar suas configurações.",
                color = palette.textTertiary,
                fontFamily = theme.uiFont,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OemThemeConfigSection(
    settings: LauncherSettings,
    onThemeColorModeChange: (ThemeColorMode) -> Unit,
    onHomeDisplayModeChange: (HomeDisplayMode) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemSettingRow(title = "Modo de cor") {
        OemSegmentedControl(
            options = ThemeColorMode.entries,
            selected = settings.themeColorMode,
            labelProvider = { it.label },
            onSelect = onThemeColorModeChange
        )
    }

    Spacer(modifier = Modifier.height(18.dp))
    Text(
        text = "TELA INICIAL",
        color = palette.textTertiary,
        fontFamily = theme.uiFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 6.dp)
    )

    HomeDisplayMode.entries.forEachIndexed { index, mode ->
        val isSelected = settings.homeDisplayMode == mode
        OemSettingRow(
            title = mode.label,
            subtitle = mode.description,
            showDivider = index < HomeDisplayMode.entries.lastIndex,
            onClick = { onHomeDisplayModeChange(mode) }
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InfoSection(
    onOpenPermissionsTab: () -> Unit,
    onSendBugReportEmail: () -> Unit,
    onOpenHiddenDiagnostics: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val guides = remember {
        listOf(
            "Player nativo Música e apps externos" to "Em Configurações → Música, escolha \"Música (nativo)\" para usar a biblioteca local integrada (memória interna ou pen drive) ou selecione outro player instalado. Mantenha o Acesso a Notificações ativado para captar Spotify, YouTube Music e Rádio FM.",
            "Conectar adaptador OBD-II (ELM327)" to "Pareie seu adaptador Bluetooth ELM327 nas configurações do Android e abra Configurações → OBD-II (ou deslize para a esquerda na Home). Você também pode ativar o Modo Simulador para testar sem o carro.",
            "Como remover pop-ups do Google Maps" to "Em Configurações → Veículo, ative 'Modo Direção — bloquear pop-ups' (oculta banners sem cortar o som) ou toque em 'Notificações do Maps >' para desligar os pop-ups direto no app do Maps.",
            "Preparar foto PNG sem fundo do veículo" to "Use uma imagem PNG em ângulo 3/4 com fundo transparente ou sólido uniforme. O launcher remove automaticamente fundos sólidos chapados nas bordas ao importar.",
            "Definir como Launcher Padrão" to "Abra Configurações do sistema → Apps padrão → App de início e selecione 'DriveOS Launcher' para que ele abra automaticamente ao ligar a multimídia."
        )
    }
    var expandedGuideIndex by remember { mutableStateOf<Int?>(null) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = "GUIA RÁPIDO",
                color = palette.textTertiary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            guides.forEachIndexed { index, (title, body) ->
                val expanded = expandedGuideIndex == index
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedGuideIndex = if (expanded) null else index }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = palette.textSecondary
                        )
                    }
                    AnimatedVisibility(visible = expanded) {
                        Text(
                            text = body,
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    if (index < guides.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Always-reachable entry to manage Launcher, Música, and OBD permissions
    OemCard(
        onClick = onOpenPermissionsTab,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Permissões do sistema",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Gerencie permissões do Launcher, Música e OBD-II.",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textTertiary
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Apoiar o desenvolvimento",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Ajude a manter o DriveOS Launcher gratuito e em evolução.",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surfaceElevated,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Text(
                    text = "Pix / Link em breve",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "DriveOS Launcher v1.0.0",
            color = palette.textSecondary,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            modifier = Modifier.combinedClickable(
                onClick = {},
                onLongClick = onOpenHiddenDiagnostics
            )
        )

        OutlinedButton(
            onClick = onSendBugReportEmail,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.border),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(Icons.Outlined.Email, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Reportar bug / Feedback",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun PermissionsSection(
    permissions: PermissionsStatus,
    obdPermissions: PermissionSummary,
    onRequestNotificationAccess: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
            OemSectionTitle(
                title = "Launcher (Essenciais)",
                subtitle = "Necessárias para navegação, velocímetro GPS e inicialização automática."
            )
            Spacer(modifier = Modifier.height(6.dp))
            PermissionItemRow(
                title = "Acesso a Notificações",
                subtitle = "Lê rotas do Google Maps/Waze e controla apps externos de música.",
                granted = permissions.hasNotificationAccess,
                actionLabel = "Permitir",
                onClick = onRequestNotificationAccess
            )
            PermissionItemRow(
                title = "Localização (GPS)",
                subtitle = "Exibe o velocímetro em tempo real.",
                granted = permissions.hasLocationPermission,
                actionLabel = "Permitir",
                onClick = onRequestLocationPermission
            )
            PermissionItemRow(
                title = "Launcher Padrão",
                subtitle = "Define o DriveOS como tela inicial do sistema.",
                granted = permissions.isDefaultLauncher,
                actionLabel = "Definir",
                showDivider = false,
                onClick = onRequestDefaultLauncher
            )
        }

        OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
            OemSectionTitle(
                title = "Música (Opcional)",
                subtitle = "Usada somente pelo player local integrado."
            )
            Spacer(modifier = Modifier.height(6.dp))
            PermissionItemRow(
                title = "Acesso às Músicas Locais",
                subtitle = "Lista arquivos de áudio da memória interna ou pen drive.",
                granted = permissions.hasAudioPermission,
                actionLabel = "Permitir",
                showDivider = false,
                onClick = onRequestAudioPermission
            )
        }

        OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
            OemSectionTitle(
                title = "OBD-II (Sob demanda)",
                subtitle = "Solicitadas apenas ao conectar um adaptador Bluetooth ou ativar alertas sobre outros apps."
            )
            Spacer(modifier = Modifier.height(6.dp))
            PermissionItemRow(
                title = "Bluetooth (BLUETOOTH_CONNECT)",
                subtitle = "Permite listar e conectar ao adaptador ELM327 pareado.",
                granted = obdPermissions.hasBluetoothConnect,
                actionLabel = "Permitir",
                onClick = onRequestBluetoothPermission
            )
            PermissionItemRow(
                title = "Notificações do Sistema",
                subtitle = "Mantém o serviço OBD ativo e serve de fallback para alertas críticos.",
                granted = obdPermissions.hasPostNotifications,
                actionLabel = "Permitir",
                onClick = onRequestNotificationPermission
            )
            PermissionItemRow(
                title = "Banner Flutuante (Sobrepor Apps)",
                subtitle = "Exibe alertas críticos sobre Waze/Maps durante a condução.",
                granted = obdPermissions.canDrawOverlays,
                actionLabel = "Configurar",
                showDivider = false,
                onClick = onOpenOverlaySettings
            )
        }
    }
}

@Composable
private fun PermissionItemRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    showDivider: Boolean = true,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemSettingRow(title = title, subtitle = subtitle, showDivider = showDivider) {
        if (granted) {
            Text(
                text = "Permitido ✓",
                color = palette.ok,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            )
        } else {
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = theme.onAccent
                ),
                modifier = Modifier.height(38.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
            ) {
                Text(actionLabel, fontFamily = theme.uiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun MusicSourcePickerSheet(
    installedApps: List<AppInfo>,
    selectedSource: String,
    useOemIcons: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val nativeSelected = selectedSource == LauncherSettings.NATIVE_MUSIC_TOKEN

    OemBottomSheetPanel(
        title = "Escolher fonte de música padrão",
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
        ) {
            item(key = LauncherSettings.NATIVE_MUSIC_TOKEN) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(LauncherSettings.NATIVE_MUSIC_TOKEN) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        NativeMusicIcon(useOemIcons = useOemIcons, size = 34.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Música (nativo)",
                                color = palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Player local integrado DriveOS",
                                color = palette.textSecondary,
                                fontFamily = theme.uiFont,
                                fontSize = 12.sp
                            )
                        }
                    }
                    if (nativeSelected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = theme.accent)
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.6f))
            }
            items(installedApps, key = { it.componentName }) { app ->
                val isSelected = selectedSource == app.packageName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(app.packageName) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        if (app.icon != null) {
                            AsyncImage(
                                model = app.icon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Text(
                            text = app.label,
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSelected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = theme.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsSheet(
    entries: List<NotificationDiagnosticEntry>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemBottomSheetPanel(
        title = "Diagnóstico (${entries.size})",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (entries.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text("Limpar", color = palette.critical)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = theme.accent)
                }
            }
        }
    ) {
        if (entries.isEmpty()) {
            Text(
                text = "Nenhum evento capturado ainda.",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 14.sp
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries) { entry ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${entry.timestamp} • ${entry.packageName}",
                                color = theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("title=${entry.title} | text=${entry.text}", color = palette.textPrimary, fontSize = 12.sp)
                            Text("keys=${entry.extraKeys}", color = palette.textTertiary, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}
