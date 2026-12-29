package com.driveos.launcher.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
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
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.driveos.core.telemetry.FuelType
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.ui.components.DefaultMediaCoverArtwork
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
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator
import com.driveos.feature.gps.ui.GpsSettingsSection
import com.driveos.feature.music.ui.MusicSettingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.driveos.feature.obd.service.PermissionSummary
import com.driveos.feature.obd.ui.ObdSettingsSection
import com.driveos.launcher.R
import com.driveos.launcher.data.backup.DriveOsBackupManager
import com.driveos.launcher.data.license.LicenseActivationResult
import com.driveos.launcher.data.license.LicenseState
import com.driveos.launcher.data.license.PRO_PURCHASE_WHATSAPP_DISPLAY
import com.driveos.launcher.data.license.PRO_PURCHASE_WHATSAPP_URL
import com.driveos.launcher.data.license.QrCodeBitmapGenerator
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.BmwAccentPreset
import com.driveos.launcher.data.model.BmwClockCardMode
import com.driveos.launcher.data.model.BmwVehicleMetric
import com.driveos.launcher.data.model.ClockAlignment
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.ClockSize
import com.driveos.launcher.data.model.DefaultMediaCoverStyle
import com.driveos.launcher.data.model.FontScalePreset
import com.driveos.launcher.data.model.HomeDisplayMode
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.NotificationDiagnosticEntry
import com.driveos.launcher.data.model.WelcomeAnimationStyle
import com.driveos.launcher.data.telemetry.DeviceHardwareSpecs
import com.driveos.launcher.data.updates.AppReleaseInfo
import com.driveos.launcher.data.updates.AppUpdateChecker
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
    onUseAudioControlsOnHomeChange: (Boolean) -> Unit,
    onPrimaryCardSlotChange: (PrimaryCardSlot) -> Unit,
    onSecondaryTopSlotChange: (SecondaryTopSlot) -> Unit,
    onSecondaryBottomSlotChange: (SecondaryBottomSlot) -> Unit,
    onClockFormatChange: (ClockFormat) -> Unit,
    onClockAlignmentChange: (ClockAlignment) -> Unit,
    onClockSizeChange: (ClockSize) -> Unit,
    onThemeChange: (String) -> Unit,
    onVwPlayFontScaleChange: (FontScalePreset) -> Unit,
    onBmwAccentPresetChange: (BmwAccentPreset) -> Unit,
    onBmwClockCardModeChange: (BmwClockCardMode) -> Unit,
    onBmwVehicleSlotChange: (Int, BmwVehicleMetric) -> Unit,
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
    onWelcomeAnimationStyleChange: (WelcomeAnimationStyle) -> Unit,
    onVehicleReturnDelayChange: (Int) -> Unit,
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
        redlineRpm: Int?,
        tankCapacityLiters: Double?
    ) -> Unit,
    onDrivingModeBlockPopupsChange: (Boolean) -> Unit,
    onOpenMapsNotificationSettings: () -> Unit,
    onDefaultMusicSourceChange: (String) -> Unit,
    onDefaultMediaCoverStyleChange: (DefaultMediaCoverStyle) -> Unit,
    onPlayerFontScaleChange: (FontScalePreset) -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onOpenLauncherChooser: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onObdFeedback: (String) -> Unit,
    onSendBugReportEmail: () -> Boolean,
    onCopyText: (label: String, text: String, toastMessage: String) -> Unit,
    onClearDiagnostics: () -> Unit,
    gpsCoordinator: GpsFeatureCoordinator,
    licenseState: LicenseState,
    onActivateLicense: (String, (LicenseActivationResult) -> Unit) -> Unit,
    onDeactivateLicense: () -> Unit,
    onExportBackupToUri: (Uri, (Result<String>) -> Unit) -> Unit,
    onImportBackupFromUri: (Uri, (Result<String>) -> Unit) -> Unit,
    onExportBackupToDefault: ((Result<String>) -> Unit) -> Unit,
    onImportBackupFromDefault: ((Result<String>) -> Unit) -> Unit,
    hardwareSpecsPreview: DeviceHardwareSpecs,
    onTelemetryConsentChange: (Boolean) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    var editingOemTheme by remember { mutableStateOf(false) }
    var editingVwTheme by remember { mutableStateOf(false) }
    var editingBmwTheme by remember { mutableStateOf(false) }
    var panelSubScreen by remember { mutableStateOf(PanelSubScreen.NONE) }
    var showQuickGuide by remember { mutableStateOf(false) }
    var showUpdatesSubScreen by remember { mutableStateOf(false) }
    var showChangelogSheet by remember { mutableStateOf(false) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateCheckMessage by remember { mutableStateOf<String?>(null) }
    var availableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var showMusicPickerSheet by remember { mutableStateOf(false) }
    var showDiagnosticsSheet by remember { mutableStateOf(false) }
    var showBugFallbackSheet by remember { mutableStateOf(false) }
    var showPixSupportSheet by remember { mutableStateOf(false) }
    var showLicenseSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf(initialTab) }

    BackHandler {
        when {
            showLicenseSheet -> showLicenseSheet = false
            showBackupSheet -> showBackupSheet = false
            showBugFallbackSheet -> showBugFallbackSheet = false
            showChangelogSheet -> showChangelogSheet = false
            showPixSupportSheet -> showPixSupportSheet = false
            showMusicPickerSheet -> showMusicPickerSheet = false
            showDiagnosticsSheet -> showDiagnosticsSheet = false
            panelSubScreen != PanelSubScreen.NONE -> panelSubScreen = PanelSubScreen.NONE
            showQuickGuide -> showQuickGuide = false
            showUpdatesSubScreen -> showUpdatesSubScreen = false
            editingOemTheme -> editingOemTheme = false
            editingVwTheme -> editingVwTheme = false
            editingBmwTheme -> editingBmwTheme = false
            selectedTab == SettingsTab.OBD || selectedTab == SettingsTab.GPS -> selectedTab = SettingsTab.PRO_FEATURES
            else -> onBack()
        }
    }

    val visibleTabs = remember {
        listOf(
            SettingsTab.APPEARANCE,
            SettingsTab.PANEL,
            SettingsTab.THEMES,
            SettingsTab.MUSIC,
            SettingsTab.VEHICLE,
            SettingsTab.PRO_FEATURES,
            SettingsTab.PERMISSIONS,
            SettingsTab.INFO,
            SettingsTab.GO_PRO
        )
    }

    LaunchedEffect(initialTab) {
        selectedTab = initialTab
        editingOemTheme = false
        editingVwTheme = false
        editingBmwTheme = false
        panelSubScreen = PanelSubScreen.NONE
        showQuickGuide = false
        showUpdatesSubScreen = false
        showChangelogSheet = false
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

    val backupExportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            backupBusy = true
            backupStatusMessage = "Exportando backup..."
            onExportBackupToUri(uri) { result ->
                backupBusy = false
                backupStatusMessage = result.fold(
                    onSuccess = { it },
                    onFailure = { it.message ?: "Não foi possível exportar o backup." }
                )
            }
        }
    }

    val backupImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupBusy = true
            backupStatusMessage = "Restaurando backup..."
            onImportBackupFromUri(uri) { result ->
                backupBusy = false
                backupStatusMessage = result.fold(
                    onSuccess = { it },
                    onFailure = { it.message ?: "Não foi possível restaurar o backup." }
                )
            }
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val radarTxtPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (fileName, content) = withContext(Dispatchers.IO) {
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "radares.txt"
                    val text = runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                    name to text
                }
                if (content.isNullOrBlank()) {
                    onObdFeedback("Não foi possível ler o arquivo .txt selecionado.")
                } else {
                    val res = gpsCoordinator.importMapaRadarContent(fileName, content)
                    if (res.isValid) {
                        val skipMsg = if (res.skippedLines > 0) " (${res.skippedLines} ignoradas)" else ""
                        onObdFeedback("${res.points.size} radares importados$skipMsg")
                    } else {
                        onObdFeedback(res.errorMessage ?: "Arquivo MapaRadar inválido.")
                    }
                }
            }
        }
    }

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
                        val isSelected = selectedTab == tab ||
                            (tab == SettingsTab.PRO_FEATURES && (selectedTab == SettingsTab.OBD || selectedTab == SettingsTab.GPS))
                        val icon = when (tab) {
                            SettingsTab.APPEARANCE -> Icons.Outlined.Palette
                            SettingsTab.PANEL -> Icons.Outlined.Dashboard
                            SettingsTab.THEMES -> Icons.Outlined.Tune
                            SettingsTab.MUSIC -> Icons.Outlined.LibraryMusic
                            SettingsTab.VEHICLE -> Icons.Outlined.DirectionsCar
                            SettingsTab.PRO_FEATURES -> Icons.Outlined.Speed
                            SettingsTab.OBD -> Icons.Outlined.Speed
                            SettingsTab.GPS -> Icons.Outlined.Navigation
                            SettingsTab.PERMISSIONS -> Icons.Outlined.Security
                            SettingsTab.INFO -> Icons.Outlined.Info
                            SettingsTab.GO_PRO -> Icons.Outlined.Verified
                        }
                        val tabLabel = if (tab == SettingsTab.GO_PRO && licenseState.isPro) {
                            "Licença PRO"
                        } else {
                            tab.label
                        }
                        SidebarNavItem(
                            label = tabLabel,
                            icon = icon,
                            selected = isSelected,
                            showDot = tab == SettingsTab.PERMISSIONS && permissions.hasAnyMissing,
                            showProBadge = tab == SettingsTab.PRO_FEATURES && !licenseState.isPro,
                            highlightAccent = tab == SettingsTab.GO_PRO,
                            onClick = {
                                selectedTab = tab
                                editingOemTheme = false
                                editingVwTheme = false
                                editingBmwTheme = false
                                panelSubScreen = PanelSubScreen.NONE
                                showQuickGuide = false
                                showUpdatesSubScreen = false
                                showChangelogSheet = false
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
                if (selectedTab == SettingsTab.PANEL && panelSubScreen != PanelSubScreen.NONE) {
                    SubScreenHeader(
                        title = if (panelSubScreen == PanelSubScreen.CARDS) "Cards" else "Relógio",
                        onBack = { panelSubScreen = PanelSubScreen.NONE }
                    )
                    if (panelSubScreen == PanelSubScreen.CARDS) {
                        PanelCardsSubScreen(
                            settings = settings,
                            onPrimaryCardSlotChange = onPrimaryCardSlotChange,
                            onSecondaryTopSlotChange = onSecondaryTopSlotChange,
                            onSecondaryBottomSlotChange = onSecondaryBottomSlotChange
                        )
                    } else {
                        PanelClockSubScreen(
                            settings = settings,
                            onClockFormatChange = onClockFormatChange,
                            onClockAlignmentChange = onClockAlignmentChange,
                            onClockSizeChange = onClockSizeChange
                        )
                    }
                } else if (selectedTab == SettingsTab.INFO && showQuickGuide) {
                    SubScreenHeader(
                        title = "Guia rápido",
                        onBack = { showQuickGuide = false }
                    )
                    QuickGuideSubScreen()
                } else if (selectedTab == SettingsTab.INFO && showUpdatesSubScreen) {
                    val installedVersionName = remember(context) {
                        runCatching {
                            @Suppress("DEPRECATION")
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName
                        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0.0"
                    }
                    SubScreenHeader(
                        title = "Atualizações",
                        onBack = { showUpdatesSubScreen = false }
                    )
                    UpdatesSubScreen(
                        installedVersionName = installedVersionName,
                        isChecking = isCheckingUpdates,
                        statusMessage = updateCheckMessage,
                        availableRelease = availableRelease,
                        isDownloading = isDownloadingUpdate,
                        downloadProgress = downloadProgress,
                        onCheckUpdates = {
                            if (!isCheckingUpdates && !isDownloadingUpdate) {
                                scope.launch {
                                    isCheckingUpdates = true
                                    updateCheckMessage = null
                                    val result = AppUpdateChecker.checkLatestRelease(installedVersionName)
                                    isCheckingUpdates = false
                                    result.onSuccess { release ->
                                        availableRelease = release
                                        updateCheckMessage = if (release.isUpdateAvailable) {
                                            "Atualização disponível: ${release.tagName}"
                                        } else {
                                            "Você já está na versão mais recente (v$installedVersionName)."
                                        }
                                    }.onFailure { err ->
                                        availableRelease = null
                                        updateCheckMessage = err.message
                                            ?: "Não foi possível buscar atualizações agora."
                                    }
                                }
                            }
                        },
                        onDownloadUpdate = { release ->
                            val apkUrl = release.apkDownloadUrl
                            if (apkUrl.isNullOrBlank()) {
                                val htmlUrl = release.htmlUrl
                                if (!htmlUrl.isNullOrBlank()) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                } else {
                                    onObdFeedback("Nenhum APK anexado nessa versão.")
                                }
                            } else if (!isDownloadingUpdate) {
                                scope.launch {
                                    isDownloadingUpdate = true
                                    downloadProgress = 0f
                                    updateCheckMessage = "Baixando ${release.tagName}..."
                                    val dl = AppUpdateChecker.downloadApk(
                                        context = context,
                                        urlString = apkUrl,
                                        versionName = release.versionName,
                                        onProgress = { progress -> downloadProgress = progress }
                                    )
                                    isDownloadingUpdate = false
                                    dl.onSuccess { apkFile ->
                                        updateCheckMessage = "Download concluído. Abrindo instalador..."
                                        if (!AppUpdateChecker.installApk(context, apkFile)) {
                                            updateCheckMessage = "Permita 'Instalar apps desconhecidos' para concluir."
                                        }
                                    }.onFailure { err ->
                                        updateCheckMessage = err.message ?: "Falha ao baixar atualização."
                                    }
                                }
                            }
                        },
                        onOpenChangelog = { showChangelogSheet = true },
                        licenseState = licenseState,
                        onOpenLicense = { showLicenseSheet = true }
                    )
                } else if (selectedTab == SettingsTab.THEMES && editingOemTheme) {
                    SubScreenHeader(
                        title = "Tema OEM Clean",
                        onBack = { editingOemTheme = false }
                    )
                    OemThemeConfigSection(
                        settings = settings,
                        onHomeDisplayModeChange = onHomeDisplayModeChange
                    )
                } else if (selectedTab == SettingsTab.THEMES && editingVwTheme) {
                    SubScreenHeader(
                        title = "Tema Volkswagen (VW Play)",
                        onBack = { editingVwTheme = false }
                    )
                    VwPlayThemeConfigSection(
                        settings = settings,
                        onVwPlayFontScaleChange = onVwPlayFontScaleChange
                    )
                } else if (selectedTab == SettingsTab.THEMES && editingBmwTheme) {
                    SubScreenHeader(
                        title = "Tema BMW iDrive",
                        onBack = { editingBmwTheme = false }
                    )
                    BmwThemeConfigSection(
                        settings = settings,
                        onBmwAccentPresetChange = onBmwAccentPresetChange,
                        onBmwClockCardModeChange = onBmwClockCardModeChange,
                        onBmwVehicleSlotChange = onBmwVehicleSlotChange
                    )
                } else {
                    if (selectedTab == SettingsTab.OBD || selectedTab == SettingsTab.GPS) {
                        SubScreenHeader(
                            title = selectedTab.label,
                            onBack = { selectedTab = SettingsTab.PRO_FEATURES }
                        )
                    } else {
                        Text(
                            text = if (selectedTab == SettingsTab.GO_PRO && licenseState.isPro) "Licença PRO" else selectedTab.label,
                            color = palette.textPrimary,
                            fontFamily = theme.displayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = (26 * theme.scaleFactor).coerceAtMost(32f).sp,
                            modifier = Modifier.padding(bottom = 14.dp)
                        )
                    }

                    when (selectedTab) {
                        SettingsTab.PANEL -> PanelSection(
                            settings = settings,
                            onOpenCards = { panelSubScreen = PanelSubScreen.CARDS },
                            onOpenClock = { panelSubScreen = PanelSubScreen.CLOCK },
                            onFullscreenChange = onFullscreenChange,
                            onSwapHomeSidesChange = onSwapHomeSidesChange,
                            onUseAudioControlsOnHomeChange = onUseAudioControlsOnHomeChange
                        )

                        SettingsTab.MUSIC -> MusicTabSection(
                            settings = settings,
                            installedApps = installedApps,
                            onOpenMusicPicker = { showMusicPickerSheet = true },
                            onDefaultMediaCoverStyleChange = onDefaultMediaCoverStyleChange,
                            onPlayerFontScaleChange = onPlayerFontScaleChange,
                            onRequestAudioPermission = onRequestAudioPermission
                        )

                        SettingsTab.PRO_FEATURES -> ProFeaturesHubSection(
                            isPro = licenseState.isPro,
                            onOpenObd = { selectedTab = SettingsTab.OBD },
                            onOpenGps = { selectedTab = SettingsTab.GPS },
                            onOpenGoPro = { selectedTab = SettingsTab.GO_PRO }
                        )

                        SettingsTab.GO_PRO -> VireProLandingSection(
                            licenseState = licenseState,
                            onOpenLicenseSheet = { showLicenseSheet = true },
                            onCopyWhatsApp = {
                                onCopyText(
                                    "WhatsApp DriveOS",
                                    PRO_PURCHASE_WHATSAPP_DISPLAY,
                                    "WhatsApp copiado ✓"
                                )
                            }
                        )

                        SettingsTab.OBD -> if (licenseState.isPro) {
                            ObdSettingsSection(
                                onRequestBluetoothPermission = onRequestBluetoothPermission,
                                onRequestNotificationPermission = onRequestNotificationPermission,
                                onFeedback = onObdFeedback,
                                motorCalibrationContent = {
                                    VehicleMechanicalProfileCard(
                                        vehicleProfile = vehicleProfile,
                                        onUpdateVehicleMechanical = onUpdateVehicleMechanical
                                    )
                                }
                            )
                        } else {
                            ProFeatureGateCard(
                                title = "OBD-II Completo",
                                subtitle = "Monitore seu motor em tempo real diretamente no painel da multimídia.",
                                highlights = listOf(
                                    "Tela dedicada de OBD-II na Home com layouts personalizáveis",
                                    "Alertas inteligentes em segundo plano (temperatura, bateria e RPM)",
                                    "Leitura e limpeza de códigos de falha (DTC) + calibração do motor"
                                ),
                                onActivateClick = { showLicenseSheet = true }
                            )
                        }

                        SettingsTab.GPS -> if (licenseState.isPro) {
                            GpsSettingsSection(
                                coordinator = gpsCoordinator,
                                onRequestImportTxt = {
                                    radarTxtPicker.launch(arrayOf("text/plain", "text/*", "application/octet-stream"))
                                },
                                onShowMessage = onObdFeedback,
                                migratedNavigationContent = {
                                    NavigationShortcutsCard(
                                        settings = settings,
                                        hasDndAccess = hasDndAccess,
                                        isFetchingHomeLocation = isFetchingHomeLocation,
                                        isFetchingWorkLocation = isFetchingWorkLocation,
                                        homeSavedFeedback = homeSavedFeedback,
                                        workSavedFeedback = workSavedFeedback,
                                        onDefaultNavChange = onDefaultNavChange,
                                        onSaveHomeAddress = onSaveHomeAddress,
                                        onSaveWorkAddress = onSaveWorkAddress,
                                        onUseCurrentLocationHome = onUseCurrentLocationHome,
                                        onUseCurrentLocationWork = onUseCurrentLocationWork,
                                        onDrivingModeBlockPopupsChange = onDrivingModeBlockPopupsChange,
                                        onOpenMapsNotificationSettings = onOpenMapsNotificationSettings
                                    )
                                }
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                NavigationShortcutsCard(
                                    settings = settings,
                                    hasDndAccess = hasDndAccess,
                                    isFetchingHomeLocation = isFetchingHomeLocation,
                                    isFetchingWorkLocation = isFetchingWorkLocation,
                                    homeSavedFeedback = homeSavedFeedback,
                                    workSavedFeedback = workSavedFeedback,
                                    onDefaultNavChange = onDefaultNavChange,
                                    onSaveHomeAddress = onSaveHomeAddress,
                                    onSaveWorkAddress = onSaveWorkAddress,
                                    onUseCurrentLocationHome = onUseCurrentLocationHome,
                                    onUseCurrentLocationWork = onUseCurrentLocationWork,
                                    onDrivingModeBlockPopupsChange = onDrivingModeBlockPopupsChange,
                                    onOpenMapsNotificationSettings = onOpenMapsNotificationSettings
                                )
                                ProFeatureGateCard(
                                    title = "GPS Nativo & Radares",
                                    subtitle = "Mapa monocromático direto na tela inicial e avisos de radares configuráveis.",
                                    highlights = listOf(
                                        "Mapa monocromático integrado na Home e em tela cheia",
                                        "Base embarcada de radares + atualização online e importação MapaRadar",
                                        "Alertas visuais e sonoros configuráveis por distância e velocidade"
                                    ),
                                    onActivateClick = { showLicenseSheet = true }
                                )
                            }
                        }

                        SettingsTab.APPEARANCE -> AppearanceSection(
                            settings = settings,
                            onThemeColorModeChange = onThemeColorModeChange,
                            onUseAlbumAccentChange = onUseAlbumAccentChange,
                            onFixedAccentChange = onFixedAccentChange,
                            onUseOemIconsChange = onUseOemIconsChange,
                            onFontPresetChange = onFontPresetChange,
                            onImportFontClick = { fontPicker.launch(arrayOf("font/*", "application/octet-stream")) },
                            onReadingScaleChange = onReadingScaleChange
                        )

                        SettingsTab.VEHICLE -> VehicleSection(
                            vehicleProfile = vehicleProfile,
                            welcomeAnimationStyle = settings.welcomeAnimationStyle,
                            onImportVehicleClick = { vehicleImagePicker.launch(arrayOf("image/png", "image/*")) },
                            onRemoveVehicleImage = onRemoveVehicleImage,
                            onRestoreDefaultVehicleImage = onRestoreDefaultVehicleImage,
                            onWelcomeEnabledChange = onWelcomeEnabledChange,
                            onWelcomeAnimationStyleChange = onWelcomeAnimationStyleChange,
                            onVehicleReturnDelayChange = onVehicleReturnDelayChange,
                            onVehicleNameChange = onVehicleNameChange,
                            onImportBrandLogoClick = { brandLogoPicker.launch(arrayOf("image/png", "image/*")) },
                            onRemoveBrandLogo = onRemoveBrandLogo
                        )

                        SettingsTab.THEMES -> ThemesSection(
                            selectedThemeId = settings.themeId,
                            isPro = licenseState.isPro,
                            settings = settings,
                            onSelectTheme = onThemeChange,
                            onOpenOemThemeConfig = { editingOemTheme = true },
                            onOpenVwThemeConfig = { editingVwTheme = true },
                            onOpenBmwThemeConfig = { editingBmwTheme = true },
                            onOpenLicense = { selectedTab = SettingsTab.GO_PRO }
                        )

                        SettingsTab.INFO -> InfoSection(
                            isPro = licenseState.isPro,
                            telemetryConsentEnabled = settings.telemetryConsentEnabled,
                            hardwareSpecsPreview = hardwareSpecsPreview,
                            onTelemetryConsentChange = onTelemetryConsentChange,
                            onOpenLicense = { selectedTab = SettingsTab.GO_PRO },
                            onOpenQuickGuide = { showQuickGuide = true },
                            onOpenUpdates = { showUpdatesSubScreen = true },
                            onOpenBackup = {
                                if (licenseState.isPro) {
                                    backupStatusMessage = null
                                    showBackupSheet = true
                                } else {
                                    selectedTab = SettingsTab.GO_PRO
                                }
                            },
                            onOpenPermissionsTab = { selectedTab = SettingsTab.PERMISSIONS },
                            onOpenPixSupport = { showPixSupportSheet = true },
                            onSendBugReportEmail = {
                                showBugFallbackSheet = true
                            },
                            onOpenHiddenDiagnostics = { showDiagnosticsSheet = true }
                        )

                        SettingsTab.PERMISSIONS -> PermissionsSection(
                            permissions = permissions,
                            obdPermissions = obdPermissions,
                            onRequestNotificationAccess = onRequestNotificationAccess,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onRequestDefaultLauncher = onRequestDefaultLauncher,
                            onOpenLauncherChooser = onOpenLauncherChooser,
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

        if (showPixSupportSheet) {
            PixSupportSheet(
                onCopyPixKey = {
                    onCopyText("Chave Pix", PIX_KEY, "Chave Pix copiada ✓")
                },
                onDismiss = { showPixSupportSheet = false }
            )
        }

        if (showChangelogSheet) {
            ChangelogSheet(
                remoteRelease = availableRelease,
                onDismiss = { showChangelogSheet = false }
            )
        }

        if (showBugFallbackSheet) {
            BugReportFallbackSheet(
                onCopyEmail = {
                    onCopyText("E-mail de suporte", SUPPORT_EMAIL, "E-mail copiado ✓")
                },
                onDismiss = { showBugFallbackSheet = false }
            )
        }

        if (showLicenseSheet) {
            LicenseSheet(
                licenseState = licenseState,
                onActivateKey = onActivateLicense,
                onDeactivate = onDeactivateLicense,
                onCopyPurchaseLink = {
                    onCopyText("WhatsApp PRO", PRO_PURCHASE_WHATSAPP_URL, "Link do WhatsApp copiado ✓")
                },
                onDismiss = { showLicenseSheet = false }
            )
        }

        if (showBackupSheet) {
            BackupRestoreSheet(
                isBusy = backupBusy,
                statusMessage = backupStatusMessage,
                onExportWithPicker = {
                    try {
                        backupExportPicker.launch(DriveOsBackupManager.DEFAULT_FILE_NAME)
                    } catch (_: ActivityNotFoundException) {
                        backupBusy = true
                        backupStatusMessage = "Seletor indisponível. Salvando em Download/DriveOS..."
                        onExportBackupToDefault { result ->
                            backupBusy = false
                            backupStatusMessage = result.fold(
                                onSuccess = { it },
                                onFailure = { it.message ?: "Erro ao salvar backup." }
                            )
                        }
                    }
                },
                onImportWithPicker = {
                    try {
                        backupImportPicker.launch(arrayOf("*/*"))
                    } catch (_: ActivityNotFoundException) {
                        backupBusy = true
                        backupStatusMessage = "Seletor indisponível. Lendo de Download/DriveOS..."
                        onImportBackupFromDefault { result ->
                            backupBusy = false
                            backupStatusMessage = result.fold(
                                onSuccess = { it },
                                onFailure = { it.message ?: "Erro ao restaurar backup." }
                            )
                        }
                    }
                },
                onExportDefaultFolder = {
                    backupBusy = true
                    backupStatusMessage = "Salvando em Download/DriveOS..."
                    onExportBackupToDefault { result ->
                        backupBusy = false
                        backupStatusMessage = result.fold(
                            onSuccess = { it },
                            onFailure = { it.message ?: "Erro ao salvar backup." }
                        )
                    }
                },
                onImportDefaultFolder = {
                    backupBusy = true
                    backupStatusMessage = "Restaurando de Download/DriveOS..."
                    onImportBackupFromDefault { result ->
                        backupBusy = false
                        backupStatusMessage = result.fold(
                            onSuccess = { it },
                            onFailure = { it.message ?: "Erro ao restaurar backup." }
                        )
                    }
                },
                onDismiss = { showBackupSheet = false }
            )
        }
    }
}

private enum class PanelSubScreen {
    NONE, CARDS, CLOCK
}

private enum class EditableHomeCard {
    PRIMARY, SECONDARY_TOP, SECONDARY_BOTTOM
}

private const val PIX_KEY = "76a1703a-20d4-445f-97d4-502e085efc86"
private const val SUPPORT_EMAIL = "suporteprontobot@gmail.com"

@Composable
private fun SubScreenHeader(
    title: String,
    onBack: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 16.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Voltar",
                tint = palette.textPrimary
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontFamily = theme.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = (26 * theme.scaleFactor).coerceAtMost(32f).sp
        )
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showDot: Boolean,
    showProBadge: Boolean = false,
    highlightAccent: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val rowBg = when {
        selected -> palette.surfaceElevated.copy(alpha = 0.85f)
        highlightAccent -> theme.accentSoft.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onClick)
    ) {
        if (selected || highlightAccent) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.5.dp)
                    .height(44.dp)
                    .background(if (selected) theme.accent else theme.accent.copy(alpha = 0.7f))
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
                tint = when {
                    highlightAccent -> theme.accent
                    selected -> palette.textPrimary
                    else -> palette.textTertiary
                },
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                color = when {
                    highlightAccent -> theme.accent
                    selected -> palette.textPrimary
                    else -> palette.textSecondary
                },
                fontFamily = theme.uiFont,
                fontWeight = if (selected || highlightAccent) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = (15 * theme.scaleFactor).coerceAtMost(19f).sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showProBadge) {
                ProPillBadge(label = "PRO")
            }
            if (showDot) {
                Spacer(modifier = Modifier.width(6.dp))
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
    onOpenCards: () -> Unit,
    onOpenClock: () -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    onSwapHomeSidesChange: (Boolean) -> Unit,
    onUseAudioControlsOnHomeChange: (Boolean) -> Unit
) {
    val palette = LocalDriveOsTheme.current.palette
    val switchColors = driveOsSwitchColors()

    OemSettingRow(
        title = "Cards",
        subtitle = "Escolha o conteúdo de cada card da tela inicial",
        onClick = onOpenCards
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textTertiary
        )
    }

    OemSettingRow(
        title = "Relógio",
        subtitle = "Formato 24h/12h, alinhamento e tamanho do card",
        onClick = onOpenClock
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textTertiary
        )
    }

    OemSettingRow(
        title = "Modo Tela Cheia",
        subtitle = "Ocultar barra de status e navegação do Android"
    ) {
        Switch(
            checked = settings.fullscreenMode,
            onCheckedChange = onFullscreenChange,
            colors = switchColors
        )
    }

    OemSettingRow(
        title = "Inverter",
        subtitle = "Trocar lados esquerdo e direito da tela inicial"
    ) {
        Switch(
            checked = settings.swapHomeSides,
            onCheckedChange = onSwapHomeSidesChange,
            colors = switchColors
        )
    }

    OemSettingRow(
        title = "Controles",
        subtitle = "Trocar Casa/Trabalho/Mapa por Volume -, Mudo e Volume +",
        showDivider = false
    ) {
        Switch(
            checked = settings.useAudioControlsOnHome,
            onCheckedChange = onUseAudioControlsOnHomeChange,
            colors = switchColors
        )
    }
}

@Composable
private fun PanelCardsSubScreen(
    settings: LauncherSettings,
    onPrimaryCardSlotChange: (PrimaryCardSlot) -> Unit,
    onSecondaryTopSlotChange: (SecondaryTopSlot) -> Unit,
    onSecondaryBottomSlotChange: (SecondaryBottomSlot) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    var selectedCard by remember { mutableStateOf(EditableHomeCard.PRIMARY) }

    val primaryBlock: @Composable (Modifier) -> Unit = { mod ->
        val isSelected = selectedCard == EditableHomeCard.PRIMARY
        MiniPreviewCard(
            badge = "Principal",
            label = settings.primaryCardSlot.label,
            selected = isSelected,
            onClick = { selectedCard = EditableHomeCard.PRIMARY },
            modifier = mod
        )
    }

    val secondaryBlock: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniPreviewCard(
                badge = "Superior",
                label = settings.secondaryTopSlot.label,
                selected = selectedCard == EditableHomeCard.SECONDARY_TOP,
                onClick = { selectedCard = EditableHomeCard.SECONDARY_TOP },
                modifier = Modifier
                    .weight(0.68f)
                    .fillMaxWidth()
            )
            MiniPreviewCard(
                badge = "Inferior",
                label = settings.secondaryBottomSlot.label,
                selected = selectedCard == EditableHomeCard.SECONDARY_BOTTOM,
                onClick = { selectedCard = EditableHomeCard.SECONDARY_BOTTOM },
                compact = true,
                modifier = Modifier
                    .weight(0.32f)
                    .fillMaxWidth()
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(
            text = "Toque em um dos cards na prévia abaixo para alterar o conteúdo.",
            color = palette.textSecondary,
            fontFamily = theme.uiFont,
            fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (theme.isDark) Color(0xFF0A0C0F) else palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (settings.swapHomeSides) {
                    secondaryBlock(Modifier.weight(0.42f).fillMaxHeight())
                    primaryBlock(Modifier.weight(0.58f).fillMaxHeight())
                } else {
                    primaryBlock(Modifier.weight(0.58f).fillMaxHeight())
                    secondaryBlock(Modifier.weight(0.42f).fillMaxHeight())
                }
            }
        }

        OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
            val selectedTitle = when (selectedCard) {
                EditableHomeCard.PRIMARY -> "Card Principal"
                EditableHomeCard.SECONDARY_TOP -> "Card Superior"
                EditableHomeCard.SECONDARY_BOTTOM -> "Card Inferior"
            }
            Text(
                text = "Tipo para: $selectedTitle",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = (15 * theme.scaleFactor).coerceAtMost(19f).sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            when (selectedCard) {
                EditableHomeCard.PRIMARY -> OemSegmentedControl(
                    options = PrimaryCardSlot.entries,
                    selected = settings.primaryCardSlot,
                    labelProvider = { it.label },
                    onSelect = onPrimaryCardSlotChange,
                    fillWidth = true
                )
                EditableHomeCard.SECONDARY_TOP -> OemSegmentedControl(
                    options = SecondaryTopSlot.entries,
                    selected = settings.secondaryTopSlot,
                    labelProvider = { it.label },
                    onSelect = onSecondaryTopSlotChange,
                    fillWidth = true
                )
                EditableHomeCard.SECONDARY_BOTTOM -> OemSegmentedControl(
                    options = SecondaryBottomSlot.entries,
                    selected = settings.secondaryBottomSlot,
                    labelProvider = { it.label },
                    onSelect = onSecondaryBottomSlotChange,
                    fillWidth = true
                )
            }
        }
    }
}

@Composable
private fun MiniPreviewCard(
    badge: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val shape = RoundedCornerShape(16.dp)

    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) theme.accentSoft else palette.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) theme.accent else palette.border),
        modifier = modifier
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = badge,
                    color = if (selected) theme.accent else palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) theme.accent else palette.surfaceElevated
                ) {
                    Text(
                        text = badge,
                        color = if (selected) theme.onAccent else palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = label,
                    color = palette.textPrimary,
                    fontFamily = theme.displayFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PanelClockSubScreen(
    settings: LauncherSettings,
    onClockFormatChange: (ClockFormat) -> Unit,
    onClockAlignmentChange: (ClockAlignment) -> Unit,
    onClockSizeChange: (ClockSize) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val previewTime = if (settings.clockFormat == ClockFormat.H24) "21:05" else "09:05 PM"
    val previewFontSp = when (settings.clockSize) {
        ClockSize.NORMAL -> 36f
        ClockSize.LARGE -> 44f
        ClockSize.EXTRA_LARGE -> 52f
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OemCard(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = if (settings.clockAlignment == ClockAlignment.CENTER) {
                    Alignment.Center
                } else {
                    Alignment.CenterStart
                }
            ) {
                Column(
                    horizontalAlignment = if (settings.clockAlignment == ClockAlignment.CENTER) {
                        Alignment.CenterHorizontally
                    } else {
                        Alignment.Start
                    }
                ) {
                    Text(
                        text = previewTime,
                        color = palette.textPrimary,
                        fontFamily = theme.numericFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = previewFontSp.sp,
                        lineHeight = previewFontSp.sp
                    )
                    Text(
                        text = "Segunda-feira, 21 de dezembro",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                }
            }
        }

        OemSettingRow(title = "Formato") {
            OemSegmentedControl(
                options = ClockFormat.entries,
                selected = settings.clockFormat,
                labelProvider = { it.label },
                onSelect = onClockFormatChange
            )
        }

        OemSettingRow(title = "Alinhamento") {
            OemSegmentedControl(
                options = ClockAlignment.entries,
                selected = settings.clockAlignment,
                labelProvider = { it.label },
                onSelect = onClockAlignmentChange
            )
        }

        OemSettingRow(title = "Tamanho", showDivider = false) {
            OemSegmentedControl(
                options = ClockSize.entries,
                selected = settings.clockSize,
                labelProvider = { it.label },
                onSelect = onClockSizeChange
            )
        }
    }
}

@Composable
private fun MusicTabSection(
    settings: LauncherSettings,
    installedApps: List<AppInfo>,
    onOpenMusicPicker: () -> Unit,
    onDefaultMediaCoverStyleChange: (DefaultMediaCoverStyle) -> Unit,
    onPlayerFontScaleChange: (FontScalePreset) -> Unit,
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

            OemSettingRow(
                title = "Tamanho da fonte do Player",
                subtitle = "Ajusta o tamanho dos textos dentro do player nativo de música."
            ) {
                OemSegmentedControl(
                    options = FontScalePreset.entries,
                    selected = settings.playerFontScale,
                    labelProvider = { it.label },
                    onSelect = onPlayerFontScaleChange
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Capa padrão (mídia sem foto e tela inicial)",
                color = palette.textPrimary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = (15 * theme.scaleFactor).coerceAtMost(18f).sp
            )
            Text(
                text = "Escolha um dos 5 estilos embutidos exibidos no card da Home e em faixas sem capa.",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 12.5.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DefaultMediaCoverStyle.entries.forEach { style ->
                    val selected = settings.defaultMediaCoverStyle == style
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) theme.accent else palette.border,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .background(if (selected) theme.accentSoft.copy(alpha = 0.45f) else palette.surfaceElevated)
                            .clickable { onDefaultMediaCoverStyleChange(style) }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DefaultMediaCoverArtwork(
                            styleId = style.id,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Text(
                            text = style.label,
                            color = if (selected) theme.accent else palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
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
    onThemeColorModeChange: (ThemeColorMode) -> Unit,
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

    OemSettingRow(title = "Modo de cor") {
        OemSegmentedControl(
            options = ThemeColorMode.entries,
            selected = settings.themeColorMode,
            labelProvider = { it.label },
            onSelect = onThemeColorModeChange
        )
    }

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
    vehicleProfile: UnifiedVehicleProfile,
    welcomeAnimationStyle: WelcomeAnimationStyle,
    onImportVehicleClick: () -> Unit,
    onRemoveVehicleImage: () -> Unit,
    onRestoreDefaultVehicleImage: () -> Unit,
    onWelcomeEnabledChange: (Boolean) -> Unit,
    onWelcomeAnimationStyleChange: (WelcomeAnimationStyle) -> Unit,
    onVehicleReturnDelayChange: (Int) -> Unit,
    onVehicleNameChange: (String) -> Unit,
    onImportBrandLogoClick: () -> Unit,
    onRemoveBrandLogo: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val context = LocalContext.current
    val switchColors = driveOsSwitchColors()

    var vehicleNameText by remember(vehicleProfile.name) { mutableStateOf(vehicleProfile.name) }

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
                title = "Nome do veículo",
                subtitle = "Usado na boas-vindas e no relatório OBD-II."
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
                        modifier = Modifier.width(160.dp)
                    )
                    OutlinedButton(
                        onClick = { onVehicleNameChange(vehicleNameText) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text("Salvar", color = palette.textPrimary, fontSize = 12.sp)
                    }
                }
            }

            OemSettingRow(
                title = "Logo e tela de boas-vindas",
                subtitle = "Exibe a logo da marca ao ligar a multimídia.",
                showDivider = false
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = if (vehicleProfile.brandLogoPath == null) onImportBrandLogoClick else onRemoveBrandLogo,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = if (vehicleProfile.brandLogoPath == null) "Escolher logo" else "Tirar logo",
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

            if (vehicleProfile.welcomeEnabled) {
                HorizontalDivider(color = palette.border, thickness = 0.5.dp)
                OemSettingRow(
                    title = "Estilo da abertura",
                    subtitle = "DriveOS com reflexo metálico (leve) ou tela clássica com foto do veículo.",
                    showDivider = false
                ) {
                    OemSegmentedControl(
                        options = WelcomeAnimationStyle.entries,
                        selected = welcomeAnimationStyle,
                        labelProvider = { it.label },
                        onSelect = onWelcomeAnimationStyleChange
                    )
                }
            }

            HorizontalDivider(color = palette.border, thickness = 0.5.dp)

            OemSettingRow(
                title = "Tempo para voltar ao veículo",
                subtitle = "Tempo parado até o velocímetro voltar para a foto do carro.",
                showDivider = false
            ) {
                OemSegmentedControl(
                    options = UnifiedVehicleProfile.ALLOWED_VEHICLE_RETURN_DELAYS_SECONDS,
                    selected = vehicleProfile.vehicleReturnDelaySeconds,
                    labelProvider = { "${it}s" },
                    onSelect = onVehicleReturnDelayChange
                )
            }
        }
    }
}

@Composable
private fun NavigationShortcutsCard(
    settings: LauncherSettings,
    hasDndAccess: Boolean,
    isFetchingHomeLocation: Boolean,
    isFetchingWorkLocation: Boolean,
    homeSavedFeedback: Boolean,
    workSavedFeedback: Boolean,
    onDefaultNavChange: (String) -> Unit,
    onSaveHomeAddress: (String) -> Unit,
    onSaveWorkAddress: (String) -> Unit,
    onUseCurrentLocationHome: () -> Unit,
    onUseCurrentLocationWork: () -> Unit,
    onDrivingModeBlockPopupsChange: (Boolean) -> Unit,
    onOpenMapsNotificationSettings: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val switchColors = driveOsSwitchColors()
    var homeText by remember(settings.homeAddress) { mutableStateOf(settings.homeAddress) }
    var workText by remember(settings.workAddress) { mutableStateOf(settings.workAddress) }

    // Navegação & Modo Direção (migrado para a aba GPS)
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

@Composable
private fun VehicleMechanicalProfileCard(
    vehicleProfile: UnifiedVehicleProfile,
    onUpdateVehicleMechanical: (
        displacementLiters: Double?,
        fuelType: FuelType?,
        fuelCalibrationPercent: Int?,
        volumetricEfficiency: Double?,
        coolantWarningC: Int?,
        coolantCriticalC: Int?,
        coldEngineRpmLimit: Int?,
        redlineRpm: Int?,
        tankCapacityLiters: Double?
    ) -> Unit
) {
    val palette = LocalDriveOsTheme.current.palette
    OemCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
        OemSectionTitle(
            title = "Motor & Calibração (OBD-II / Flex)",
            subtitle = "Compartilhado com o computador de bordo (MAP/MAF), autonomia estimada e alertas inteligentes."
        )
        Spacer(modifier = Modifier.height(10.dp))

        OemSegmentedControl(
            options = FuelType.entries,
            selected = vehicleProfile.fuelType,
            labelProvider = { it.label },
            onSelect = { selected ->
                onUpdateVehicleMechanical(null, selected, null, null, null, null, null, null, null)
            },
            fillWidth = true
        )

        Spacer(modifier = Modifier.height(10.dp))

        ProfileStepperRow(
            label = "Cilindrada do motor",
            valueText = String.format(Locale.US, "%.1f L", vehicleProfile.displacementLiters).replace('.', ','),
            onDecrement = {
                val next = ((vehicleProfile.displacementLiters * 10).roundToInt() - 1).coerceAtLeast(6) / 10.0
                onUpdateVehicleMechanical(next, null, null, null, null, null, null, null, null)
            },
            onIncrement = {
                val next = ((vehicleProfile.displacementLiters * 10).roundToInt() + 1).coerceAtMost(80) / 10.0
                onUpdateVehicleMechanical(next, null, null, null, null, null, null, null, null)
            }
        )
        ProfileStepperRow(
            label = "Capacidade do tanque de combustível",
            valueText = "${vehicleProfile.tankCapacityLiters.roundToInt()} L",
            onDecrement = {
                val next = (vehicleProfile.tankCapacityLiters.roundToInt() - 1).coerceAtLeast(20).toDouble()
                onUpdateVehicleMechanical(null, null, null, null, null, null, null, null, next)
            },
            onIncrement = {
                val next = (vehicleProfile.tankCapacityLiters.roundToInt() + 1).coerceAtMost(120).toDouble()
                onUpdateVehicleMechanical(null, null, null, null, null, null, null, null, next)
            }
        )
        ProfileStepperRow(
            label = "Calibração de consumo (bomba vs app)",
            valueText = "${vehicleProfile.fuelCalibrationPercent}%",
            onDecrement = {
                val next = (vehicleProfile.fuelCalibrationPercent - 2).coerceAtLeast(50)
                onUpdateVehicleMechanical(null, null, next, null, null, null, null, null, null)
            },
            onIncrement = {
                val next = (vehicleProfile.fuelCalibrationPercent + 2).coerceAtMost(150)
                onUpdateVehicleMechanical(null, null, next, null, null, null, null, null, null)
            }
        )
        ProfileStepperRow(
            label = "Eficiência volumétrica (VE)",
            valueText = "${(vehicleProfile.volumetricEfficiency * 100).roundToInt()}%",
            onDecrement = {
                val nextPct = ((vehicleProfile.volumetricEfficiency * 100).roundToInt() - 2).coerceAtLeast(40)
                onUpdateVehicleMechanical(null, null, null, nextPct / 100.0, null, null, null, null, null)
            },
            onIncrement = {
                val nextPct = ((vehicleProfile.volumetricEfficiency * 100).roundToInt() + 2).coerceAtMost(120)
                onUpdateVehicleMechanical(null, null, null, nextPct / 100.0, null, null, null, null, null)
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
                onUpdateVehicleMechanical(null, null, null, null, next, null, null, null, null)
            },
            onIncrement = {
                val maxWarn = (vehicleProfile.coolantCriticalC - 4).coerceAtLeast(85)
                val next = (vehicleProfile.coolantWarningC + 1).coerceAtMost(maxWarn)
                onUpdateVehicleMechanical(null, null, null, null, next, null, null, null, null)
            }
        )
        ProfileStepperRow(
            label = "Alerta crítico de superaquecimento",
            valueText = "${vehicleProfile.coolantCriticalC} °C",
            onDecrement = {
                val minCrit = vehicleProfile.coolantWarningC + 4
                val next = (vehicleProfile.coolantCriticalC - 1).coerceAtLeast(minCrit)
                onUpdateVehicleMechanical(null, null, null, null, null, next, null, null, null)
            },
            onIncrement = {
                val next = (vehicleProfile.coolantCriticalC + 1).coerceAtMost(135)
                onUpdateVehicleMechanical(null, null, null, null, null, next, null, null, null)
            }
        )
        ProfileStepperRow(
            label = "Limite de RPM com motor frio (< 60 °C)",
            valueText = "${vehicleProfile.coldEngineRpmLimit} rpm",
            onDecrement = {
                val next = (vehicleProfile.coldEngineRpmLimit - 250).coerceAtLeast(2000)
                onUpdateVehicleMechanical(null, null, null, null, null, null, next, null, null)
            },
            onIncrement = {
                val maxCold = (vehicleProfile.redlineRpm - 500).coerceAtLeast(2000)
                val next = (vehicleProfile.coldEngineRpmLimit + 250).coerceAtMost(maxCold)
                onUpdateVehicleMechanical(null, null, null, null, null, null, next, null, null)
            }
        )
        ProfileStepperRow(
            label = "Faixa vermelha (Redline)",
            valueText = "${vehicleProfile.redlineRpm} rpm",
            showDivider = false,
            onDecrement = {
                val minRedline = maxOf(4000, vehicleProfile.coldEngineRpmLimit + 500)
                val next = (vehicleProfile.redlineRpm - 500).coerceAtLeast(minRedline)
                onUpdateVehicleMechanical(null, null, null, null, null, null, null, next, null)
            },
            onIncrement = {
                val next = (vehicleProfile.redlineRpm + 500).coerceAtMost(9000)
                onUpdateVehicleMechanical(null, null, null, null, null, null, null, next, null)
            }
        )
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
    isPro: Boolean,
    settings: LauncherSettings,
    onSelectTheme: (String) -> Unit,
    onOpenOemThemeConfig: () -> Unit,
    onOpenVwThemeConfig: () -> Unit,
    onOpenBmwThemeConfig: () -> Unit,
    onOpenLicense: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val isOemSelected = selectedThemeId == "oem_clean" || (!isPro && selectedThemeId != "oem_clean")
    val isVwSelected = isPro && selectedThemeId == "vw_play"
    val isBmwSelected = isPro && selectedThemeId == "bmw_idrive"
    val isPioneerOldSelected = isPro && selectedThemeId == "pioneer_old"

    Surface(
        onClick = { onSelectTheme("oem_clean") },
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(
            width = if (isOemSelected) 1.5.dp else 1.dp,
            color = if (isOemSelected) theme.accent else palette.border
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
                    text = settings.homeDisplayMode.label,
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
                    color = if (isOemSelected) theme.accent else theme.accentSoft,
                    border = BorderStroke(1.dp, theme.accent)
                ) {
                    Text(
                        text = if (isOemSelected) "Ativo" else "Usar",
                        color = if (isOemSelected) theme.onAccent else palette.textPrimary,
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

    Spacer(modifier = Modifier.height(14.dp))

    // Tema Volkswagen (VW Play) — PRO
    Surface(
        onClick = {
            if (isPro) onSelectTheme("vw_play") else onOpenLicense()
        },
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(
            width = if (isVwSelected) 1.5.dp else 1.dp,
            color = if (isVwSelected) Color(0xFF38BDF8) else palette.border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Volkswagen (VW Play)",
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (18 * theme.scaleFactor).coerceAtMost(24f).sp
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF0284C7).copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "PRO",
                            color = Color(0xFF38BDF8),
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Visual azul VW com barra lateral fixa, autonomia ao lado do carro, Desde ligado / Longo prazo e player integrado.",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isPro) {
                    IconButton(onClick = onOpenVwThemeConfig) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Configurar VW Play",
                            tint = palette.textSecondary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = when {
                        isVwSelected -> Color(0xFF0284C7)
                        isPro -> theme.accentSoft
                        else -> palette.surfaceElevated
                    },
                    border = BorderStroke(1.dp, if (isPro) Color(0xFF38BDF8) else palette.border)
                ) {
                    Text(
                        text = when {
                            isVwSelected -> "Ativo"
                            isPro -> "Usar"
                            else -> "Liberar PRO"
                        },
                        color = if (isVwSelected) Color.White else palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Tema BMW iDrive — PRO (Configurável)
    Surface(
        onClick = {
            if (isPro) onSelectTheme("bmw_idrive") else onOpenLicense()
        },
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(
            width = if (isBmwSelected) 1.5.dp else 1.dp,
            color = if (isBmwSelected) Color(0xFF2563EB) else palette.border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "BMW iDrive",
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (18 * theme.scaleFactor).coerceAtMost(24f).sp
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF2563EB).copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "PRO",
                            color = Color(0xFF38BDF8),
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Painel de 3 colunas (GPS, Relógio/Clima + Meu Veículo e Música) com dock inferior e indicadores configuráveis.",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = when {
                        isBmwSelected -> Color(0xFF2563EB)
                        isPro -> theme.accentSoft
                        else -> palette.surfaceElevated
                    },
                    border = BorderStroke(1.dp, if (isPro) Color(0xFF38BDF8) else palette.border)
                ) {
                    Text(
                        text = when {
                            isBmwSelected -> "Ativo"
                            isPro -> "Usar"
                            else -> "Liberar PRO"
                        },
                        color = if (isBmwSelected) Color.White else palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                if (isPro) {
                    Surface(
                        onClick = onOpenBmwThemeConfig,
                        shape = CircleShape,
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Configurar tema BMW iDrive",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Tema Pioneer old — PRO
    Surface(
        onClick = {
            if (isPro) onSelectTheme("pioneer_old") else onOpenLicense()
        },
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(
            width = if (isPioneerOldSelected) 1.5.dp else 1.dp,
            color = if (isPioneerOldSelected) Color(0xFF1D8BFF) else palette.border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pioneer old",
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (18 * theme.scaleFactor).coerceAtMost(24f).sp
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF1D8BFF).copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "PRO",
                            color = Color(0xFF38BDF8),
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Clássico Pioneer 2-DIN com fundo prismático azul, relógio digital, barra inferior retrô e menu USB personalizável.",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (14 * theme.scaleFactor).coerceAtMost(18f).sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = when {
                    isPioneerOldSelected -> Color(0xFF1D8BFF)
                    isPro -> theme.accentSoft
                    else -> palette.surfaceElevated
                },
                border = BorderStroke(1.dp, if (isPro) Color(0xFF1D8BFF) else palette.border)
            ) {
                Text(
                    text = when {
                        isPioneerOldSelected -> "Ativo"
                        isPro -> "Usar"
                        else -> "Liberar PRO"
                    },
                    color = if (isPioneerOldSelected) Color.White else palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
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
                text = "Novos temas de montadoras em breve",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Layouts inspirados em Mercedes, BMW, BYD e VW chegarão nas próximas atualizações.",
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
    onHomeDisplayModeChange: (HomeDisplayMode) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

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

@Composable
private fun BmwThemeConfigSection(
    settings: LauncherSettings,
    onBmwAccentPresetChange: (BmwAccentPreset) -> Unit,
    onBmwClockCardModeChange: (BmwClockCardMode) -> Unit,
    onBmwVehicleSlotChange: (Int, BmwVehicleMetric) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OemCard(contentPadding = PaddingValues(16.dp)) {
            OemSectionTitle(
                title = "Estilo de cor do BMW iDrive",
                subtitle = "Define o brilho dos cards, detalhes e botão Play."
            )
            Spacer(modifier = Modifier.height(10.dp))
            OemSegmentedControl(
                options = BmwAccentPreset.entries,
                selected = settings.bmwAccentPreset,
                labelProvider = { it.label },
                onSelect = onBmwAccentPresetChange,
                fillWidth = true
            )
        }

        OemCard(contentPadding = PaddingValues(16.dp)) {
            OemSectionTitle(
                title = "Card do Relógio (centro-topo)",
                subtitle = "Escolha o que aparece ao lado da hora."
            )
            Spacer(modifier = Modifier.height(10.dp))
            OemSegmentedControl(
                options = BmwClockCardMode.entries,
                selected = settings.bmwClockCardMode,
                labelProvider = { it.label },
                onSelect = onBmwClockCardModeChange,
                fillWidth = true
            )
        }

        OemCard(contentPadding = PaddingValues(16.dp)) {
            OemSectionTitle(
                title = "3 Indicadores do Veículo (OBD-II)",
                subtitle = "Personalize os 3 dados exibidos abaixo da foto do carro."
            )
            Spacer(modifier = Modifier.height(10.dp))

            val slots = listOf(
                0 to ("Indicador 1 (Esquerda)" to settings.bmwVehicleSlot1),
                1 to ("Indicador 2 (Centro)" to settings.bmwVehicleSlot2),
                2 to ("Indicador 3 (Direita)" to settings.bmwVehicleSlot3)
            )
            slots.forEachIndexed { idx, (slotIndex, pair) ->
                val (slotTitle, currentMetric) = pair
                Text(
                    text = slotTitle,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BmwVehicleMetric.entries.take(3).forEach { metric ->
                        val selected = metric == currentMetric
                        Surface(
                            onClick = { onBmwVehicleSlotChange(slotIndex, metric) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) theme.accent else palette.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) theme.accent else palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = metric.label,
                                color = if (selected) theme.onAccent else palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BmwVehicleMetric.entries.drop(3).forEach { metric ->
                        val selected = metric == currentMetric
                        Surface(
                            onClick = { onBmwVehicleSlotChange(slotIndex, metric) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) theme.accent else palette.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) theme.accent else palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = metric.label,
                                color = if (selected) theme.onAccent else palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
                if (idx < slots.lastIndex) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InfoSection(
    isPro: Boolean,
    telemetryConsentEnabled: Boolean,
    hardwareSpecsPreview: DeviceHardwareSpecs,
    onTelemetryConsentChange: (Boolean) -> Unit,
    onOpenLicense: () -> Unit,
    onOpenQuickGuide: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPermissionsTab: () -> Unit,
    onOpenPixSupport: () -> Unit,
    onSendBugReportEmail: () -> Unit,
    onOpenHiddenDiagnostics: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val switchColors = driveOsSwitchColors()

    OemCard(
        onClick = onOpenLicense,
        borderColor = if (isPro) palette.ok.copy(alpha = 0.55f) else theme.accent.copy(alpha = 0.55f),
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isPro) palette.ok.copy(alpha = 0.16f) else theme.accentSoft)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isPro) "PRO" else "GRÁTIS",
                        color = if (isPro) palette.ok else theme.accent,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isPro) "Licença DriveOS PRO ativa" else "Ativar versão PRO",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (isPro) {
                            "OBD-II completo, GPS Nativo com mapas offline e Backup liberados."
                        } else {
                            "Toque para inserir sua chave de licença ou adquirir via WhatsApp."
                        },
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

    // Opt-in anonymous hardware telemetry card
    OemCard(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val ramGb = String.format(Locale.US, "%.1f GB", hardwareSpecsPreview.totalRamMb / 1024.0).replace('.', ',')
        OemSettingRow(
            title = "Enviar dados técnicos anônimos",
            subtitle = "Ajuda a otimizar o DriveOS para diferentes multimídias. Envia apenas modelo, RAM, processador, tela e versão do Android — zero dado pessoal ou localização.",
            showDivider = false
        ) {
            Switch(
                checked = telemetryConsentEnabled,
                onCheckedChange = onTelemetryConsentChange,
                colors = switchColors
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Este aparelho: ${hardwareSpecsPreview.manufacturer} ${hardwareSpecsPreview.model} • $ramGb RAM • ${hardwareSpecsPreview.cpuCores} núcleos (${hardwareSpecsPreview.cpuAbi}) • ${hardwareSpecsPreview.screenWidthPx}×${hardwareSpecsPreview.screenHeightPx} • Android ${hardwareSpecsPreview.androidVersion}",
            color = palette.textTertiary,
            fontFamily = theme.uiFont,
            fontSize = 11.5.sp
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    OemCard(
        onClick = onOpenQuickGuide,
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
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Guia rápido",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Dicas de uso, rádio nativo, música USB, controles e OBD-II.",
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

    OemCard(
        onClick = onOpenUpdates,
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
                    imageVector = Icons.Outlined.SystemUpdateAlt,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Atualizações",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Buscar atualizações, ver novidades e versão do app.",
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

    // Backup & Restore (PRO)
    OemCard(
        onClick = onOpenBackup,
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
                    imageVector = Icons.Outlined.Backup,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Backup e Restauração",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        if (!isPro) {
                            Spacer(modifier = Modifier.width(8.dp))
                            ProPillBadge(label = "PRO")
                        }
                    }
                    Text(
                        text = "Exporte ou restaure favoritos, cards, OBD-II, GPS e foto do carro.",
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
            Button(
                onClick = onOpenPixSupport,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = theme.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Contribuir",
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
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
private fun QuickGuideSubScreen() {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val guides = remember {
        listOf(
            "Player nativo Música e apps externos" to "Em Configurações → Música, escolha \"Música (nativo)\" para usar a biblioteca local integrada (memória interna ou pen drive) ou selecione outro player instalado. Mantenha o Acesso a Notificações ativado para captar Spotify, YouTube Music e Rádio FM.",
            "Controles de Volume e Mudo na Tela Inicial" to "Em Configurações → Painel, ative \"Controles\" para substituir os atalhos Casa / Trabalho / Abrir Mapa por botões grandes de Volume -, Mudo e Volume + diretamente no card principal.",
            "Conectar adaptador OBD-II (ELM327)" to "A central testada e recomendada é o adaptador Bluetooth ELM327. Plugue na porta OBD-II do carro, ligue a ignição, pareie no Bluetooth do Android (PIN 1234 ou 0000) e abra Configurações → Recursos PRO → OBD-II. Importante: alguns adaptadores OBD têm senha fixa e a multimídia também tem senha Bluetooth; se não conectar, altere a senha Bluetooth nas configurações da multimídia para a mesma senha do OBD.",
            "Como remover pop-ups do Google Maps" to "Em Configurações → Veículo, ative 'Modo Direção — bloquear pop-ups' (oculta banners sem cortar o som) ou toque em 'Notificações do Maps >' para desligar os pop-ups direto no app do Maps.",
            "Preparar foto PNG sem fundo do veículo" to "Use uma imagem PNG em ângulo 3/4 com fundo transparente ou sólido uniforme. O launcher remove automaticamente fundos sólidos chapados nas bordas ao importar.",
            "Definir como Launcher Padrão" to "Abra Configurações do sistema → Apps padrão → App de início e selecione 'DriveOS Launcher' para que ele abra automaticamente ao ligar a multimídia."
        )
    }
    var expandedGuideIndex by remember { mutableStateOf<Int?>(0) }

    OemCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
    ) {
        guides.forEachIndexed { index, (title, body) ->
            val expanded = expandedGuideIndex == index
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedGuideIndex = if (expanded) null else index }
                        .padding(vertical = 14.dp),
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
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
                if (index < guides.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun PixSupportSheet(
    onCopyPixKey: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemBottomSheetPanel(
        title = "Apoie o DriveOS Launcher",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = theme.accent, fontFamily = theme.uiFont)
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.size(168.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.pix_qr_code),
                    contentDescription = "QR Code Pix",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Escaneie o QR Code ou copie a chave Pix abaixo para contribuir:",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 14.sp
                )
                Text(
                    text = "Francisco Gustavo de Sousa • Nubank",
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceElevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = PIX_KEY,
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = onCopyPixKey,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copiar chave Pix",
                                tint = theme.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdatesSubScreen(
    installedVersionName: String,
    isChecking: Boolean,
    statusMessage: String?,
    availableRelease: AppReleaseInfo?,
    isDownloading: Boolean,
    downloadProgress: Float,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (AppReleaseInfo) -> Unit,
    onOpenChangelog: () -> Unit,
    licenseState: LicenseState,
    onOpenLicense: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Buscar atualizações (+ botão Baixar atualização quando houver versão nova)
        OemCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(20.dp)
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
                        imageVector = Icons.Outlined.SystemUpdateAlt,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Buscar atualizações",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Versão instalada: v$installedVersionName",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 13.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onCheckUpdates,
                    enabled = !isChecking && !isDownloading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = theme.onAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = "Buscar atualizações",
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = statusMessage,
                    color = if (availableRelease?.isUpdateAvailable == true) theme.accent else palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = if (availableRelease?.isUpdateAvailable == true) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 13.sp
                )
            }

            if (isDownloading) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = theme.accent,
                    trackColor = palette.border
                )
            }

            if (availableRelease?.isUpdateAvailable == true) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onDownloadUpdate(availableRelease) },
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Text(
                        text = if (isDownloading) {
                            "Baixando ${(downloadProgress * 100).toInt()}%..."
                        } else {
                            "Baixar atualização (${availableRelease.tagName})"
                        },
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // 2. Novidades
        OemCard(
            onClick = onOpenChangelog,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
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
                        imageVector = Icons.Outlined.NewReleases,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Novidades",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Veja as implementações e melhorias das atualizações.",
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

        // 3. Versão / Licença (GRÁTIS vs PRO)
        OemCard(
            onClick = onOpenLicense,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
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
                        imageVector = Icons.Outlined.Verified,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Versão",
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (licenseState.isPro) {
                                "Licença ativa — toque para gerenciar"
                            } else {
                                "Toque para ativar sua licença PRO"
                            },
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 13.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (licenseState.isPro) theme.accentSoft else palette.surfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (licenseState.isPro) theme.accent.copy(alpha = 0.6f) else palette.border
                    )
                ) {
                    Text(
                        text = licenseState.badgeLabel,
                        color = if (licenseState.isPro) theme.accent else palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangelogSheet(
    remoteRelease: AppReleaseInfo?,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemBottomSheetPanel(
        title = "Novidades",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = theme.accent, fontFamily = theme.uiFont)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (remoteRelease?.isUpdateAvailable == true && remoteRelease.releaseNotes.isNotBlank()) {
                Text(
                    text = "Disponível: ${remoteRelease.tagName}",
                    color = theme.accent,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Text(
                    text = remoteRelease.releaseNotes,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontSize = 13.sp
                )
                HorizontalDivider(color = palette.border)
            }

            AppUpdateChecker.builtInChangelog.forEach { (versionTitle, items) ->
                Text(
                    text = versionTitle,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                items.forEach { bullet ->
                    Text(
                        text = "• $bullet",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun BugReportFallbackSheet(
    onCopyEmail: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemBottomSheetPanel(
        title = "Reportar bug / Feedback",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = theme.accent, fontFamily = theme.uiFont)
                }
            }
        }
    ) {
        Text(
            text = "Entre em contato pelo e-mail abaixo:",
            color = palette.textSecondary,
            fontFamily = theme.uiFont,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = SUPPORT_EMAIL,
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onCopyEmail,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copiar e-mail",
                        tint = theme.accent
                    )
                }
            }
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
    onOpenLauncherChooser: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OemCard(
            borderColor = theme.accent.copy(alpha = 0.45f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trocar ou Escolher Launcher Padrão",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.5.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Você nunca fica preso ao DriveOS. Toque para alternar facilmente para o launcher original da multimídia ou outro app de início.",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 12.5.sp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onOpenLauncherChooser,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    )
                ) {
                    Text("Escolher", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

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

@Composable
private fun ProPillBadge(label: String) {
    val theme = LocalDriveOsTheme.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = theme.accentSoft,
        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.55f))
    ) {
        Text(
            text = label,
            color = theme.accent,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ProFeatureGateCard(
    title: String,
    subtitle: String,
    highlights: List<String>,
    onActivateClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(22.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = theme.accentSoft,
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    ProPillBadge(label = "PRO")
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            highlights.forEach { bullet ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = bullet,
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onActivateClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = theme.accent,
                contentColor = theme.onAccent
            ),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Ativar licença PRO",
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun LicenseSheet(
    licenseState: LicenseState,
    onActivateKey: (String, (LicenseActivationResult) -> Unit) -> Unit,
    onDeactivate: () -> Unit,
    onCopyPurchaseLink: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    var keyInput by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isValidating by remember { mutableStateOf(false) }

    val qrBitmap = remember {
        runCatching {
            QrCodeBitmapGenerator.generateQrBitmap(PRO_PURCHASE_WHATSAPP_URL, 420)
        }.getOrNull()
    }

    OemBottomSheetPanel(
        title = "Licença DriveOS",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = theme.accent, fontFamily = theme.uiFont)
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: WhatsApp QR Code to purchase PRO
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(196.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(164.dp)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR Code WhatsApp para versão PRO",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Adquirir PRO no WhatsApp",
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = PRO_PURCHASE_WHATSAPP_DISPLAY,
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onCopyPurchaseLink,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Copiar link",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontSize = 11.sp
                    )
                }
            }

            // Right: Status + Activation input
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Status atual:",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (licenseState.isPro) theme.accentSoft else palette.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (licenseState.isPro) theme.accent.copy(alpha = 0.6f) else palette.border
                        )
                    ) {
                        Text(
                            text = licenseState.badgeLabel,
                            color = if (licenseState.isPro) theme.accent else palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                if (licenseState.isPro) {
                    Text(
                        text = "Todos os recursos PRO estão liberados sem restrições: OBD-II completo, GPS Nativo com radares e Backup/Restauração.",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            onDeactivate()
                            feedbackMessage = "Licença removida. Versão GRÁTIS ativa."
                            isError = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Text(
                            text = "Desativar licença neste aparelho",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    Text(
                        text = "Já tem sua chave? Digite abaixo para liberar OBD-II, GPS Nativo e Backup offline:",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = {
                            keyInput = it
                            feedbackMessage = null
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text("Chave de licença") },
                        placeholder = { Text("Digite sua chave PRO") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = theme.accent,
                            unfocusedLabelColor = palette.textSecondary
                        )
                    )
                    Button(
                        onClick = {
                            if (!isValidating) {
                                isValidating = true
                                feedbackMessage = null
                                onActivateKey(keyInput) { result ->
                                    isValidating = false
                                    when (result) {
                                        is LicenseActivationResult.Activated -> {
                                            isError = false
                                            feedbackMessage = "Licença ${result.state.badgeLabel} ativada com sucesso!"
                                            keyInput = ""
                                        }
                                        is LicenseActivationResult.Invalid -> {
                                            isError = true
                                            feedbackMessage = result.reason
                                        }
                                        is LicenseActivationResult.NetworkError -> {
                                            isError = true
                                            feedbackMessage = result.reason
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !isValidating && keyInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent,
                            contentColor = theme.onAccent
                        )
                    ) {
                        if (isValidating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = theme.onAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = "Ativar licença PRO",
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Text(
                        text = feedbackMessage!!,
                        color = if (isError) palette.critical else theme.accent,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupRestoreSheet(
    isBusy: Boolean,
    statusMessage: String?,
    onExportWithPicker: () -> Unit,
    onImportWithPicker: () -> Unit,
    onExportDefaultFolder: () -> Unit,
    onImportDefaultFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemBottomSheetPanel(
        title = "Backup e Restauração",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = theme.accent, fontFamily = theme.uiFont)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Salva em um único arquivo (.driveos): favoritos, cards, aparência, Casa/Trabalho, calibração OBD-II, configurações do GPS e foto do carro.",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 13.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onExportWithPicker,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Exportar (.driveos)", fontFamily = theme.uiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = onImportWithPicker,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restaurar (.driveos)", color = palette.textPrimary, fontFamily = theme.uiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }

            HorizontalDivider(color = palette.border)

            Text(
                text = "Multimídia sem seletor de arquivos? Use a pasta padrão Download/DriveOS:",
                color = palette.textSecondary,
                fontFamily = theme.uiFont,
                fontSize = 12.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onExportDefaultFolder,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text("Salvar em Download/DriveOS", color = palette.textPrimary, fontFamily = theme.uiFont, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onImportDefaultFolder,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text("Ler de Download/DriveOS", color = palette.textPrimary, fontFamily = theme.uiFont, fontSize = 12.sp)
                }
            }

            if (isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = theme.accent,
                    trackColor = palette.border
                )
            }

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    color = theme.accent,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun ProFeaturesHubSection(
    isPro: Boolean,
    onOpenObd: () -> Unit,
    onOpenGps: () -> Unit,
    onOpenGoPro: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!isPro) {
            OemCard(
                onClick = onOpenGoPro,
                borderColor = theme.accent.copy(alpha = 0.55f),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recursos avançados da versão PRO",
                            color = palette.textPrimary,
                            fontFamily = theme.displayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Ative sua chave PRO (ou chave promocional de 30 dias) para liberar OBD-II completo e GPS Nativo com radares.",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 12.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    ProPillBadge(label = "Vire Pro")
                }
            }
        }

        OemCard(
            onClick = onOpenObd,
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(theme.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "OBD-II (ELM327)",
                                color = palette.textPrimary,
                                fontFamily = theme.displayFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp
                            )
                            if (!isPro) ProPillBadge(label = "PRO")
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Adaptador Bluetooth, tamanho da fonte dos clusters, alertas inteligentes, alcance estimado e motor Flex.",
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

        OemCard(
            onClick = onOpenGps,
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF2563EB).copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Navigation,
                            contentDescription = null,
                            tint = Color(0xFF3B82F6),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "GPS Nativo & Radares",
                                color = palette.textPrimary,
                                fontFamily = theme.displayFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp
                            )
                            if (!isPro) ProPillBadge(label = "PRO")
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Mapa estilo Waze na Home, modo Clean, avisos de radar a 500m, cache offline por raio e atalhos Casa/Trabalho.",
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
    }
}

@Composable
private fun VwPlayThemeConfigSection(
    settings: LauncherSettings,
    onVwPlayFontScaleChange: (FontScalePreset) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    OemCard(
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OemSectionTitle(
            title = "Tamanho da fonte — Volkswagen (VW Play)",
            subtitle = "Ajusta independentemente as fontes do velocímetro, autonomia e barra inferior do tema VW Play sem cortar ou sobrepor."
        )
        Spacer(modifier = Modifier.height(14.dp))
        OemSegmentedControl(
            options = FontScalePreset.entries,
            selected = settings.vwPlayFontScale,
            labelProvider = { it.label },
            onSelect = onVwPlayFontScaleChange,
            fillWidth = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Escala atual: ${(settings.vwPlayFontScale.factor * 100).roundToInt()}% (${settings.vwPlayFontScale.label})",
            color = palette.textSecondary,
            fontFamily = theme.uiFont,
            fontSize = 12.5.sp
        )
    }
}

@Composable
private fun VireProLandingSection(
    licenseState: LicenseState,
    onOpenLicenseSheet: () -> Unit,
    onCopyWhatsApp: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val qrBitmap = remember {
        runCatching { QrCodeBitmapGenerator.generateQrBitmap(PRO_PURCHASE_WHATSAPP_URL, sizePx = 360) }.getOrNull()
    }
    val expiresFormatted = remember(licenseState.expiresAtEpochMs) {
        licenseState.expiresAtEpochMs?.let { ms ->
            java.text.SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(java.util.Date(ms))
        }
    }

    val benefits = remember {
        listOf(
            "Temas de Montadoras" to "Volkswagen (VW Play), BMW iDrive e Pioneer retrô, leves e personalizáveis.",
            "OBD-II ELM327 Completo" to "Painel de clusters, computador de bordo, autonomia estimada, mapa de velocidade, DTCs em português e alertas sobre Waze/Maps.",
            "GPS Nativo + Radares" to "Mapa na tela inicial, modo Clean minimalista, cache offline por raio (10 a 50 km) e alertas de radar configuráveis.",
            "Backup Completo (.driveos)" to "Salve e restaure todas as suas configurações, temas, favoritos e calibração em 1 toque."
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Hero Banner Card
        OemCard(
            borderColor = if (licenseState.isPro) palette.ok.copy(alpha = 0.65f) else theme.accent.copy(alpha = 0.7f),
            contentPadding = PaddingValues(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (licenseState.isPro) palette.ok.copy(alpha = 0.16f) else theme.accentSoft)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (licenseState.isPro) "LICENÇA ${licenseState.badgeLabel} ATIVA ✓" else "DRIVEOS PRO",
                            color = if (licenseState.isPro) palette.ok else theme.accent,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (licenseState.isPro) {
                            "Sua multimídia está no nível máximo!"
                        } else {
                            "Transforme sua multimídia em um cockpit de montadora"
                        },
                        color = palette.textPrimary,
                        fontFamily = theme.displayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            licenseState.isPro && expiresFormatted != null ->
                                "Licença promocional ativa até $expiresFormatted. Ao expirar, o app volta ao modo Grátis sem apagar nenhuma configuração."
                            licenseState.isPro ->
                                "Todos os temas, OBD-II, GPS Nativo com radares e Backup estão liberados neste aparelho."
                            else ->
                                "Sem anúncios, sem mensalidade abusiva e feito sob medida para rodar liso até em multimídias de 2 GB de RAM."
                        },
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 13.5.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenLicenseSheet,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.accent,
                                contentColor = theme.onAccent
                            )
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (licenseState.isPro) "Gerenciar Chave" else "Ativar Chave PRO",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp
                            )
                        }
                        if (!licenseState.isPro) {
                            OutlinedButton(
                                onClick = onCopyWhatsApp,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp", color = palette.textPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                }

                if (!licenseState.isPro && qrBitmap != null) {
                    Spacer(modifier = Modifier.width(18.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(126.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(6.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR Code WhatsApp DriveOS PRO",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Comprar via WhatsApp",
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Benefits Grid
        OemCard(
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OemSectionTitle(
                title = "Tudo o que você desbloqueia no PRO",
                subtitle = "A versão Grátis continua completa para o dia a dia — o PRO libera os recursos avançados."
            )
            Spacer(modifier = Modifier.height(10.dp))
            benefits.forEachIndexed { idx, (title, desc) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(theme.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = palette.textPrimary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        )
                        Text(
                            text = desc,
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 12.5.sp
                        )
                    }
                }
                if (idx < benefits.lastIndex) {
                    HorizontalDivider(color = palette.border.copy(alpha = 0.6f), thickness = 0.5.dp)
                }
            }
        }
    }
}
