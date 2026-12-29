package com.driveos.feature.obd.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.driveos.core.telemetry.FuelType
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.core.telemetry.TripTrackPoint
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.feature.obd.data.preferences.ClusterFontScale
import com.driveos.feature.obd.data.preferences.ObdSettings
import com.driveos.feature.obd.data.preferences.RangeCalculationMode
import com.driveos.feature.obd.domain.model.ActiveAlert
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.domain.model.DashboardLayoutPreset
import com.driveos.feature.obd.domain.model.DtcScanResult
import com.driveos.feature.obd.domain.model.TripState
import com.driveos.feature.obd.obd.model.BluetoothDeviceItem
import com.driveos.feature.obd.obd.model.ConnectionState
import com.driveos.feature.obd.obd.model.ElmDeviceInfo
import com.driveos.feature.obd.obd.model.ElmLogEntry
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.ObdSnapshot
import com.driveos.feature.obd.obd.model.SimulatorScenario
import com.driveos.feature.obd.obd.transport.BluetoothSppTransport
import com.driveos.feature.obd.service.DisconnectReason
import com.driveos.feature.obd.service.ObdCoordinatorHost
import com.driveos.feature.obd.service.PermissionHelper
import com.driveos.feature.obd.service.PermissionSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ObdUiState(
    val settings: ObdSettings = ObdSettings(),
    val vehicleProfile: UnifiedVehicleProfile = UnifiedVehicleProfile(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val snapshot: ObdSnapshot = ObdSnapshot(),
    val supportedPids: Set<Int> = emptySet(),
    val deviceInfo: ElmDeviceInfo = ElmDeviceInfo(),
    val tripState: TripState = TripState(),
    val activeAlerts: List<ActiveAlert> = emptyList(),
    val dtcScanResult: DtcScanResult? = null,
    val isScanningDtcs: Boolean = false,
    val elmLogs: List<ElmLogEntry> = emptyList(),
    val pairedDevices: List<BluetoothDeviceItem> = emptyList(),
    val permissions: PermissionSummary = PermissionSummary(
        hasBluetoothConnect = false,
        hasPostNotifications = false,
        canDrawOverlays = false,
        isAndroid13OrHigher = false
    ),
    val feedbackMessage: String? = null
)

class ObdViewModel(application: Application) : AndroidViewModel(application) {

    private val coordinator = requireNotNull((application as? ObdCoordinatorHost)?.obdCoordinator) {
        "Application must implement ObdCoordinatorHost to host OBD UI."
    }
    private val settingsRepo = coordinator.settingsRepository
    private val vehicleProfileRepo = coordinator.vehicleProfileRepository
    private val dtcRepo = coordinator.dtcRepository
    private val overlayController = coordinator.alertOverlayController

    private val _pairedDevices = MutableStateFlow<List<BluetoothDeviceItem>>(emptyList())
    private val _permissions = MutableStateFlow(PermissionHelper.check(application))
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private val settingsBundleFlow = combine(
        settingsRepo.settingsFlow,
        vehicleProfileRepo.profileFlow
    ) { settings, profile ->
        settings to profile
    }

    private val coreFlow = combine(
        settingsBundleFlow,
        coordinator.connectionState,
        coordinator.snapshot,
        coordinator.supportedPids,
        coordinator.deviceInfo
    ) { (settings, profile), conn, snap, pids, info ->
        CoreBundle(settings, profile, conn, snap, pids, info)
    }

    private val domainFlow = combine(
        coordinator.tripState,
        coordinator.activeAlerts,
        coordinator.dtcScanResult,
        coordinator.isScanningDtcs,
        coordinator.elmLogs
    ) { trip, alerts, dtc, scanning, logs ->
        DomainBundle(trip, alerts, dtc, scanning, logs)
    }

    val uiState: StateFlow<ObdUiState> = combine(
        coreFlow,
        domainFlow,
        _pairedDevices,
        _permissions,
        _feedbackMessage
    ) { core, domain, paired, perms, feedback ->
        ObdUiState(
            settings = core.settings,
            vehicleProfile = core.profile,
            connectionState = core.conn,
            snapshot = core.snap,
            supportedPids = core.pids,
            deviceInfo = core.info,
            tripState = domain.trip,
            activeAlerts = domain.alerts,
            dtcScanResult = domain.dtc,
            isScanningDtcs = domain.scanning,
            elmLogs = domain.logs,
            pairedDevices = paired,
            permissions = perms,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ObdUiState(permissions = PermissionHelper.check(application))
    )

    init {
        refreshEnvironment()
    }

    fun refreshEnvironment() {
        val app = getApplication<Application>()
        val perms = PermissionHelper.check(app)
        _permissions.value = perms
        _pairedDevices.value = if (perms.hasBluetoothConnect) {
            BluetoothSppTransport.getPairedDevices(app)
        } else {
            emptyList()
        }
    }

    fun consumeFeedback() {
        _feedbackMessage.value = null
    }

    private fun postFeedback(message: String) {
        _feedbackMessage.value = message
    }

    // Connection & Simulator
    fun connectBluetooth(device: BluetoothDeviceItem) {
        coordinator.connectBluetooth(device.address, device.name)
    }

    fun reconnectLastOrSimulator() {
        val s = uiState.value.settings
        when {
            s.simulatorEnabled -> coordinator.connectSimulator(s.simulatorScenario)
            s.lastDeviceAddress.isNotBlank() -> coordinator.connectBluetooth(
                s.lastDeviceAddress,
                s.lastDeviceName.ifBlank { "ELM327" }
            )
            else -> postFeedback("Selecione um adaptador Bluetooth ou ative o Modo Simulador nos Ajustes OBD.")
        }
    }

    fun disconnect() {
        coordinator.disconnect(DisconnectReason.USER_STOPPED)
    }

    fun setSimulatorEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSimulatorEnabled(enabled) }
    }

    fun setSimulatorScenario(scenario: SimulatorScenario) {
        viewModelScope.launch { settingsRepo.setSimulatorScenario(scenario) }
    }

    // Dashboard Layout & Slots
    fun setLayoutPreset(preset: DashboardLayoutPreset) {
        viewModelScope.launch { settingsRepo.setLayoutPreset(preset) }
    }

    fun updateSlotPid(preset: DashboardLayoutPreset, slotIndex: Int, pidId: ObdPidId) {
        viewModelScope.launch { settingsRepo.updateSlotPid(preset, slotIndex, pidId) }
    }

    fun resetLayoutSlots(preset: DashboardLayoutPreset) {
        viewModelScope.launch {
            settingsRepo.resetLayoutSlots(preset)
            postFeedback("Slots restaurados para o padrão do layout.")
        }
    }

    val currentTripTrack: StateFlow<List<TripTrackPoint>> = coordinator.currentTripTrack

    fun loadArchivedTripTrack(tripId: Long): List<TripTrackPoint> =
        coordinator.loadArchivedTripTrack(tripId)

    // Trip & Quick Flex Fuel Switch
    fun resetTrip() {
        coordinator.resetTrip()
        postFeedback("Viagem salva no resumo e zerada.")
    }

    fun resetAverageSpeed() {
        coordinator.resetAverageSpeed()
        postFeedback("Cálculo da velocidade média reiniciado.")
    }

    fun clearTripHistory() {
        coordinator.clearTripHistory()
        postFeedback("Histórico de viagens limpo.")
    }

    fun setFuelTypeQuick(fuelType: FuelType) {
        viewModelScope.launch { vehicleProfileRepo.setFuelType(fuelType) }
    }

    // Alerts & Overlay
    fun silenceAlert(type: AlertType) {
        coordinator.silenceAlert(type)
    }

    fun testFloatingBanner() {
        val app = getApplication<Application>()
        val perms = PermissionHelper.check(app)
        _permissions.value = perms
        overlayController.showTestBanner(playAudio = uiState.value.settings.criticalAlertAudioEnabled)
        if (perms.canDrawOverlays) {
            postFeedback("Banner flutuante exibido no topo da tela.")
        } else {
            postFeedback("Permissão de sobreposição ausente — fallback enviado como notificação heads-up.")
        }
    }

    // Diagnostics & Reports
    fun scanDtcs() {
        coordinator.scanDtcs()
    }

    fun clearDtcs() {
        coordinator.clearDtcs { _, msg ->
            postFeedback(msg)
        }
    }

    fun copyDtcReportToClipboard() {
        val state = uiState.value
        val scan = state.dtcScanResult ?: DtcScanResult(scannedAtMs = System.currentTimeMillis())
        val report = dtcRepo.buildShareableReport(scan, state.vehicleProfile, state.snapshot)
        copyToClipboard("Relatório DriveOS OBD-II", report)
        postFeedback("Relatório de diagnóstico copiado! Cole no WhatsApp ou numa IA.")
    }

    fun shareDtcReport(context: Context) {
        val state = uiState.value
        val scan = state.dtcScanResult ?: DtcScanResult(scannedAtMs = System.currentTimeMillis())
        val report = dtcRepo.buildShareableReport(scan, state.vehicleProfile, state.snapshot)
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Relatório DriveOS OBD-II — ${state.vehicleProfile.name}")
                putExtra(Intent.EXTRA_TEXT, report)
            }
            val chooser = Intent.createChooser(intent, "Compartilhar relatório OBD-II").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            copyToClipboard("Relatório DriveOS OBD-II", report)
            postFeedback("Relatório copiado para a área de transferência.")
        }
    }

    fun copyElmLogToClipboard() {
        val text = coordinator.exportElmLogText()
        copyToClipboard("Log ELM327 DriveOS", text)
        postFeedback("Log ELM327 copiado para a área de transferência.")
    }

    // OBD Settings
    fun setSpeedSourcePreference(preference: SpeedSourcePreference) {
        viewModelScope.launch { settingsRepo.setSpeedSourcePreference(preference) }
    }

    fun setRangeCalculationMode(mode: RangeCalculationMode) {
        viewModelScope.launch { settingsRepo.setRangeCalculationMode(mode) }
    }

    fun setClusterFontScale(scale: ClusterFontScale) {
        viewModelScope.launch { settingsRepo.setClusterFontScale(scale) }
    }

    fun setShowObdOnHome(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setShowObdOnHome(enabled) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoReconnect(enabled) }
    }

    fun setCloneCompatMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setCloneCompatMode(enabled) }
    }

    fun setBackgroundMonitoring(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBackgroundMonitoring(enabled) }
    }

    fun setCriticalAlertAudio(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setCriticalAlertAudio(enabled) }
    }

    fun setAlertTypeEnabled(type: AlertType, enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAlertTypeEnabled(type, enabled) }
    }

    fun openBluetoothSettings() {
        if (!PermissionHelper.openBluetoothSettings(getApplication())) {
            postFeedback("Não foi possível abrir as Configurações de Bluetooth neste aparelho.")
        }
    }

    fun openOverlaySettings() {
        if (!PermissionHelper.openOverlaySettings(getApplication())) {
            postFeedback("Este aparelho não expõe a tela de sobreposição — o app usará notificação heads-up.")
        }
    }

    fun openAppDetailsSettings() {
        PermissionHelper.openAppDetailsSettings(getApplication())
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private data class CoreBundle(
        val settings: ObdSettings,
        val profile: UnifiedVehicleProfile,
        val conn: ConnectionState,
        val snap: ObdSnapshot,
        val pids: Set<Int>,
        val info: ElmDeviceInfo
    )

    private data class DomainBundle(
        val trip: TripState,
        val alerts: List<ActiveAlert>,
        val dtc: DtcScanResult?,
        val scanning: Boolean,
        val logs: List<ElmLogEntry>
    )
}
