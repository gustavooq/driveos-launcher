package com.driveos.feature.obd.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.driveos.core.telemetry.GlobalObdAlert
import com.driveos.core.telemetry.ObdHomeTelemetry
import com.driveos.core.telemetry.ObdSpeedReading
import com.driveos.core.telemetry.SpeedSourcePreference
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    private val alertEngine = SmartAlertEngine()
    private val tripLock = Any()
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
        _activeAlerts
    ) { conn, snap, trip, alerts ->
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

    private var connectionJob: Job? = null
    private var activeSession: Elm327Session? = null
    private var activeTransport: ObdTransport? = null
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
        stopConnectionLoop()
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
            _obdSpeedFlow.value = null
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
        stopConnectionLoop()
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
        synchronized(tripLock) { tripEngine.pauseSampling() }
        persistTripSnapshotNow()
        synchronized(alertLock) { alertEngine.clearAll() }
        _activeAlerts.value = emptyList()
        _obdSpeedFlow.value = null
        _connectionState.value = ConnectionState.Disconnected
    }

    fun resetTrip() {
        val now = System.currentTimeMillis()
        _tripState.value = synchronized(tripLock) { tripEngine.reset(now) }
        synchronized(alertLock) { alertEngine.resetTripSilences() }
        _activeAlerts.value = _activeAlerts.value.map { it.copy(isSilenced = false) }
        persistTripSnapshotNow()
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
        val session = activeSession
        return session?.exportLogText()
            ?: "=== DriveOS Launcher — Log ELM327 ===\nNenhuma sessão ELM327 ativa ou registrada ainda."
    }

    fun scanDtcs() {
        val session = activeSession ?: run {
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
                _dtcScanResult.value = DtcScanResult(
                    scannedAtMs = System.currentTimeMillis(),
                    errorMessage = "Erro ao escanear códigos: ${e.message}"
                )
            } finally {
                _isScanningDtcs.value = false
            }
        }
    }

    fun clearDtcs(onResult: (Boolean, String) -> Unit) {
        val session = activeSession ?: run {
            onResult(false, "Adaptador desconectado.")
            return
        }
        scope.launch {
            _isScanningDtcs.value = true
            try {
                val ok = session.clearDtcs()
                if (ok) {
                    delay(400L)
                    val raw = session.scanDtcs()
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

        connectionJob = scope.launch {
            var reconnectAttempt = 0
            var outOfRangeSinceMonoMs: Long? = null

            while (true) {
                val transport = transportFactory()
                activeTransport = transport
                val session = Elm327Session(
                    transport = transport,
                    cloneCompatMode = latestSettings.cloneCompatMode,
                    onLogEntry = { _elmLogs.value = activeSession?.getLogsSnapshot().orEmpty() }
                )
                activeSession = session
                scheduler.reset()

                try {
                    _connectionState.value = ConnectionState.Connecting(deviceName)
                    transport.connect()
                    reconnectAttempt = 0
                    outOfRangeSinceMonoMs = null

                    _connectionState.value = ConnectionState.InitializingElm(deviceName)
                    val initInfo = session.initialize()
                    _deviceInfo.value = initInfo
                    _elmLogs.value = session.getLogsSnapshot()

                    _connectionState.value = ConnectionState.DiscoveringPids(deviceName)
                    var supported = session.discoverVehicleCapabilities()
                    _deviceInfo.value = session.deviceInfo
                    _supportedPids.value = supported
                    _elmLogs.value = session.getLogsSnapshot()

                    // If ECU didn't respond to 0100 right away, enter WaitingIgnition instead of dropping BT
                    if (supported.isEmpty()) {
                        val wokeUp = runWaitingIgnitionLoop(session, deviceName)
                        if (!wokeUp) {
                            transport.disconnect()
                            disconnect(DisconnectReason.IGNITION_TIMEOUT)
                            return@launch
                        }
                        supported = session.discoverVehicleCapabilities()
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
                        val nowMs = System.currentTimeMillis()

                        // Periodic MIL check
                        if (scheduler.shouldPollMil(nowMs, supported)) {
                            val mil = session.readMilStatus()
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

                            // Inject derived trip fuel values into snapshot so any slot can display them
                            val enrichedValues = valueMap.toMutableMap()
                            updatedTrip.instantKmPerL?.let { enrichedValues[ObdPidId.INSTANT_FUEL] = it }
                            updatedTrip.averageKmPerL?.let { enrichedValues[ObdPidId.AVG_FUEL] = it }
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
                                val wokeUp = runWaitingIgnitionLoop(session, deviceName)
                                if (!wokeUp) {
                                    transport.disconnect()
                                    disconnect(DisconnectReason.IGNITION_TIMEOUT)
                                    return@launch
                                }
                                consecutiveSleepErrors = 0
                                supported = session.discoverVehicleCapabilities()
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
                    runCatching { transport.disconnect() }
                    throw c
                } catch (e: ObdTransportException) {
                    runCatching { transport.disconnect() }
                    _obdSpeedFlow.value = null
                    synchronized(tripLock) { tripEngine.pauseSampling() }
                    persistTripSnapshotNow()

                    if (!isBluetoothReal) {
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
                    runCatching { transport.disconnect() }
                    _obdSpeedFlow.value = null
                    lastDisconnectReason = DisconnectReason.ERROR
                    _connectionState.value = ConnectionState.Error(e.message ?: "Erro inesperado na sessão OBD.")
                    return@launch
                }
            }
        }
    }

    /**
     * Probes ignition gently (5s for first 2 min -> 15s thereafter) while BT remains connected.
     * Returns true if ECU woke up, false if background 15-min battery protection triggered.
     */
    private suspend fun runWaitingIgnitionLoop(session: Elm327Session, deviceName: String): Boolean {
        _obdSpeedFlow.value = null
        val waitingStartedMonoMs = monotonicClockMs()
        while (true) {
            val elapsed = monotonicClockMs() - waitingStartedMonoMs
            if (ConnectionPolicy.shouldStopServiceForIgnitionOff(elapsed, !isAppInForeground)) {
                return false
            }

            val probeDelayMs = ConnectionPolicy.ignitionProbeDelayMs(elapsed)
            val voltage = runCatching { session.readBatteryAtrvOnly() }.getOrNull()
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

            if (session.probeIgnition()) {
                return true
            }
        }
    }

    private fun evaluateAlerts(snapshot: ObdSnapshot) {
        val result = synchronized(alertLock) {
            alertEngine.evaluate(snapshot, latestVehicleProfile, System.currentTimeMillis())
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
        connectionJob?.cancel()
        connectionJob = null
        val oldTransport = activeTransport
        activeTransport = null
        scope.launch {
            runCatching { oldTransport?.disconnect() }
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
