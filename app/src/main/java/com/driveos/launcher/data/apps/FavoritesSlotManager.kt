package com.driveos.launcher.data.apps

import com.driveos.launcher.data.model.LauncherSettings

object FavoritesSlotManager {
    const val VALID_SLOT_RANGE_END = 6

    fun ensureInvariant(raw: Map<Int, String>): Map<Int, String> {
        val cleaned = sortedMapOf<Int, String>()
        var musicSlot: Int? = null

        raw.entries
            .sortedBy { it.key }
            .forEach { (slot, value) ->
                if (slot !in 0..VALID_SLOT_RANGE_END || value.isBlank()) return@forEach
                val trimmed = value.trim()
                if (trimmed == LauncherSettings.NATIVE_MUSIC_TOKEN) {
                    if (musicSlot == null) {
                        musicSlot = slot
                        cleaned[slot] = trimmed
                    }
                } else {
                    cleaned[slot] = trimmed
                }
            }

        if (musicSlot == null) {
            val firstFreeSlot = (0..VALID_SLOT_RANGE_END).firstOrNull { it !in cleaned } ?: 0
            cleaned[firstFreeSlot] = LauncherSettings.NATIVE_MUSIC_TOKEN
        }

        return cleaned.toMap()
    }

    fun setAppAtSlot(
        current: Map<Int, String>,
        slot: Int,
        componentName: String?
    ): Map<Int, String> {
        val normalized = ensureInvariant(current)
        if (slot !in 0..VALID_SLOT_RANGE_END) return normalized
        if (normalized[slot] == LauncherSettings.NATIVE_MUSIC_TOKEN) return normalized

        val trimmed = componentName?.trim()
        if (trimmed == LauncherSettings.NATIVE_MUSIC_TOKEN) return normalized

        val updated = normalized.toMutableMap()
        if (trimmed.isNullOrEmpty()) {
            updated.remove(slot)
        } else {
            updated[slot] = trimmed
        }
        return ensureInvariant(updated)
    }

    fun moveSlot(
        current: Map<Int, String>,
        fromSlot: Int,
        toSlot: Int
    ): Map<Int, String> {
        val normalized = ensureInvariant(current)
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

        return ensureInvariant(updated)
    }
}
