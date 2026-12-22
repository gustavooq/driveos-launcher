package com.driveos.feature.gps

import com.driveos.feature.gps.data.radar.HybridRadarRepository
import com.driveos.feature.gps.domain.radar.RadarImportMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class HybridRadarRepositoryTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun gzip(text: String): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).bufferedWriter(Charsets.UTF_8).use { it.write(text) }
        return bos.toByteArray()
    }

    private fun createRepo(): HybridRadarRepository {
        val seedJson = """
            {"version":1,"updatedAt":"2026-12-01","radars":[
              {"id":"osm1","lat":-23.5614,"lng":-46.6559,"type":"FIXED_SPEED","speedLimitKmh":50,"dirType":"ALL_DIRECTIONS","directionDeg":0},
              {"id":"osm2","lat":-23.5505,"lng":-46.6333,"type":"FIXED_SPEED","speedLimitKmh":60,"dirType":"ALL_DIRECTIONS","directionDeg":0}
            ]}
        """.trimIndent()
        val seedBytes = gzip(seedJson)
        return HybridRadarRepository(
            storageDir = tempDir.newFolder("radars"),
            seedStreamProvider = { ByteArrayInputStream(seedBytes) }
        )
    }

    @Test
    fun loadsOsmSeedByDefault() = runTest {
        val repo = createRepo()
        val loaded = repo.load(RadarImportMode.COMPLEMENT)
        assertEquals(2, loaded.osmPoints.size)
        assertEquals(0, loaded.importedPoints.size)
        assertEquals(2, loaded.activePoints.size)
    }

    @Test
    fun complementAndReplaceModesWorkAndRemovalFallsBackToOsm() = runTest {
        val repo = createRepo()
        // One point matches osm1 (deduped), one is new
        val txt = """
            -46.6559,-23.5614,1,60,0,0
            -46.7000,-23.6000,1,80,0,0
        """.trimIndent()

        val (validation, complementDb) = repo.importMapaRadarTxt(txt, RadarImportMode.COMPLEMENT)
        assertTrue(validation.isValid)
        assertNotNull(complementDb)
        assertEquals(2, complementDb!!.osmPoints.size)
        assertEquals(2, complementDb.importedPoints.size)
        // 2 imported + osm2 (osm1 deduplicated)
        assertEquals(3, complementDb.activePoints.size)

        val replaceDb = repo.load(RadarImportMode.REPLACE)
        assertEquals(2, replaceDb.activePoints.size)

        val afterRemove = repo.removeImportedDatabase(RadarImportMode.COMPLEMENT)
        assertEquals(0, afterRemove.importedPoints.size)
        assertEquals(2, afterRemove.activePoints.size)
    }

    @Test
    fun invalidImportDoesNotOverwriteExistingOsmSeed() = runTest {
        val repo = createRepo()
        val (validation, loaded) = repo.importMapaRadarTxt("invalid_data", RadarImportMode.REPLACE)
        assertFalse(validation.isValid)
        assertEquals(null, loaded)

        val stillOsm = repo.load(RadarImportMode.REPLACE)
        assertEquals(2, stillOsm.activePoints.size)
    }
}
