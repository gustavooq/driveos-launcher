package com.driveos.launcher.service.location

import com.driveos.core.telemetry.SpeedSource
import com.driveos.core.telemetry.TelemetrySnapshot

class SpeedStateMachine(
    private val moveThresholdKmh: Int = 8,
    private val stopThresholdKmh: Int = 3,
    stopHoldMs: Long = 5_000L,
    private val signalLostThresholdMs: Long = 5_000L,
    private val signalLostReturnToVehicleMs: Long = 30_000L
) {
    @Volatile
    private var stopHoldMs: Long = stopHoldMs.coerceAtLeast(1_000L)

    fun updateStopHoldMs(newStopHoldMs: Long) {
        stopHoldMs = newStopHoldMs.coerceAtLeast(1_000L)
    }
    private var isMoving: Boolean = false
    private var hasEverHadSignal: Boolean = false
    private var lastFixMs: Long? = null
    private var lastSource: SpeedSource = SpeedSource.NONE
    private var belowStopSinceMs: Long? = null
    private var lastSpeedKmh: Int = 0

    fun onSpeedSample(
        rawSpeedKmh: Int,
        nowMs: Long,
        source: SpeedSource = SpeedSource.GPS
    ): TelemetrySnapshot {
        hasEverHadSignal = true
        lastFixMs = nowMs
        lastSource = source
        val clamped = if (rawSpeedKmh < stopThresholdKmh) 0 else rawSpeedKmh
        lastSpeedKmh = clamped

        if (!isMoving) {
            belowStopSinceMs = null
            if (rawSpeedKmh > moveThresholdKmh) {
                isMoving = true
            }
        } else {
            if (rawSpeedKmh < stopThresholdKmh) {
                val start = belowStopSinceMs ?: nowMs.also { belowStopSinceMs = it }
                if (nowMs - start >= stopHoldMs) {
                    isMoving = false
                    belowStopSinceMs = null
                }
            } else {
                belowStopSinceMs = null
            }
        }

        return TelemetrySnapshot(
            speedKmh = clamped,
            source = source,
            hasSignal = true,
            showVehicleImage = !isMoving,
            isSignalLostWhileMoving = false
        )
    }

    fun onTick(nowMs: Long): TelemetrySnapshot {
        val lastFix = lastFixMs
        if (!hasEverHadSignal || lastFix == null) {
            return TelemetrySnapshot(
                speedKmh = 0,
                source = SpeedSource.NONE,
                hasSignal = false,
                showVehicleImage = true,
                isSignalLostWhileMoving = false
            )
        }

        val elapsedSinceFix = nowMs - lastFix
        if (elapsedSinceFix <= signalLostThresholdMs) {
            val stopStart = belowStopSinceMs
            if (isMoving && stopStart != null && nowMs - stopStart >= stopHoldMs) {
                isMoving = false
                belowStopSinceMs = null
            }
            return TelemetrySnapshot(
                speedKmh = lastSpeedKmh,
                source = lastSource,
                hasSignal = true,
                showVehicleImage = !isMoving,
                isSignalLostWhileMoving = false
            )
        }

        // Lost signal
        if (isMoving && elapsedSinceFix < signalLostReturnToVehicleMs) {
            return TelemetrySnapshot(
                speedKmh = 0,
                source = SpeedSource.NONE,
                hasSignal = false,
                showVehicleImage = false,
                isSignalLostWhileMoving = true
            )
        }

        // Either wasn't moving or lost signal for >= 30s -> back to vehicle PNG
        isMoving = false
        belowStopSinceMs = null
        return TelemetrySnapshot(
            speedKmh = 0,
            source = SpeedSource.NONE,
            hasSignal = false,
            showVehicleImage = true,
            isSignalLostWhileMoving = false
        )
    }
}
