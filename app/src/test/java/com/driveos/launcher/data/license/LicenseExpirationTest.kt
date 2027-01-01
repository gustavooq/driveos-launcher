package com.driveos.launcher.data.license

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseExpirationTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val activatedAt = 1_800_000_000_000L
    private val expiresAt = activatedAt + 30L * dayMs

    @Test
    fun `trial is pro before expiration and free after`() {
        val trial = LicenseState(
            tier = LicenseTier.PRO,
            activatedAtEpochMs = activatedAt,
            expiresAtEpochMs = expiresAt
        )
        assertFalse(trial.isExpired(activatedAt))
        assertFalse(trial.isExpired(expiresAt - 1L))
        assertTrue(trial.isExpired(expiresAt))
        assertTrue(trial.isExpired(expiresAt + dayMs))
        assertEquals(30L, trial.daysRemaining(activatedAt))
        assertEquals(1L, trial.daysRemaining(expiresAt - 1L))
        assertEquals(0L, trial.daysRemaining(expiresAt))
    }

    @Test
    fun `permanent license never expires`() {
        val permanent = LicenseState(
            tier = LicenseTier.PRO,
            activatedAtEpochMs = activatedAt,
            expiresAtEpochMs = null
        )
        assertFalse(permanent.isExpired(activatedAt + 3650L * dayMs))
        assertNull(permanent.daysRemaining(activatedAt))
        assertTrue(permanent.isPro)
    }

    @Test
    fun `integrity seal covers expiration date`() {
        val tag = MasterKeyVerifier.computeIntegrityTag(
            tier = LicenseTier.PRO,
            source = LicenseSource.REMOTE_CACHE,
            activatedAtEpochMs = activatedAt,
            deviceId = "headunit-abc-123",
            expiresAtEpochMs = expiresAt
        )
        assertTrue(
            MasterKeyVerifier.verifyIntegrityTag(
                expectedTag = tag,
                tier = LicenseTier.PRO,
                source = LicenseSource.REMOTE_CACHE,
                activatedAtEpochMs = activatedAt,
                deviceId = "headunit-abc-123",
                expiresAtEpochMs = expiresAt
            )
        )
        // Apagar a expiração ou empurrar a data invalida o selo.
        assertFalse(
            MasterKeyVerifier.verifyIntegrityTag(
                expectedTag = tag,
                tier = LicenseTier.PRO,
                source = LicenseSource.REMOTE_CACHE,
                activatedAtEpochMs = activatedAt,
                deviceId = "headunit-abc-123",
                expiresAtEpochMs = null
            )
        )
        assertFalse(
            MasterKeyVerifier.verifyIntegrityTag(
                expectedTag = tag,
                tier = LicenseTier.PRO,
                source = LicenseSource.REMOTE_CACHE,
                activatedAtEpochMs = activatedAt,
                deviceId = "headunit-abc-123",
                expiresAtEpochMs = expiresAt + 365L * dayMs
            )
        )
    }

    @Test
    fun `remote response parses expiration and permanent`() {
        val trial = SupabaseRemoteLicenseClient.parseActivationResponse(
            httpCode = 200,
            body = """{"ok":true,"tier":"PRO","activatedAtEpochMs":$activatedAt,"expiresAtEpochMs":$expiresAt}""",
            deviceId = "headunit-abc-123"
        ) as LicenseActivationResult.Activated
        assertEquals(expiresAt, trial.state.expiresAtEpochMs)

        val permanent = SupabaseRemoteLicenseClient.parseActivationResponse(
            httpCode = 200,
            body = """{"ok":true,"tier":"PRO","activatedAtEpochMs":$activatedAt,"expiresAtEpochMs":null}""",
            deviceId = "headunit-abc-123"
        ) as LicenseActivationResult.Activated
        assertNull(permanent.state.expiresAtEpochMs)
    }
}
