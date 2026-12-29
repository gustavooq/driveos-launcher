package com.driveos.feature.obd.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.driveos.core.telemetry.GlobalObdAlert
import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.telemetry.ObdHomeTelemetry
import com.driveos.core.telemetry.ObdSpeedReading
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.core.telemetry.TripTrackPoint
import com.driveos.core.telemetry.TripTrackRecorder
import com.driveos.core.telemetry.TripTrackStorage
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.telemetry.VehicleProfileRepository
import com.driveos.feature.obd.data.preferences.ObdSettings
import com.driveos.feature.obd.data.preferences.ObdSettingsRepository
import com.driveos.feature.obd.domain.alerts.SmartAlertEngine
import com.driveos.feature.obd.domain.dtc.OfflineDtcRepository
import com.driveos.feature.obd.domain.model.ActiveAlert
import com.driveos.feature.obd.domain.model.AlertSeverity
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.domain.model.DtcScanResult
import com.driveos.feature.obd.domain.model.TripState
import com.driveos.feature.obd.domain.model.toSummaryRecordOrNull
import com.driveos.feature.obd.domain.trip.TripComputerEngine
import com.driveos.feature.obd.obd.model.ConnectionState
import com.driveos.feature.obd.obd.model.ElmDeviceInfo
import com.driveos.feature.obd.obd.model.ElmLogEntry
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.ObdSnapshot
import com.driveos.feature.obd.obd.model.SimulatorScenario
import com.driveos.feature.obd.obd.protocol.ConnectionPolicy
import com.driveos.feature.obd.obd.protocol.Elm327Parser
import com.driveos.feature.obd.obd.protocol.Elm327Session
import com.driveos.feature.obd.obd.protocol.ElmErrorKind
import com.driveos.feature.obd.obd.protocol.ObdTransport
import com.driveos.feature.obd.obd.protocol.ObdTransportException
import com.driveos.feature.obd.obd.protocol.PriorityPollingScheduler
import com.driveos.feature.obd.obd.transport.BluetoothSppTransport
import com.driveos.feature.obd.obd.transport.SimulatedObdTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

interface ObdCoordinatorHost {
    val obdCoordinator: ObdRuntimeCoordinator
}

/**
 * Single source of truth coordinating ELM327 connection, polling, ignition sleep,
 * background foreground-service lifecycle, trip persistence, smart alerts, DTC scans,
 * and shared telemetry contracts for DriveOS Launcher.
 */
class ObdRuntimeCoordinator(
    private val context: Context,
    val settingsRepository: ObdSettingsRepository,
    val vehicleProfileRepository: VehicleProfileRepository,
    val dtcRepository: OfflineDtcRepository,
    val alertOverlayController: AlertOverlayController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val scheduler = PriorityPollingScheduler()
    private val tripEngine = TripComputerEngine()
    private val tripTrackRecorder = TripTrackRecorder()
    private val tripTrackStorage = TripTrackStorage(context)
    private val alertEngine = SmartAlertEngine()
    private val lifecycleLock = Any()
    private val tripLock = Any()
    private var lastArchivedTripUpdatedMs: Long = 0L
    private val alertLock = Any()
    private val wakeReconnectPolicy = ObdWakeReconnectPolicy()
    private val monotonicClockMs: () -> Long = { SystemClock.elapsedRealtime() }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _snapshot = MutableStateFlow(ObdSnapshot())
    val snapshot: StateFlow<ObdSnapshot> = _snapshot.asStateFlow()

    private val _supportedPids = MutableStateFlow<Set<Int>>(emptySet())
    val supportedPids: StateFlow<Set<Int>> = _supportedPids.asStateFlow()

    private val _deviceInfo = MutableStateFlow(ElmDeviceInfo())
    val deviceInfo: StateFlow<ElmDeviceInfo> = _deviceInfo.asStateFlow()

    private val _tripState = MutableStateFlow(TripState())
    val tripState: StateFlow<TripState> = _tripState.asStateFlow()

    private val _currentTripTrack = MutableStateFlow<List<TripTrackPoint>>(emptyList())
    val currentTripTrack: StateFlow<List<TripTrackPoint>> = _currentTripTrack.asStateFlow()

    private val _activeAlerts = MutableStateFlow<List<ActiveAlert>>(emptyList())
    val activeAlerts: StateFlow<List<ActiveAlert>> = _activeAlerts.asStateFlow()

    private val _dtcScanResult = MutableStateFlow<DtcScanResult?>(null)
    val dtcScanResult: StateFlow<DtcScanResult?> = _dtcScanResult.asStateFlow()

    private val _isScanningDtcs = MutableStateFlow(false)
    val isScanningDtcs: StateFlow<Boolean> = _isScanningDtcs.asStateFlow()

    private val _elmLogs = MutableStateFlow<List<ElmLogEntry>>(emptyList())
    val elmLogs: StateFlow<List<ElmLogEntry>> = _elmLogs.asStateFlow()

    private val _obdSpeedFlow = MutableStateFlow<ObdSpeedReading?>(null)
    val obdSpeedFlow: StateFlow<ObdSpeedReading?> = _obdSpeedFlow.asStateFlow()

    private val _speedSourcePreference = MutableStateFlow(SpeedSourcePreference.AUTO_OBD_FIRST)
    val speedSourcePreference: StateFlow<SpeedSourcePreference> = _speedSourcePreference.asStateFlow()

    val obdHomeTelemetry: StateFlow<ObdHomeTelemetry> = combine(
        _connectionState,
        _snapshot,
        _tripState,
        _activeAlerts,
        settingsRepository.settingsFlow
    ) { conn, snap, trip, alerts, obdSettings ->
        val isStreaming = conn is ConnectionState.Streaming
        val isConnected = isStreaming || conn is ConnectionState.WaitingIgnition
        val isSimulator = (conn as? ConnectionState.Streaming)?.isSimulator == true
        val globalAlerts = alerts.filter { !it.isSilenced }.map { alert ->
            GlobalObdAlert(
                id = alert.type.name,
                title = alert.title,
                message = alert.message,
                metricBadge = alert.metricBadge,
                isCritical = alert.severity == AlertSeverity.CRITICAL,
                opensDiagnostics = alert.type == AlertType.MIL_ACTIVE
            )
        }
        val history = obdSettings.tripHistory
        val longDist = trip.distanceKm + history.sumOf { it.distanceKm }
        val longElapsed = trip.elapsedSeconds + history.sumOf { it.elapsedSeconds }
        val longAvgSpeed = if (longElapsed > 1.0) longDist / (longElapsed / 3600.0) else 0.0
        val fuelSamples = buildList {
            trip.averageKmPerL?.let { add(it) }
            history.mapNotNull { it.averageKmPerL }.forEach { add(it) }
        }
        val longAvgFuel = if (fuelSamples.isNotEmpty()) fuelSamples.average() else null

        ObdHomeTelemetry(
            isConnected = isConnected,
            isStreaming = isStreaming,
            isSimulator = isSimulator,
            speedKmh = if (isStreaming) snap.speedKmh?.roundToInt() else null,
            rpm = if (isStreaming) snap.rpm?.roundToInt() else null,
            coolantTempC = if (isConnected) snap.coolantTempC?.roundToInt() else null,
            batteryVoltage = if (isConnected) snap.batteryVoltage else null,
            instantFuelKmL = if (isStreaming) trip.instantKmPerL else null,
            averageFuelKmL = trip.averageKmPerL,
            fuelLiters = snap.values[ObdPidId.FUEL_LEVEL_LITERS],
            fuelLevelPct = snap.values[ObdPidId.FUEL_LEVEL]?.roundToInt(),
            estimatedRangeKm = snap.values[ObdPidId.ESTIMATED_RANGE]?.roundToInt(),
            tripDistanceKm = trip.distanceKm,
            tripElapsedSeconds = trip.elapsedSeconds,
            tripAverageSpeedKmh = trip.averageSpeedKmh,
            longTermDistanceKm = longDist,
            longTermElapsedSeconds = longElapsed,
            longTermAverageSpeedKmh = longAvgSpeed,
            longTermAverageFuelKmL = longAvgFuel,
            activeAlerts = globalAlerts
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = ObdHomeTelemetry()
    )

    @Volatile
    private var latestSettings: ObdSettings = ObdSettings()

    @Volatile
    private var latestVehicleProfile: UnifiedVehicleProfile = UnifiedVehicleProfile()

    @Volatile
    private var isAppInForeground: Boolean = false

    @Volatile
    private var visibleDashboardPids: List<ObdPidId> = ObdSettings.DEFAULT_CLUSTER_SLOTS

    @Volatile
    private var lastDisconnectReason: DisconnectReason = DisconnectReason.NONE

    @Volatile
    private var lastAutoReconnectAttemptMs: Long? = null

    private val initialConfigLoaded = CompletableDeferred<Unit>()

    @Volatile
    private var connectionJob: Job? = null

    @Volatile
    private var pendingCleanupJob: Job? = null

    @Volatile
    private var activeSession: Elm327Session? = null

    @Volatile
    private var lastSession: Elm327Session? = null

    @Volatile
    private var activeTransport: ObdTransport? = null

    @Volatile
    private var lastTripPersistMs: Long = 0L

    init {
        scope.launch {
            val initialProfile = vehicleProfileRepository.profileFlow.first()
            latestVehicleProfile = initialProfile

            val initialSettings = settingsRepository.settingsFlow.first()
            latestSettings = initialSettings
            visibleDashboardPids = initialSettings.activeSlots
            _speedSourcePreference.value = initialSettings.speedSourcePreference
            val restoredTrip = synchronized(tripLock) {
                tripEngine.restoreFromSnapshot(initialSettings.savedTripSnapshot)
                tripEngine.currentState
            }
            _tripState.value = restoredTrip
            initialConfigLoaded.complete(Unit)

            launch {
                vehicleProfileRepository.profileFlow.collect { profile ->
                    latestVehicleProfile = profile
                    val state = _connectionState.value
                    if (state is ConnectionState.Streaming || state is ConnectionState.WaitingIgnition) {
                        evaluateAlerts(_snapshot.value)
                    }
                }
            }

            settingsRepository.settingsFlow.collect { updated ->
                val prevSim = latestSettings.simulatorEnabled
                val prevScenario = latestSettings.simulatorScenario
                latestSettings = updated
                visibleDashboardPids = updated.activeSlots
                _speedSourcePreference.value = updated.speedSourcePreference

                val prunedAlerts = synchronized(alertLock) {
                    alertEngine.pruneDisabled(updated.disabledAlertTypes)
                }
                _activeAlerts.value = prunedAlerts
                if (prunedAlerts.none { !it.isSilenced }) {
                    alertOverlayController.dismissOverlay()
                }

                if (updated.simulatorScenario != prevScenario) {
                    (activeTransport as? SimulatedObdTransport)?.scenario = updated.simulatorScenario
                }
                if (updated.simulatorEnabled != prevSim) {
                    if (updated.simulatorEnabled) {
                        lastDisconnectReason = DisconnectReason.NONE
                        connectSimulator(updated.simulatorScenario)
                    } else if (activeTransport?.isSimulator == true) {
                        disconnect(DisconnectReason.USER_STOPPED)
                    }
                }
            }
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        isAppInForeground = inForeground
        if (inForeground) {
            alertOverlayController.dismissOverlay()
            maybeAutoReconnectOnWakeOrResume()
        } else {
            persistTripSnapshotNow()
            val transport = activeTransport
            if (transport != null && !transport.isSimulator && !latestSettings.backgroundMonitoringEnabled) {
                disconnect(DisconnectReason.BACKGROUND_OFF)
            }
        }
    }

    fun onScreenWakeOrResume() {
        maybeAutoReconnectOnWakeOrResume()
    }

    private fun maybeAutoReconnectOnWakeOrResume() {
        scope.launch {
            initialConfigLoaded.await()
            val s = latestSettings
            val state = _connectionState.value
            val isDisconnectedOrError = state is ConnectionState.Disconnected || state is ConnectionState.Error
            if (!isDisconnectedOrError) return@launch

            if (s.simulatorEnabled) {
                if (lastDisconnectReason != DisconnectReason.USER_STOPPED) {
                    connectSimulator(s.simulatorScenario)
                }
                return@launch
            }

            val nowMono = monotonicClockMs()
            val shouldReconnect = wakeReconnectPolicy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = s.autoReconnectOnStart,
                hasSavedDevice = s.lastDeviceAddress.isNotBlank(),
                hasBluetoothPermission = PermissionHelper.hasBluetoothConnect(context),
                isSimulatorEnabled = s.simulatorEnabled,
                isDisconnectedOrError = true,
                lastDisconnectReason = lastDisconnectReason,
                lastAttemptMs = lastAutoReconnectAttemptMs,
                nowMs = nowMono
            )
            if (shouldReconnect) {
                lastAutoReconnectAttemptMs = nowMono
                connectBluetooth(s.lastDeviceAddress, s.lastDeviceName.ifBlank { "ELM327" })
            }
        }
    }

    fun connectSimulator(scenario: SimulatorScenario = latestSettings.simulatorScenario) {
        lastDisconnectReason = DisconnectReason.NONE
        val simTransport = SimulatedObdTransport(
            initialScenario = scenario,
            simulateQuirkyCloneV21 = false
        )
        startConnectionLoop(
            deviceName = "Simulador (${scenario.label})",
            isBluetoothReal = false,
            transportFactory = { simTransport }
        )
    }

    fun connectBluetooth(address: String, name: String) {
        if (!PermissionHelper.hasBluetoothConnect(context)) {
            lastDisconnectReason = DisconnectReason.ERROR
            stopConnectionLoop()
            stopForegroundServiceIfRunning()
            pauseTripAndClearRuntime()
            _connectionState.value = ConnectionState.Error(
                "Permissão Bluetooth (BLUETOOTH_CONNECT) necessária para conectar ao adaptador."
            )
            return
        }
        lastDisconnectReason = DisconnectReason.NONE
        scope.launch {
            settingsRepository.setLastBluetoothDevice(address, name)
            if (latestSettings.simulatorEnabled) {
                settingsRepository.setSimulatorEnabled(false)
            }
        }
        startConnectionLoop(
            deviceName = name,
            isBluetoothReal = true,
            transportFactory = { BluetoothSppTransport(context, address, name) }
        )
    }

    fun disconnect(reason: DisconnectReason = DisconnectReason.USER_STOPPED) {
        lastDisconnectReason = reason
        stopConnectionLoop()
        stopForegroundServiceIfRunning()
        pauseTripAndClearRuntime()
        _connectionState.value = ConnectionState.Disconnected
    }

    fun onGpsLocationSample(snapshot: LocationSnapshot) {
        if (!snapshot.hasFix) return
        val nowMs = if (snapshot.timestampMs > 0L) snapshot.timestampMs else System.currentTimeMillis()
        val obdReading = _obdSpeedFlow.value
        val speedKmh = if (obdReading != null && (nowMs - obdReading.timestampMs) <= 4_000L) {
            obdReading.speedKmh.toFloat()
        } else {
            snapshot.speedKmh.toFloat()
        }
        val added = synchronized(tripLock) {
            tripTrackRecorder.record(
                lat = snapshot.latitude,
                lng = snapshot.longitude,
                speedKmh = speedKmh,
                timestampMs = nowMs
            )
        }
        if (added) {
            _currentTripTrack.value = synchronized(tripLock) { tripTrackRecorder.snapshot() }
        }
    }

    fun loadArchivedTripTrack(tripId: Long): List<TripTrackPoint> = tripTrackStorage.loadTrack(tripId)

    fun resetTrip() {
        val now = System.currentTimeMillis()
        archiveTripSummaryIfMeaningful(now)
        _tripState.value = synchronized(tripLock) {
            tripTrackRecorder.reset()
            tripEngine.reset(now)
        }
        _currentTripTrack.value = emptyList()
        synchronized(alertLock) { alertEngine.resetTripSilences() }
        _activeAlerts.value = _activeAlerts.value.map { it.copy(isSilenced = false) }
        persistTripSnapshotNow()
    }

    fun resetAverageSpeed() {
        val now = System.currentTimeMillis()
        _tripState.value = synchronized(tripLock) { tripEngine.resetAverageSpeed(now) }
    }

    fun clearTripHistory() {
        scope.launch {
            runCatching {
                settingsRepository.clearTripHistory()
                tripTrackStorage.clearAll()
            }
        }
    }

    private fun archiveTripSummaryIfMeaningful(nowMs: Long) {
        val archived: Pair<com.driveos.feature.obd.domain.model.TripSummaryRecord, List<TripTrackPoint>> =
            synchronized(tripLock) {
                val current = tripEngine.currentState
                if (current.lastUpdatedEpochMs > 0L && current.lastUpdatedEpochMs == lastArchivedTripUpdatedMs) {
                    return@synchronized null
                }
                val candidate = current.toSummaryRecordOrNull(endedAtEpochMs = nowMs) ?: return@synchronized null
                if (current.lastUpdatedEpochMs > 0L) {
                    lastArchivedTripUpdatedMs = current.lastUpdatedEpochMs
                }
                candidate to tripTrackRecorder.snapshot()
            } ?: return
        val (summary, trackPoints) = archived
        scope.launch {
            runCatching {
                tripTrackStorage.saveTrack(summary.id, trackPoints)
                settingsRepository.appendTripSummary(summary)
                val validIds = settingsRepository.settingsFlow.first().tripHistory.map { it.id }.toSet()
                tripTrackStorage.pruneKeeping(validIds)
            }
        }
    }

    fun silenceAlert(type: AlertType) {
        _activeAlerts.value = synchronized(alertLock) { alertEngine.silence(type) }
        alertOverlayController.dismissOverlay()
    }

    fun silenceAlertById(alertId: String) {
        val type = runCatching { AlertType.valueOf(alertId) }.getOrNull() ?: return
        silenceAlert(type)
    }

    fun exportElmLogText(): String {
        val session = activeSession ?: lastSession
        return session?.exportLogText()
            ?: "=== DriveOS Launcher — Log ELM327 ===\nNenhuma sessão ELM327 ativa ou registrada ainda."
    }

    fun scanDtcs() {
        val (session, transport) = synchronized(lifecycleLock) { activeSession to activeTransport }
        if (session == null || transport == null || !transport.isConnected) {
            _dtcScanResult.value = DtcScanResult(
                scannedAtMs = System.currentTimeMillis(),
                errorMessage = "Conecte um adaptador OBD-II (ou ative o Modo Simulador) para escanear códigos."
            )
            return
        }
        if (_isScanningDtcs.value) return

        scope.launch {
            _isScanningDtcs.value = true
            try {
                val raw = session.scanDtcs()
                if (!isSessionActive(session, transport)) return@launch
                val entries = dtcRepository.resolveList(raw.confirmedCodes, raw.pendingCodes)
                val errMsg = if (raw.error != ElmErrorKind.NONE) {
                    "Falha na comunicação com a ECU (${raw.error}). Verifique se a ignição está ligada."
                } else {
                    null
                }
                _dtcScanResult.value = DtcScanResult(
                    scannedAtMs = System.currentTimeMillis(),
                    milStatus = raw.milStatus,
                    entries = entries,
                    errorMessage = errMsg
                )
                if (raw.milStatus != null) {
                    val updatedSnap = _snapshot.value.copy(
                        milStatus = raw.milStatus,
                        timestampMs = System.currentTimeMillis()
                    )
                    _snapshot.value = updatedSnap
                    evaluateAlerts(updatedSnap)
                }
            } catch (e: Exception) {
                if (isSessionActive(session, transport)) {
                    _dtcScanResult.value = DtcScanResult(
                        scannedAtMs = System.currentTimeMillis(),
                        errorMessage = "Erro ao escanear códigos: ${e.message}"
                    )
                }
            } finally {
                _isScanningDtcs.value = false
            }
        }
    }

    fun clearDtcs(onResult: (Boolean, String) -> Unit) {
        val (session, transport) = synchronized(lifecycleLock) { activeSession to activeTransport }
        if (session == null || transport == null || !transport.isConnected) {
            onResult(false, "Adaptador desconectado.")
            return
        }
        scope.launch {
            _isScanningDtcs.value = true
            try {
                val ok = session.clearDtcs()
                if (ok) {
                    delay(400L)
                    if (!isSessionActive(session, transport)) {
                        onResult(false, "Adaptador desconectado.")
                        return@launch
                    }
                    val raw = session.scanDtcs()
                    if (!isSessionActive(session, transport)) {
                        onResult(false, "Adaptador desconectado.")
                        return@launch
                    }
                    val entries = dtcRepository.resolveList(raw.confirmedCodes, raw.pendingCodes)
                    _dtcScanResult.value = DtcScanResult(
                        scannedAtMs = System.currentTimeMillis(),
                        milStatus = raw.milStatus,
                        entries = entries
                    )
                    if (raw.milStatus != null) {
                        val updatedSnap = _snapshot.value.copy(milStatus = raw.milStatus)
                        _snapshot.value = updatedSnap
                        evaluateAlerts(updatedSnap)
                    }
                    onResult(true, "Códigos limpos com sucesso pela ECU.")
                } else {
                    onResult(false, "A ECU não confirmou a limpeza (verifique se o motor está desligado com ignição ligada).")
                }
            } catch (e: Exception) {
                onResult(false, "Falha ao limpar códigos: ${e.message}")
            } finally {
                _isScanningDtcs.value = false
            }
        }
    }

    private fun startConnectionLoop(
        deviceName: String,
        isBluetoothReal: Boolean,
        transportFactory: () -> ObdTransport
    ) {
        _obdSpeedFlow.value = null
        // Transition synchronously so ObdForegroundService observes an active state immediately
        _connectionState.value = ConnectionState.Connecting(deviceName)

        if (isBluetoothReal &&
            latestSettings.backgroundMonitoringEnabled &&
            wakeReconnectPolicy.canStartForegroundService(
                isAppInForeground = isAppInForeground,
                hasBluetoothPermission = PermissionHelper.hasBluetoothConnect(context)
            )
        ) {
            startForegroundServiceSafely()
        } else {
            stopForegroundServiceIfRunning()
        }

        synchronized(lifecycleLock) {
            val previousCleanup = pendingCleanupJob
            val previousJob = connectionJob
            val previousTransport = activeTransport
            pendingCleanupJob = null
            activeTransport = null
            activeSession = null
            previousJob?.cancel()

            val newJob = scope.launch {
                val currentJob = coroutineContext[Job] ?: return@launch
                // Serialize close-before-open so a new RFCOMM socket never races the previous socket close
                previousCleanup?.join()
                runCatching { previousJob?.cancelAndJoin() }
                runCatching { previousTransport?.disconnect() }
                coroutineContext.ensureActive()

                var reconnectAttempt = 0
                var outOfRangeSinceMonoMs: Long? = null

                while (true) {
                    coroutineContext.ensureActive()
                    val transport = transportFactory()
                    lateinit var session: Elm327Session
                    session = Elm327Session(
                        transport = transport,
                        cloneCompatMode = latestSettings.cloneCompatMode,
                        onLogEntry = {
                            if (activeSession === session) {
                                _elmLogs.value = session.getLogsSnapshot()
                            }
                        }
                    )
                    if (!installSessionIfCurrent(currentJob, transport, session)) {
                        return@launch
                    }
                    scheduler.reset()

                    try {
                        _connectionState.value = ConnectionState.Connecting(deviceName)
                        transport.connect()
                        coroutineContext.ensureActive()
                        if (!isSessionActive(session, transport)) {
                            runCatching { transport.disconnect() }
                            return@launch
                        }
                        reconnectAttempt = 0
                        outOfRangeSinceMonoMs = null

                        _connectionState.value = ConnectionState.InitializingElm(deviceName)
                        val initInfo = session.initialize()
                        coroutineContext.ensureActive()
                        if (!isSessionActive(session, transport)) {
                            runCatching { transport.disconnect() }
                            return@launch
                        }
                        _deviceInfo.value = initInfo
                        _elmLogs.value = session.getLogsSnapshot()

                        _connectionState.value = ConnectionState.DiscoveringPids(deviceName)
                        var supported = session.discoverVehicleCapabilities()
                        coroutineContext.ensureActive()
                        if (!isSessionActive(session, transport)) {
                            runCatching { transport.disconnect() }
                            return@launch
                        }
                        _deviceInfo.value = session.deviceInfo
                        _supportedPids.value = supported
                        _elmLogs.value = session.getLogsSnapshot()

                        // If ECU didn't respond to 0100 right away, enter WaitingIgnition instead of dropping BT
                        if (supported.isEmpty()) {
                            when (runWaitingIgnitionLoop(session, transport, deviceName)) {
                                IgnitionWakeResult.CANCELLED -> {
                                    runCatching { transport.disconnect() }
                                    return@launch
                                }
                                IgnitionWakeResult.TIMED_OUT -> {
                                    runCatching { transport.disconnect() }
                                    disconnect(DisconnectReason.IGNITION_TIMEOUT)
                                    return@launch
                                }
                                IgnitionWakeResult.WOKE_UP -> Unit
                            }
                            supported = session.discoverVehicleCapabilities()
                            coroutineContext.ensureActive()
                            if (!isSessionActive(session, transport)) {
                                runCatching { transport.disconnect() }
                                return@launch
                            }
                            _deviceInfo.value = session.deviceInfo
                            _supportedPids.value = supported
                        }

                        // Active Streaming Loop
                        var consecutiveSleepErrors = 0
                        var pollWindowStartMs = monotonicClockMs()
                        var pollsInWindow = 0
                        var currentHz = 0.0
                        val valueMap = mutableMapOf<ObdPidId, Double>()

                        _connectionState.value = ConnectionState.Streaming(
                            deviceName = deviceName,
                            isSimulator = transport.isSimulator,
                            protocolLabel = session.deviceInfo.protocolName,
                            fastCanMode = session.deviceInfo.fastCanSuffixEnabled,
                            pollHz = 0.0
                        )

                        while (transport.isConnected) {
                            coroutineContext.ensureActive()
                            if (!isSessionActive(session, transport)) {
                                runCatching { transport.disconnect() }
                                return@launch
                            }
                            val nowMs = System.currentTimeMillis()

                            // Periodic MIL check
                            if (scheduler.shouldPollMil(nowMs, supported)) {
                                val mil = session.readMilStatus()
                                coroutineContext.ensureActive()
                                if (!isSessionActive(session, transport)) {
                                    runCatching { transport.disconnect() }
                                    return@launch
                                }
                                scheduler.markMilPolled(nowMs)
                                if (mil != null) {
                                    val updated = _snapshot.value.copy(milStatus = mil, timestampMs = nowMs)
                                    _snapshot.value = updated
                                    evaluateAlerts(updated)
                                }
                            }

                            val nextPid = scheduler.nextPid(nowMs, visibleDashboardPids, supported)
                            if (nextPid == null) {
                                delay(250L)
                                continue
                            }

                            val outcome = session.readPid(nextPid)
                            coroutineContext.ensureActive()
                            if (!isSessionActive(session, transport)) {
                                runCatching { transport.disconnect() }
                                return@launch
                            }
                            val afterMs = System.currentTimeMillis()
                            val afterMonoMs = monotonicClockMs()

                            if (outcome.value != null) {
                                consecutiveSleepErrors = 0
                                valueMap[nextPid] = outcome.value

                                // Publish speed freshness only when the SPEED PID itself responded
                                if (nextPid == ObdPidId.SPEED) {
                                    val speedInt = outcome.value.roundToInt().coerceAtLeast(0)
                                    _obdSpeedFlow.value = ObdSpeedReading(speedKmh = speedInt, timestampMs = afterMs)
                                }

                                // Compute derived Boost (bar) when MAP is present
                                val mapVal = valueMap[ObdPidId.MAP_PRESSURE]
                                if (mapVal != null) {
                                    val baro = valueMap[ObdPidId.BARO_PRESSURE] ?: 101.3
                                    valueMap[ObdPidId.BOOST_PRESSURE] = (mapVal - baro) / 100.0
                                }

                                val newSnap = _snapshot.value.copy(
                                    values = valueMap.toMap(),
                                    timestampMs = afterMs
                                )
                                val updatedTrip = synchronized(tripLock) {
                                    tripEngine.update(newSnap, latestVehicleProfile, afterMs)
                                }
                                _tripState.value = updatedTrip

                                // Inject derived trip & tank fuel values into snapshot so any slot can display them
                                val enrichedValues = valueMap.toMutableMap()
                                updatedTrip.instantKmPerL?.let { enrichedValues[ObdPidId.INSTANT_FUEL] = it }
                                updatedTrip.averageKmPerL?.let { enrichedValues[ObdPidId.AVG_FUEL] = it }
                                val fuelPct = valueMap[ObdPidId.FUEL_LEVEL]
                                if (fuelPct != null && fuelPct.isFinite()) {
                                    val clampedPct = fuelPct.coerceIn(0.0, 100.0)
                                    val liters = (clampedPct / 100.0) * latestVehicleProfile.tankCapacityLiters
                                    enrichedValues[ObdPidId.FUEL_LEVEL_LITERS] = liters
                                    val fallbackKmPerL = when (latestVehicleProfile.fuelType) {
                                        com.driveos.core.telemetry.FuelType.ETHANOL_E100 -> 8.0
                                        com.driveos.core.telemetry.FuelType.DIESEL -> 13.5
                                        com.driveos.core.telemetry.FuelType.GASOLINE_E27 -> 11.0
                                    }
                                    val referenceKmPerL = when (latestSettings.rangeCalculationMode) {
                                        com.driveos.feature.obd.data.preferences.RangeCalculationMode.INSTANT_CONSUMPTION ->
                                            updatedTrip.instantKmPerL ?: updatedTrip.averageKmPerL ?: fallbackKmPerL
                                        com.driveos.feature.obd.data.preferences.RangeCalculationMode.AVERAGE_CONSUMPTION ->
                                            updatedTrip.averageKmPerL ?: fallbackKmPerL
                                    }
                                    enrichedValues[ObdPidId.ESTIMATED_RANGE] = (liters * referenceKmPerL).coerceIn(0.0, 1999.0)
                                }
                                val finalSnap = newSnap.copy(values = enrichedValues)
                                _snapshot.value = finalSnap

                                evaluateAlerts(finalSnap)
                                maybePersistTripSnapshot(afterMs)

                                pollsInWindow++
                                val elapsedWin = afterMonoMs - pollWindowStartMs
                                if (elapsedWin >= 2_000L) {
                                    currentHz = pollsInWindow * 1000.0 / elapsedWin
                                    pollsInWindow = 0
                                    pollWindowStartMs = afterMonoMs
                                    _connectionState.value = ConnectionState.Streaming(
                                        deviceName = deviceName,
                                        isSimulator = transport.isSimulator,
                                        protocolLabel = session.deviceInfo.protocolName,
                                        fastCanMode = session.deviceInfo.fastCanSuffixEnabled,
                                        pollHz = currentHz
                                    )
                                }
                            } else if (Elm327Parser.isIgnitionSleepingError(outcome.error)) {
                                consecutiveSleepErrors++
                                if (ConnectionPolicy.shouldEnterWaitingIgnition(consecutiveSleepErrors)) {
                                    _obdSpeedFlow.value = null
                                    synchronized(tripLock) { tripEngine.pauseSampling() }
                                    persistTripSnapshotNow()
                                    when (runWaitingIgnitionLoop(session, transport, deviceName)) {
                                        IgnitionWakeResult.CANCELLED -> {
                                            runCatching { transport.disconnect() }
                                            return@launch
                                        }
                                        IgnitionWakeResult.TIMED_OUT -> {
                                            runCatching { transport.disconnect() }
                                            disconnect(DisconnectReason.IGNITION_TIMEOUT)
                                            return@launch
                                        }
                                        IgnitionWakeResult.WOKE_UP -> Unit
                                    }
                                    consecutiveSleepErrors = 0
                                    supported = session.discoverVehicleCapabilities()
                                    coroutineContext.ensureActive()
                                    if (!isSessionActive(session, transport)) {
                                        runCatching { transport.disconnect() }
                                        return@launch
                                    }
                                    _deviceInfo.value = session.deviceInfo
                                    _supportedPids.value = supported
                                    _connectionState.value = ConnectionState.Streaming(
                                        deviceName = deviceName,
                                        isSimulator = transport.isSimulator,
                                        protocolLabel = session.deviceInfo.protocolName,
                                        fastCanMode = session.deviceInfo.fastCanSuffixEnabled,
                                        pollHz = 0.0
                                    )
                                }
                            }

                            delay(if (transport.isSimulator) 35L else 15L)
                        }
                    } catch (c: CancellationException) {
                        clearSessionIfCurrent(transport, session)
                        runCatching { transport.disconnect() }
                        throw c
                    } catch (e: ObdTransportException) {
                        val stillActive = isSessionActive(session, transport)
                        clearSessionIfCurrent(transport, session)
                        runCatching { transport.disconnect() }
                        if (!stillActive) return@launch

                        _obdSpeedFlow.value = null
                        synchronized(tripLock) { tripEngine.pauseSampling() }
                        persistTripSnapshotNow()

                        if (!isBluetoothReal) {
                            stopForegroundServiceIfRunning()
                            pauseTripAndClearRuntime()
                            lastDisconnectReason = DisconnectReason.ERROR
                            _connectionState.value = ConnectionState.Error(e.message ?: "Erro no simulador.")
                            return@launch
                        }

                        val nowMono = monotonicClockMs()
                        if (outOfRangeSinceMonoMs == null) outOfRangeSinceMonoMs = nowMono
                        val elapsedOutOfRange = nowMono - outOfRangeSinceMonoMs

                        if (ConnectionPolicy.shouldStopServiceForOutOfRange(elapsedOutOfRange, !isAppInForeground)) {
                            disconnect(DisconnectReason.OUT_OF_RANGE)
                            return@launch
                        }

                        reconnectAttempt++
                        val retryMs = ConnectionPolicy.reconnectDelayMs(reconnectAttempt)
                        _connectionState.value = ConnectionState.Reconnecting(
                            deviceName = deviceName,
                            attempt = reconnectAttempt,
                            nextRetrySec = (retryMs / 1000L).toInt()
                        )
                        delay(retryMs)
                    } catch (e: Exception) {
                        val stillActive = isSessionActive(session, transport)
                        clearSessionIfCurrent(transport, session)
                        runCatching { transport.disconnect() }
                        if (!stillActive) return@launch

                        stopForegroundServiceIfRunning()
                        pauseTripAndClearRuntime()
                        lastDisconnectReason = DisconnectReason.ERROR
                        _connectionState.value = ConnectionState.Error(e.message ?: "Erro inesperado na sessão OBD.")
                        return@launch
                    }
                }
            }
            connectionJob = newJob
        }
    }

    private enum class IgnitionWakeResult {
        WOKE_UP,
        TIMED_OUT,
        CANCELLED
    }

    /**
     * Probes ignition gently (5s for first 2 min -> 15s thereafter) while BT remains connected.
     */
    private suspend fun runWaitingIgnitionLoop(
        session: Elm327Session,
        transport: ObdTransport,
        deviceName: String
    ): IgnitionWakeResult {
        _obdSpeedFlow.value = null
        val waitingStartedMonoMs = monotonicClockMs()
        while (true) {
            coroutineContext.ensureActive()
            if (!isSessionActive(session, transport)) return IgnitionWakeResult.CANCELLED

            val elapsed = monotonicClockMs() - waitingStartedMonoMs
            if (ConnectionPolicy.shouldStopServiceForIgnitionOff(elapsed, !isAppInForeground)) {
                return IgnitionWakeResult.TIMED_OUT
            }

            val probeDelayMs = ConnectionPolicy.ignitionProbeDelayMs(elapsed)
            val voltage = runCatching { session.readBatteryAtrvOnly() }.getOrNull()
            coroutineContext.ensureActive()
            if (!isSessionActive(session, transport)) return IgnitionWakeResult.CANCELLED

            if (voltage != null) {
                val idleSnap = ObdSnapshot(
                    values = mapOf(ObdPidId.BATTERY_VOLTAGE to voltage, ObdPidId.RPM to 0.0),
                    timestampMs = System.currentTimeMillis()
                )
                _snapshot.value = idleSnap
                evaluateAlerts(idleSnap)
            }

            _connectionState.value = ConnectionState.WaitingIgnition(
                deviceName = deviceName,
                voltageVolts = voltage,
                probeIntervalSec = (probeDelayMs / 1000L).toInt()
            )

            delay(probeDelayMs)
            coroutineContext.ensureActive()
            if (!isSessionActive(session, transport)) return IgnitionWakeResult.CANCELLED

            if (session.probeIgnition()) {
                coroutineContext.ensureActive()
                return if (isSessionActive(session, transport)) {
                    IgnitionWakeResult.WOKE_UP
                } else {
                    IgnitionWakeResult.CANCELLED
                }
            }
        }
    }

    private fun pauseTripAndClearRuntime() {
        val now = System.currentTimeMillis()
        synchronized(tripLock) { tripEngine.pauseSampling() }
        archiveTripSummaryIfMeaningful(now)
        persistTripSnapshotNow()
        synchronized(alertLock) { alertEngine.clearAll() }
        _activeAlerts.value = emptyList()
        _obdSpeedFlow.value = null
        alertOverlayController.dismissOverlay()
    }

    private fun evaluateAlerts(snapshot: ObdSnapshot) {
        val result = synchronized(alertLock) {
            val state = _connectionState.value
            if (state is ConnectionState.Disconnected || state is ConnectionState.Error) {
                return
            }
            alertEngine.evaluate(
                snapshot = snapshot,
                profile = latestVehicleProfile,
                nowMs = System.currentTimeMillis(),
                disabledTypes = latestSettings.disabledAlertTypes
            )
        }
        _activeAlerts.value = result.activeAlerts
        result.newlyTriggered.forEach { newAlert ->
            alertOverlayController.notifyAlert(
                alert = newAlert,
                showOverlayOrHeadsUp = !isAppInForeground,
                playCriticalAudio = latestSettings.criticalAlertAudioEnabled,
                onSilence = { type -> silenceAlert(type) }
            )
        }
    }

    private fun installSessionIfCurrent(
        expectedJob: Job,
        transport: ObdTransport,
        session: Elm327Session
    ): Boolean = synchronized(lifecycleLock) {
        if (connectionJob !== expectedJob) return false
        activeTransport = transport
        activeSession = session
        lastSession = session
        true
    }

    private fun clearSessionIfCurrent(transport: ObdTransport, session: Elm327Session) {
        synchronized(lifecycleLock) {
            if (activeTransport === transport) activeTransport = null
            if (activeSession === session) activeSession = null
        }
    }

    private fun isSessionActive(session: Elm327Session, transport: ObdTransport): Boolean {
        return activeSession === session && activeTransport === transport
    }

    private fun maybePersistTripSnapshot(nowMs: Long) {
        if (nowMs - lastTripPersistMs >= 30_000L) {
            lastTripPersistMs = nowMs
            persistTripSnapshotNow()
        }
    }

    private fun persistTripSnapshotNow() {
        val snap = synchronized(tripLock) { tripEngine.exportSnapshot() }
        scope.launch {
            runCatching { settingsRepository.saveTripSnapshot(snap) }
        }
    }

    private fun stopConnectionLoop() {
        synchronized(lifecycleLock) {
            val previousCleanup = pendingCleanupJob
            val previousJob = connectionJob
            val previousTransport = activeTransport
            connectionJob = null
            activeTransport = null
            activeSession = null
            previousJob?.cancel()
            if (previousCleanup != null || previousJob != null || previousTransport != null) {
                pendingCleanupJob = scope.launch {
                    previousCleanup?.join()
                    runCatching { previousJob?.cancelAndJoin() }
                    runCatching { previousTransport?.disconnect() }
                }
            }
        }
    }

    private fun startForegroundServiceSafely() {
        if (!wakeReconnectPolicy.canStartForegroundService(
                isAppInForeground = isAppInForeground,
                hasBluetoothPermission = PermissionHelper.hasBluetoothConnect(context)
            )
        ) {
            return
        }
        runCatching {
            val intent = Intent(context, ObdForegroundService::class.java).apply {
                action = ObdForegroundService.ACTION_START
            }
            context.startForegroundService(intent)
        }
    }

    private fun stopForegroundServiceIfRunning() {
        runCatching {
            val intent = Intent(context, ObdForegroundService::class.java).apply {
                action = ObdForegroundService.ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
