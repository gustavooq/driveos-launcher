package com.driveos.feature.gps.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Translates active DriveOS theme tokens (Dark/Light + Accent color) into a lightweight
 * monochrome MapLibre style JSON, future-ready for local `.pmtiles` / `.mbtiles` providers.
 */
interface MapStyleProvider {
    fun loadStyleJson(context: Context, isDark: Boolean, accentColor: Color): String
}

object DriveOsMapStyleSpec : MapStyleProvider {

    private const val DARK_ASSET = "map_styles/driveos_mono_dark.json"
    private const val LIGHT_ASSET = "map_styles/driveos_mono_light.json"

    override fun loadStyleJson(context: Context, isDark: Boolean, accentColor: Color): String {
        val assetPath = if (isDark) DARK_ASSET else LIGHT_ASSET
        return runCatching {
            context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse {
            fallbackEmptyStyleJson(isDark)
        }
    }

    fun colorToHex(color: Color): String = String.format("#%06X", 0xFFFFFF and color.toArgb())

    private fun fallbackEmptyStyleJson(isDark: Boolean): String {
        val bg = if (isDark) "#0F1216" else "#ECEEF2"
        return """{"version":8,"sources":{},"layers":[{"id":"bg","type":"background","paint":{"background-color":"$bg"}}]}"""
    }
}
