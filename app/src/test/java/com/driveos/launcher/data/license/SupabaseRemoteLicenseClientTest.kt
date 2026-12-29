package com.driveos.launcher.data.license

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseRemoteLicenseClientTest {

    @Test
    fun `parses valid HTTP 200 activation into PRO remote cache state without storing key`() {
        val res = SupabaseRemoteLicenseClient.parseActivationResponse(
            httpCode = 200,
            body = """{"ok":true,"tier":"PRO","activatedAtEpochMs":1735000000000}""",
            deviceId = "dev-123"
        )
        assertTrue(res is LicenseActivationResult.Activated)
        val state = (res as LicenseActivationResult.Activated).state
        assertEquals(LicenseTier.PRO, state.tier)
        assertEquals(LicenseSource.REMOTE_CACHE, state.source)
        assertEquals("dev-123", state.deviceId)
        assertNull(state.maskedKey)
    }

    @Test
    fun `parses HTTP 403 device limit reached as Invalid with server reason`() {
        val res = SupabaseRemoteLicenseClient.parseActivationResponse(
            httpCode = 403,
            body = """{"ok":false,"error":"Limite de 2 aparelho(s) atingido para esta licença."}""",
            deviceId = "dev-999"
        )
        assertTrue(res is LicenseActivationResult.Invalid)
        assertEquals(
            "Limite de 2 aparelho(s) atingido para esta licença.",
            (res as LicenseActivationResult.Invalid).reason
        )
    }

    @Test
    fun `parses HTTP 500 as NetworkError`() {
        val res = SupabaseRemoteLicenseClient.parseActivationResponse(
            httpCode = 500,
            body = """{"ok":false,"error":"Erro interno"}""",
            deviceId = "dev-123"
        )
        assertTrue(res is LicenseActivationResult.NetworkError)
    }
}
