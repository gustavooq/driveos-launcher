package com.driveos.feature.obd.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdWakeReconnectPolicyTest {

    private val policy = ObdWakeReconnectPolicy(cooldownMs = 60_000L)

    @Test
    fun `returns false when last disconnect reason is USER_STOPPED even after cooldown`() {
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = true,
                hasSavedDevice = true,
                hasBluetoothPermission = true,
                isSimulatorEnabled = false,
                isDisconnectedOrError = true,
                lastDisconnectReason = DisconnectReason.USER_STOPPED,
                lastAttemptMs = 1_000L,
                nowMs = 120_000L
            )
        )
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = true,
                hasSavedDevice = true,
                hasBluetoothPermission = true,
                isSimulatorEnabled = false,
                isDisconnectedOrError = true,
                lastDisconnectReason = DisconnectReason.USER_STOPPED,
                lastAttemptMs = null,
                nowMs = 120_000L
            )
        )
    }

    @Test
    fun `returns true for recoverable reasons when lastAttemptMs is null or cooldown elapsed`() {
        val recoverable = listOf(
            DisconnectReason.NONE,
            DisconnectReason.IGNITION_TIMEOUT,
            DisconnectReason.OUT_OF_RANGE,
            DisconnectReason.BACKGROUND_OFF,
            DisconnectReason.ERROR
        )

        recoverable.forEach { reason ->
            assertTrue(
                "Expected reconnect for $reason with null lastAttemptMs",
                policy.shouldReconnectOnWakeOrResume(
                    autoReconnectEnabled = true,
                    hasSavedDevice = true,
                    hasBluetoothPermission = true,
                    isSimulatorEnabled = false,
                    isDisconnectedOrError = true,
                    lastDisconnectReason = reason,
                    lastAttemptMs = null,
                    nowMs = 10_000L
                )
            )
            assertTrue(
                "Expected reconnect for $reason after exactly 60s",
                policy.shouldReconnectOnWakeOrResume(
                    autoReconnectEnabled = true,
                    hasSavedDevice = true,
                    hasBluetoothPermission = true,
                    isSimulatorEnabled = false,
                    isDisconnectedOrError = true,
                    lastDisconnectReason = reason,
                    lastAttemptMs = 10_000L,
                    nowMs = 70_000L
                )
            )
        }
    }

    @Test
    fun `returns false during 60s cooldown on rapid screen wakes or Home presses`() {
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = true,
                hasSavedDevice = true,
                hasBluetoothPermission = true,
                isSimulatorEnabled = false,
                isDisconnectedOrError = true,
                lastDisconnectReason = DisconnectReason.OUT_OF_RANGE,
                lastAttemptMs = 100_000L,
                nowMs = 159_999L
            )
        )
    }

    @Test
    fun `returns false when simulator enabled, autoReconnect off, no saved device, no permission, or already active`() {
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = true,
                hasSavedDevice = true,
                hasBluetoothPermission = true,
                isSimulatorEnabled = true,
                isDisconnectedOrError = true,
                lastDisconnectReason = DisconnectReason.IGNITION_TIMEOUT,
                lastAttemptMs = null,
                nowMs = 10_000L
            )
        )
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = false,
                hasSavedDevice = true,
                hasBluetoothPermission = true,
                isSimulatorEnabled = false,
                isDisconnectedOrError = true,
                lastDisconnectReason = DisconnectReason.IGNITION_TIMEOUT,
                lastAttemptMs = null,
                nowMs = 10_000L
            )
        )
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = true,
                hasSavedDevice = false,
                hasBluetoothPermission = true,
                isSimulatorEnabled = false,
                isDisconnectedOrError = true,
                lastDisconnectReason = DisconnectReason.IGNITION_TIMEOUT,
                lastAttemptMs = null,
                nowMs = 10_000L
            )
        )
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = true,
                hasSavedDevice = true,
                hasBluetoothPermission = false,
                isSimulatorEnabled = false,
                isDisconnectedOrError = true,
                lastDisconnectReason = DisconnectReason.IGNITION_TIMEOUT,
                lastAttemptMs = null,
                nowMs = 10_000L
            )
        )
        assertFalse(
            policy.shouldReconnectOnWakeOrResume(
                autoReconnectEnabled = true,
                hasSavedDevice = true,
                hasBluetoothPermission = true,
                isSimulatorEnabled = false,
                isDisconnectedOrError = false,
                lastDisconnectReason = DisconnectReason.ERROR,
                lastAttemptMs = null,
                nowMs = 10_000L
            )
        )
    }

    @Test
    fun `canStartForegroundService guards against background start and missing permission`() {
        assertFalse(policy.canStartForegroundService(isAppInForeground = false, hasBluetoothPermission = true))
        assertFalse(policy.canStartForegroundService(isAppInForeground = true, hasBluetoothPermission = false))
        assertFalse(policy.canStartForegroundService(isAppInForeground = false, hasBluetoothPermission = false))
        assertTrue(policy.canStartForegroundService(isAppInForeground = true, hasBluetoothPermission = true))
    }
}
