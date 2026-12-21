package com.driveos.launcher

import com.driveos.launcher.data.storage.VehicleImageProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleImageProcessorTest {

    @Test
    fun alreadyTransparentCorners_doesNotModifyImage() {
        val width = 6
        val height = 6
        val bgGray = 0xFF2B2F36.toInt()
        val pixels = IntArray(width * height) { bgGray }
        // Make all four corners already transparent
        pixels[0] = 0x00000000
        pixels[width - 1] = 0x00000000
        pixels[(height - 1) * width] = 0x00000000
        pixels[width * height - 1] = 0x00000000

        val modified = VehicleImageProcessor.removeSolidBackgroundIfNeeded(pixels, width, height)

        assertFalse(modified)
        // Interior pixel remains unchanged
        assertEquals(bgGray, pixels[1 * width + 1])
    }

    @Test
    fun solidGrayBackground_isRemovedWhileCenterObjectStaysOpaque() {
        val width = 10
        val height = 10
        val bgGray = 0xFF2C2F33.toInt()
        val carSilver = 0xFFD8DDE2.toInt()
        val pixels = IntArray(width * height) { bgGray }

        // Put a silver rectangle (the "car") in the center (3..6, 3..6)
        for (y in 3..6) {
            for (x in 3..6) {
                pixels[y * width + x] = carSilver
            }
        }

        val modified = VehicleImageProcessor.removeSolidBackgroundIfNeeded(pixels, width, height)

        assertTrue(modified)
        // Border/corner pixels should now be transparent (alpha = 0)
        assertEquals(0, (pixels[0] ushr 24) and 0xFF)
        assertEquals(0, (pixels[width - 1] ushr 24) and 0xFF)
        assertEquals(0, (pixels[2 * width + 2] ushr 24) and 0xFF)
        // Center object pixels should stay fully opaque and silver
        assertEquals(carSilver, pixels[4 * width + 4])
        assertEquals(carSilver, pixels[5 * width + 5])
    }
}
