package com.driveos.feature.obd.service

enum class DisconnectReason {
    NONE,
    USER_STOPPED,
    IGNITION_TIMEOUT,
    OUT_OF_RANGE,
    BACKGROUND_OFF,
    ERROR
}

class ObdWakeReconnectPolicy(
    private val cooldownMs: Long = 60_000L
) {
    fun shouldReconnectOnWakeOrResume(
        autoReconnectEnabled: Boolean,
        hasSavedDevice: Boolean,
        hasBluetoothPermission: Boolean,
        isSimulatorEnabled: Boolean,
        isDisconnectedOrError: Boolean,
        lastDisconnectReason: DisconnectReason,
        lastAttemptMs: Long?,
        nowMs: Long
    ): Boolean {
        if (!autoReconnectEnabled) return false
        if (!hasSavedDevice) return false
        if (!hasBluetoothPermission) return false
        if (isSimulatorEnabled) return false
        if (!isDisconnectedOrError) return false
        if (lastDisconnectReason == DisconnectReason.USER_STOPPED) return false
        if (lastAttemptMs != null && (nowMs - lastAttemptMs) < cooldownMs) return false
        return true
    }

    fun canStartForegroundService(
        isAppInForeground: Boolean,
        hasBluetoothPermission: Boolean
    ): Boolean {
        return isAppInForeground && hasBluetoothPermission
    }
}
