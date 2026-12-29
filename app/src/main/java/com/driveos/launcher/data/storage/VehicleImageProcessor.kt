package com.driveos.launcher.data.storage

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.sqrt

object VehicleImageProcessor {

    private const val MAX_DIMENSION = 1280
    private const val TRANSPARENT_ALPHA_THRESHOLD = 30
    private const val OPAQUE_ALPHA_THRESHOLD = 240
    private const val CORNER_UNIFORMITY_MAX_DIST = 28.0
    private const val REMOVE_DIST_THRESHOLD = 26.0
    private const val FEATHER_MAX_DIST_THRESHOLD = 48.0

    fun processBitmap(source: Bitmap): Bitmap {
        val scaled = scaleDownIfNeeded(source)
        val working = if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable) {
            scaled
        } else {
            scaled.copy(Bitmap.Config.ARGB_8888, true)
        }
        working.setHasAlpha(true)

        val width = working.width
        val height = working.height
        val pixels = IntArray(width * height)
        working.getPixels(pixels, 0, width, 0, 0, width, height)

        val removed = removeSolidBackgroundIfNeeded(pixels, width, height)
        if (removed) {
            working.setPixels(pixels, 0, width, 0, 0, width, height)
        }

        if (scaled !== source && scaled !== working) {
            scaled.recycle()
        }
        return working
    }

    private fun scaleDownIfNeeded(source: Bitmap): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= MAX_DIMENSION) return source
        val ratio = MAX_DIMENSION.toFloat() / largest.toFloat()
        val newW = (source.width * ratio).toInt().coerceAtLeast(1)
        val newH = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    /**
     * Removes a uniform opaque solid background connected to the image edges.
     * Operates purely on ARGB IntArray so it can be unit tested without Android Bitmap.
     *
     * @return true if a solid background was detected and removed, false otherwise.
     */
    fun removeSolidBackgroundIfNeeded(pixels: IntArray, width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return false

        val corners = intArrayOf(
            pixels[0],
            pixels[width - 1],
            pixels[(height - 1) * width],
            pixels[(height - 1) * width + (width - 1)]
        )

        // Preserve original transparency if any corner is already transparent
        if (corners.any { alpha(it) < TRANSPARENT_ALPHA_THRESHOLD }) return false

        // Only strip when all four corners are opaque and uniform
        if (corners.any { alpha(it) < OPAQUE_ALPHA_THRESHOLD }) return false

        val ref = corners[0]
        if (corners.any { colorDistance(it, ref) > CORNER_UNIFORMITY_MAX_DIST }) return false

        val avgR = corners.sumOf { red(it) } / 4
        val avgG = corners.sumOf { green(it) } / 4
        val avgB = corners.sumOf { blue(it) } / 4
        val bgColor = argb(255, avgR, avgG, avgB)

        val total = width * height
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0

        fun enqueueIfEdgeBg(idx: Int) {
            if (visited[idx]) return
            val dist = colorDistance(pixels[idx], bgColor)
            if (dist <= REMOVE_DIST_THRESHOLD) {
                visited[idx] = true
                queue[tail++] = idx
            } else if (dist <= FEATHER_MAX_DIST_THRESHOLD) {
                visited[idx] = true
                pixels[idx] = applyFeather(pixels[idx], dist)
            }
        }

        // Seed BFS from all 4 image borders
        for (x in 0 until width) {
            enqueueIfEdgeBg(x)
            enqueueIfEdgeBg((height - 1) * width + x)
        }
        for (y in 1 until height - 1) {
            enqueueIfEdgeBg(y * width)
            enqueueIfEdgeBg(y * width + (width - 1))
        }

        if (tail == 0) return false

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = 0x00000000

            val x = idx % width
            val y = idx / width

            if (x > 0) enqueueIfEdgeBg(idx - 1)
            if (x < width - 1) enqueueIfEdgeBg(idx + 1)
            if (y > 0) enqueueIfEdgeBg(idx - width)
            if (y < height - 1) enqueueIfEdgeBg(idx + width)
        }

        return true
    }

    private fun applyFeather(pixel: Int, dist: Double): Int {
        val ratio = ((dist - REMOVE_DIST_THRESHOLD) /
            (FEATHER_MAX_DIST_THRESHOLD - REMOVE_DIST_THRESHOLD)).coerceIn(0.0, 1.0)
        val newAlpha = (alpha(pixel) * ratio).toInt().coerceIn(0, 255)
        return argb(newAlpha, red(pixel), green(pixel), blue(pixel))
    }

    private fun colorDistance(c1: Int, c2: Int): Double {
        val dr = (red(c1) - red(c2)).toDouble()
        val dg = (green(c1) - green(c2)).toDouble()
        val db = (blue(c1) - blue(c2)).toDouble()
        return sqrt(dr * dr + dg * dg + db * db)
    }

    private fun alpha(c: Int): Int = (c ushr 24) and 0xFF
    private fun red(c: Int): Int = (c ushr 16) and 0xFF
    private fun green(c: Int): Int = (c ushr 8) and 0xFF
    private fun blue(c: Int): Int = c and 0xFF
    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}
