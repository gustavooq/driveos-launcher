package com.driveos.launcher

import com.driveos.launcher.data.apps.FavoritesSlotManager
import com.driveos.launcher.data.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FavoritesInvariantTest {

    private val music = LauncherSettings.NATIVE_MUSIC_TOKEN

    @Test
    fun ensureInvariant_emptyMap_placesNativeMusicAtSlotZero() {
        assertEquals(
            mapOf(0 to music),
            FavoritesSlotManager.ensureInvariant(emptyMap())
        )
    }

    @Test
    fun ensureInvariant_removesInvalidSlot7AndDeduplicatesMusicToken() {
        val raw = mapOf(
            2 to music,
            5 to music,
            7 to "com.bad/act",
            -1 to "com.negative/act",
            3 to "   "
        )
        val result = FavoritesSlotManager.ensureInvariant(raw)
        assertEquals(mapOf(2 to music), result)
        assertFalse(result.containsKey(7))
        assertEquals(1, result.values.count { it == music })
    }

    @Test
    fun ensureInvariant_missingMusicToken_insertsAtFirstFreeSlot() {
        val raw = mapOf(
            0 to "com.a/1",
            1 to "com.b/1"
        )
        val result = FavoritesSlotManager.ensureInvariant(raw)
        assertEquals(
            mapOf(
                0 to "com.a/1",
                1 to "com.b/1",
                2 to music
            ),
            result
        )
    }

    @Test
    fun ensureInvariant_missingMusicTokenAndAllSlotsFull_placesMusicAtSlotZero() {
        val full = (0..FavoritesSlotManager.VALID_SLOT_RANGE_END).associateWith { "com.app.$it/.Main" }
        val result = FavoritesSlotManager.ensureInvariant(full)
        assertEquals(music, result[0])
        assertEquals(1, result.values.count { it == music })
        assertEquals(7, result.size)
        for (slot in 1..6) {
            assertEquals("com.app.$slot/.Main", result[slot])
        }
    }

    @Test
    fun setAppAtSlot_refusesRemovingOrOverwritingNativeMusicSlot() {
        val slotsWithMusicAt0 = mapOf(
            0 to music,
            2 to "com.waze/.Main"
        )

        val afterRemove = FavoritesSlotManager.setAppAtSlot(slotsWithMusicAt0, slot = 0, componentName = null)
        assertEquals(slotsWithMusicAt0, afterRemove)

        val afterOverwrite = FavoritesSlotManager.setAppAtSlot(
            slotsWithMusicAt0,
            slot = 0,
            componentName = "com.spotify/.Main"
        )
        assertEquals(slotsWithMusicAt0, afterOverwrite)
    }

    @Test
    fun setAppAtSlot_allowsUpdatingAndRemovingNonMusicSlots() {
        val base = mapOf(0 to music, 1 to "com.waze/.Main")
        val updated = FavoritesSlotManager.setAppAtSlot(base, slot = 2, componentName = "com.maps/.Main")
        assertEquals(
            mapOf(0 to music, 1 to "com.waze/.Main", 2 to "com.maps/.Main"),
            updated
        )

        val removed = FavoritesSlotManager.setAppAtSlot(updated, slot = 1, componentName = null)
        assertEquals(
            mapOf(0 to music, 2 to "com.maps/.Main"),
            removed
        )
    }

    @Test
    fun moveSlot_swapsOccupiedSlotsAndPreservesMusicInvariant() {
        val initial = mapOf(
            0 to music,
            3 to "com.waze/.Main"
        )
        val result = FavoritesSlotManager.moveSlot(initial, fromSlot = 0, toSlot = 3)
        assertEquals(
            mapOf(
                3 to music,
                0 to "com.waze/.Main"
            ),
            result
        )
    }

    @Test
    fun moveSlot_toEmptySlot_movesMusicAndLeavesOriginEmpty() {
        val initial = mapOf(0 to music)
        val result = FavoritesSlotManager.moveSlot(initial, fromSlot = 0, toSlot = 4)
        assertEquals(mapOf(4 to music), result)
        assertNull(result[0])
    }

    @Test
    fun moveSlot_invalidSlot7OrNegative_isSafeNoOp() {
        val initial = mapOf(0 to music, 2 to "com.waze/.Main")
        assertEquals(initial, FavoritesSlotManager.moveSlot(initial, fromSlot = 0, toSlot = 7))
        assertEquals(initial, FavoritesSlotManager.moveSlot(initial, fromSlot = -1, toSlot = 2))
        assertEquals(initial, FavoritesSlotManager.moveSlot(initial, fromSlot = 0, toSlot = 0))
    }

    @Test
    fun ensureInvariant_nativeGpsToken_addedWhenEnabledAndStrippedWhenDisabled() {
        val gps = LauncherSettings.NATIVE_GPS_TOKEN
        val disabled = FavoritesSlotManager.ensureInvariant(
            mapOf(0 to music, 1 to gps, 2 to "com.waze/.Main"),
            includeNativeGps = false
        )
        assertFalse(disabled.values.contains(gps))
        assertEquals(mapOf(0 to music, 2 to "com.waze/.Main"), disabled)

        val enabled = FavoritesSlotManager.ensureInvariant(
            mapOf(0 to music, 2 to "com.waze/.Main"),
            includeNativeGps = true
        )
        assertEquals(gps, enabled[1])
        assertEquals(music, enabled[0])

        val afterRemoveAttempt = FavoritesSlotManager.setAppAtSlot(
            enabled,
            slot = 1,
            componentName = null,
            includeNativeGps = true
        )
        assertEquals(enabled, afterRemoveAttempt)
    }

    @Test
    fun ensureInvariant_nativeGpsEnabledAndFull_preservesMusicAndInsertsGps() {
        val gps = LauncherSettings.NATIVE_GPS_TOKEN
        val full = (0..FavoritesSlotManager.VALID_SLOT_RANGE_END).associateWith {
            if (it == 0) music else "com.app.$it/.Main"
        }
        val result = FavoritesSlotManager.ensureInvariant(full, includeNativeGps = true)
        assertEquals(music, result[0])
        assertEquals(1, result.values.count { it == gps })
        assertEquals(7, result.size)
    }
}
