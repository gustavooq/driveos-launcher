package com.driveos.launcher.data.apps

import com.driveos.launcher.data.model.LauncherSettings

object FavoritesSlotManager {
    const val VALID_SLOT_RANGE_END = 6

    fun ensureInvariant(
        raw: Map<Int, String>,
        includeNativeGps: Boolean = false
    ): Map<Int, String> {
        val cleaned = sortedMapOf<Int, String>()
        var musicSlot: Int? = null
        var gpsSlot: Int? = null

        raw.entries
            .sortedBy { it.key }
            .forEach { (slot, value) ->
                if (slot !in 0..VALID_SLOT_RANGE_END || value.isBlank()) return@forEach
                val trimmed = value.trim()
                when (trimmed) {
                    LauncherSettings.NATIVE_MUSIC_TOKEN -> {
                        if (musicSlot == null) {
                            musicSlot = slot
                            cleaned[slot] = trimmed
                        }
                    }
                    LauncherSettings.NATIVE_GPS_TOKEN -> {
                        if (includeNativeGps && gpsSlot == null) {
                            gpsSlot = slot
                            cleaned[slot] = trimmed
                        }
                    }
                    else -> cleaned[slot] = trimmed
                }
            }

        if (musicSlot == null) {
            val firstFreeSlot = (0..VALID_SLOT_RANGE_END).firstOrNull { it !in cleaned } ?: 0
            cleaned[firstFreeSlot] = LauncherSettings.NATIVE_MUSIC_TOKEN
            musicSlot = firstFreeSlot
        }

        if (includeNativeGps && gpsSlot == null) {
            // Only insert Native GPS if there is a free slot — never overwrite/delete a user's favorite app!
            val firstFreeSlot = (0..VALID_SLOT_RANGE_END).firstOrNull { it !in cleaned }
            if (firstFreeSlot != null) {
                cleaned[firstFreeSlot] = LauncherSettings.NATIVE_GPS_TOKEN
            }
        }

        return cleaned.toMap()
    }

    fun setAppAtSlot(
        current: Map<Int, String>,
        slot: Int,
        componentName: String?,
        includeNativeGps: Boolean = false
    ): Map<Int, String> {
        val normalized = ensureInvariant(current, includeNativeGps)
        if (slot !in 0..VALID_SLOT_RANGE_END) return normalized
        val existing = normalized[slot]
        if (existing == LauncherSettings.NATIVE_MUSIC_TOKEN) return normalized
        if (includeNativeGps && existing == LauncherSettings.NATIVE_GPS_TOKEN) return normalized

        val trimmed = componentName?.trim()
        if (trimmed == LauncherSettings.NATIVE_MUSIC_TOKEN) return normalized
        if (trimmed == LauncherSettings.NATIVE_GPS_TOKEN) return normalized

        val updated = normalized.toMutableMap()
        if (trimmed.isNullOrEmpty()) {
            updated.remove(slot)
        } else {
            updated[slot] = trimmed
        }
        return ensureInvariant(updated, includeNativeGps)
    }

    fun moveSlot(
        current: Map<Int, String>,
        fromSlot: Int,
        toSlot: Int,
        includeNativeGps: Boolean = false
    ): Map<Int, String> {
        val normalized = ensureInvariant(current, includeNativeGps)
        if (
            fromSlot !in 0..VALID_SLOT_RANGE_END ||
            toSlot !in 0..VALID_SLOT_RANGE_END ||
            fromSlot == toSlot
        ) {
            return normalized
        }

        val updated = normalized.toMutableMap()
        val fromValue = updated[fromSlot]
        val toValue = updated[toSlot]

        if (toValue != null) {
            updated[fromSlot] = toValue
        } else {
            updated.remove(fromSlot)
        }

        if (fromValue != null) {
            updated[toSlot] = fromValue
        } else {
            updated.remove(toSlot)
        }

        return ensureInvariant(updated, includeNativeGps)
    }
}
