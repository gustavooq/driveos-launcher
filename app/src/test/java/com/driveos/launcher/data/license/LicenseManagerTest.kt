package com.driveos.launcher.data.license

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseManagerTest {

    @Test
    fun `master key accepts exact key with leading chevron and rejects variants`() {
        assertTrue(MasterKeyVerifier.isMasterKey(">Gustavo22"))
        assertTrue(MasterKeyVerifier.isMasterKey("  >Gustavo22  "))

        assertFalse(MasterKeyVerifier.isMasterKey("Gustavo22"))
        assertFalse(MasterKeyVerifier.isMasterKey(">gustavo22"))
        assertFalse(MasterKeyVerifier.isMasterKey(">GUSTAVO22"))
        assertFalse(MasterKeyVerifier.isMasterKey(""))
        assertFalse(MasterKeyVerifier.isMasterKey("   "))
        assertFalse(MasterKeyVerifier.isMasterKey("PRO-12345"))
    }

    @Test
    fun `maskKey hides inner characters while keeping prefix and suffix`() {
        assertEquals(">Gu••••22", MasterKeyVerifier.maskKey(">Gustavo22"))
        assertEquals("••••", MasterKeyVerifier.maskKey("1234"))
        assertEquals("••••", MasterKeyVerifier.maskKey("ab"))
    }

    @Test
    fun `integrity tag detects tampering on tier source timestamp or deviceId`() {
        val tag = MasterKeyVerifier.computeIntegrityTag(
            tier = LicenseTier.PRO_MASTER,
            source = LicenseSource.MASTER_LOCAL,
            activatedAtEpochMs = 1_735_000_000_000L,
            deviceId = "headunit-abc-123"
        )

        assertTrue(
            MasterKeyVerifier.verifyIntegrityTag(
                expectedTag = tag,
                tier = LicenseTier.PRO_MASTER,
                source = LicenseSource.MASTER_LOCAL,
                activatedAtEpochMs = 1_735_000_000_000L,
                deviceId = "headunit-abc-123"
            )
        )
        assertFalse(
            MasterKeyVerifier.verifyIntegrityTag(
                expectedTag = tag,
                tier = LicenseTier.PRO,
                source = LicenseSource.MASTER_LOCAL,
                activatedAtEpochMs = 1_735_000_000_000L,
                deviceId = "headunit-abc-123"
            )
        )
        assertFalse(
            MasterKeyVerifier.verifyIntegrityTag(
                expectedTag = tag,
                tier = LicenseTier.PRO_MASTER,
                source = LicenseSource.MASTER_LOCAL,
                activatedAtEpochMs = 1_735_000_000_000L,
                deviceId = "different-device"
            )
        )
        assertFalse(
            MasterKeyVerifier.verifyIntegrityTag(
                expectedTag = null,
                tier = LicenseTier.PRO_MASTER,
                source = LicenseSource.MASTER_LOCAL,
                activatedAtEpochMs = 1_735_000_000_000L,
                deviceId = "headunit-abc-123"
            )
        )
    }

    @Test
    fun `license state gates all pro features accurately`() {
        val free = LicenseState(tier = LicenseTier.FREE)
        assertFalse(free.isPro)
        assertFalse(free.isMaster)
        assertEquals("GRÁTIS", free.badgeLabel)
        ProFeature.entries.forEach { feature ->
            assertFalse(free.hasAccess(feature))
        }

        val pro = LicenseState(tier = LicenseTier.PRO)
        assertTrue(pro.isPro)
        assertFalse(pro.isMaster)
        assertEquals("PRO", pro.badgeLabel)
        ProFeature.entries.forEach { feature ->
            assertTrue(pro.hasAccess(feature))
        }

        val master = LicenseState(tier = LicenseTier.PRO_MASTER)
        assertTrue(master.isPro)
        assertTrue(master.isMaster)
        assertEquals("PRO · MASTER", master.badgeLabel)
        ProFeature.entries.forEach { feature ->
            assertTrue(master.hasAccess(feature))
        }
    }

    @Test
    fun `promotional license expires cleanly and reverts to FREE`() {
        val futureMs = System.currentTimeMillis() + 86_400_000L
        val activePromo = LicenseState(
            tier = LicenseTier.PRO,
            source = LicenseSource.REMOTE_CACHE,
            expiresAtEpochMs = futureMs
        )
        assertFalse(activePromo.isExpired)
        assertTrue(activePromo.isPro)
        assertEquals("PRO · PROMO", activePromo.badgeLabel)

        val pastMs = System.currentTimeMillis() - 60_000L
        val expiredPromo = LicenseState(
            tier = LicenseTier.PRO,
            source = LicenseSource.REMOTE_CACHE,
            expiresAtEpochMs = pastMs
        )
        assertTrue(expiredPromo.isExpired)
        assertFalse(expiredPromo.isPro)
        assertEquals("EXPIRADA", expiredPromo.badgeLabel)
        ProFeature.entries.forEach { feature ->
            assertFalse(expiredPromo.hasAccess(feature))
        }
    }
}
