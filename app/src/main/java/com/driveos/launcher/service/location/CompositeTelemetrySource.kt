package com.driveos.launcher.service.location

import com.driveos.core.telemetry.ObdSpeedReading
import com.driveos.core.telemetry.SpeedSource
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.core.telemetry.TelemetrySnapshot
import com.driveos.core.telemetry.TelemetrySource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CompositeTelemetrySource(
    private val gpsTelemetryFlow: StateFlow<TelemetrySnapshot>,
    private val obdSpeedFlow: StateFlow<ObdSpeedReading?>,
    private val preferenceFlow: StateFlow<SpeedSourcePreference>,
    private val obdFreshnessMs: Long = 3_000L,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val onStart: () -> Unit = {},
    private val onStop: () -> Unit = {},
    private val tickIntervalMs: Long = 500L,
    dispatcher: CoroutineDispatcher = Dispatchers.Default
) : TelemetrySource {

    constructor(
        gpsTracker: SpeedometerTracker,
        obdSpeedFlow: StateFlow<ObdSpeedReading?>,
        preferenceFlow: StateFlow<SpeedSourcePreference>,
        obdFreshnessMs: Long = 3_000L,
        nowProvider: () -> Long = System::currentTimeMillis
    ) : this(
        gpsTelemetryFlow = gpsTracker.telemetry,
        obdSpeedFlow = obdSpeedFlow,
        preferenceFlow = preferenceFlow,
        obdFreshnessMs = obdFreshnessMs,
        nowProvider = nowProvider,
        onStart = { gpsTracker.start() },
        onStop = { gpsTracker.stop() }
    )

    private val lock = Any()
    private var stopHoldMs: Long = 5_000L
    private var obdStateMachine = SpeedStateMachine(
        stopHoldMs = stopHoldMs,
        signalLostThresholdMs = maxOf(5_000L, obdFreshnessMs)
    )
    private var lastObdTimestampMs: Long? = null

    fun setVehicleReturnDelayMs(delayMs: Long) = synchronized(lock) {
        stopHoldMs = delayMs.coerceAtLeast(1_000L)
        obdStateMachine.updateStopHoldMs(stopHoldMs)
    }

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var collectJob: Job? = null
    private var tickerJob: Job? = null

    private val _telemetry = MutableStateFlow(TelemetrySnapshot())
    override val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    override fun start() {
        if (collectJob != null) return
        onStart()
        evaluateNow()
        collectJob = scope.launch {
            combine(gpsTelemetryFlow, obdSpeedFlow, preferenceFlow) { gps, obd, pref ->
                evaluate(gps, obd, pref, nowProvider())
            }.collect { snapshot ->
                _telemetry.value = snapshot
            }
        }
        tickerJob = scope.launch {
            while (isActive) {
                delay(tickIntervalMs)
                evaluateNow()
            }
        }
    }

    override fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        collectJob?.cancel()
        collectJob = null
        onStop()
    }

    private fun evaluateNow() {
        _telemetry.value = evaluate(
            gps = gpsTelemetryFlow.value,
            obd = obdSpeedFlow.value,
            preference = preferenceFlow.value,
            nowMs = nowProvider()
        )
    }

    private fun evaluate(
        gps: TelemetrySnapshot,
        obd: ObdSpeedReading?,
        preference: SpeedSourcePreference,
        nowMs: Long
    ): TelemetrySnapshot = synchronized(lock) {
        val normalizedGps = gps.copy(
            source = if (gps.hasSignal) SpeedSource.GPS else SpeedSource.NONE
        )
        if (preference == SpeedSourcePreference.GPS_ONLY) {
            obdStateMachine.onTick(nowMs)
            return normalizedGps
        }

        if (obd != null && (nowMs - obd.timestampMs) in 0L..obdFreshnessMs) {
            val prevTs = lastObdTimestampMs
            if (prevTs != null && obd.timestampMs < prevTs) {
                // Recover immediately if NTP/GPS adjusts wall clock backward
                obdStateMachine = SpeedStateMachine(
                    stopHoldMs = stopHoldMs,
                    signalLostThresholdMs = maxOf(5_000L, obdFreshnessMs)
                )
                lastObdTimestampMs = null
            }
            val effectivePrevTs = lastObdTimestampMs
            if (effectivePrevTs == null || obd.timestampMs > effectivePrevTs) {
                lastObdTimestampMs = obd.timestampMs
                obdStateMachine.onSpeedSample(
                    rawSpeedKmh = obd.speedKmh,
                    nowMs = obd.timestampMs,
                    source = SpeedSource.OBD
                )
            }
            return obdStateMachine.onTick(nowMs)
        }

        obdStateMachine.onTick(nowMs)
        return normalizedGps
    }
}
