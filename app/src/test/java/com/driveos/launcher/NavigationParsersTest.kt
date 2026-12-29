package com.driveos.launcher

import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.service.navigation.GoogleMapsParser
import com.driveos.launcher.service.navigation.WazeParser
import com.driveos.launcher.service.navigation.firstNonBlank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationParsersTest {

    @Test
    fun googleMaps_standardOrder_parsesDistanceStreetAndEta() {
        val result = GoogleMapsParser.parseRaw(
            title = "250 m",
            text = "Av. Paulista",
            subText = "4,2 km • 11 min"
        )
        assertNotNull(result)
        assertEquals(LauncherSettings.MAPS_PACKAGE, result?.sourcePackage)
        assertEquals("250 m", result?.distanceToTurn)
        assertEquals("Av. Paulista", result?.streetName)
        assertEquals("4,2 km • 11 min", result?.remainingInfo)
        assertFalse(result!!.isFallbackOnly)
    }

    @Test
    fun googleMaps_swappedOrder_stillSeparatesDistanceAndStreet() {
        val result = GoogleMapsParser.parseRaw(
            title = "Av. Brigadeiro Faria Lima",
            text = "Em 1,2 km vire à direita",
            subText = "8 min"
        )
        assertNotNull(result)
        assertEquals("1,2 km", result?.distanceToTurn)
        assertEquals("Av. Brigadeiro Faria Lima", result?.streetName)
        assertEquals("8 min", result?.remainingInfo)
    }

    @Test
    fun googleMaps_genericRunningNotification_returnsNull() {
        val result = GoogleMapsParser.parseRaw(
            title = "Google Maps",
            text = "Google Maps está em execução",
            subText = null
        )
        assertNull(result)
    }

    @Test
    fun waze_withDetails_parsesNormally() {
        val result = WazeParser.parseRaw(
            title = "300 m",
            text = "Rua Augusta",
            subText = "6 min"
        )
        assertEquals(LauncherSettings.WAZE_PACKAGE, result.sourcePackage)
        assertEquals("300 m", result.distanceToTurn)
        assertEquals("Rua Augusta", result.streetName)
        assertEquals("6 min", result.remainingInfo)
        assertFalse(result.isFallbackOnly)
    }

    @Test
    fun waze_genericNotification_usesFallbackCard() {
        val result = WazeParser.parseRaw(
            title = "Waze",
            text = "Waze está em execução",
            subText = null
        )
        assertEquals(LauncherSettings.WAZE_PACKAGE, result.sourcePackage)
        assertNull(result.distanceToTurn)
        assertEquals("Navegando no Waze", result.streetName)
        assertTrue(result.isFallbackOnly)
    }

    @Test
    fun googleMaps_parseRawFromLines_extractsDistanceStreetAndEta() {
        val result = GoogleMapsParser.parseRawFromLines(
            lines = listOf("250 m", "Av. Paulista", "12 min • 4,2 km"),
            subText = null
        )
        assertNotNull(result)
        assertEquals("250 m", result?.distanceToTurn)
        assertEquals("Av. Paulista", result?.streetName)
        assertEquals("12 min • 4,2 km", result?.remainingInfo)
        assertFalse(result!!.isFallbackOnly)
    }

    @Test
    fun firstNonBlank_skipsNullAndWhitespaceOnlyValues() {
        assertEquals(
            "Av. Brasil",
            firstNonBlank(null, "", "   ", "Av. Brasil", "Ignorado")
        )
        assertNull(firstNonBlank(null, "", "  \t "))
    }

    @Test
    fun googleMaps_blankExtraText_fallsBackToBigTextOrLine() {
        val text = firstNonBlank("   ", "Em 500 m vire à esquerda")
        val result = GoogleMapsParser.parseRaw(
            title = "Rua da Consolação",
            text = text,
            subText = "7 min"
        )
        assertNotNull(result)
        assertEquals("500 m", result?.distanceToTurn)
        assertEquals("Rua da Consolação", result?.streetName)
        assertEquals("7 min", result?.remainingInfo)
    }
}
