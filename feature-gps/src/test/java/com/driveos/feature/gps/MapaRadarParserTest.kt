package com.driveos.feature.gps

import com.driveos.core.telemetry.RadarType
import com.driveos.feature.gps.domain.radar.MapaRadarParser
import com.driveos.feature.gps.domain.radar.RadarDirType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapaRadarParserTest {

    @Test
    fun parsesValidMapaRadarRowsWithHeaderAndBom() {
        val raw = """
            ${'\uFEFF'}X,Y,TYPE,SPEED,DIRTYPE,DIRECTION
            -46.6559,-23.5614,1,60,1,135
            -46.6333,-23.5505,2,50,2,90
            -46.7279,-23.5276,3,0,0,0
            -46.3980,-23.4310,12,40,0,0
        """.trimIndent()

        val result = MapaRadarParser.parse(raw)
        assertTrue(result.isValid)
        assertEquals(0, result.skippedLines)
        assertEquals(4, result.points.size)

        val first = result.points[0]
        assertEquals(-23.5614, first.lat, 0.0001)
        assertEquals(-46.6559, first.lng, 0.0001)
        assertEquals(RadarType.FIXED_SPEED, first.type)
        assertEquals(60, first.speedLimitKmh)
        assertEquals(RadarDirType.SINGLE_DIRECTION, first.dirType)
        assertEquals(135f, first.directionDeg, 0.1f)

        assertEquals(RadarType.RED_LIGHT_SPEED, result.points[1].type)
        assertEquals(RadarDirType.BI_DIRECTIONAL, result.points[1].dirType)
        assertEquals(RadarType.RED_LIGHT_CAMERA, result.points[2].type)
        assertEquals(RadarType.TOLL, result.points[3].type)
    }

    @Test
    fun skipsInvalidRowsAndNormalizesNegativeBearing() {
        val raw = """
            bad_line
            999,-23.5,1,60,1,90
            -46.65,-23.56,1,80,1,-30
        """.trimIndent()

        val result = MapaRadarParser.parse(raw)
        assertTrue(result.isValid)
        assertEquals(2, result.skippedLines)
        assertEquals(1, result.points.size)
        assertEquals(330f, result.points[0].directionDeg, 0.1f)
    }

    @Test
    fun rejectsEmptyOrCompletelyInvalidFile() {
        val empty = MapaRadarParser.parse("   ")
        assertFalse(empty.isValid)

        val bad = MapaRadarParser.parse("foo,bar,baz\n1,2,99,50,0,0")
        assertFalse(bad.isValid)
        assertEquals(2, bad.skippedLines)
    }
}
