package com.driveos.launcher.service.media

import android.app.Notification
import com.driveos.launcher.data.model.LauncherSettings

data class ParsedMediaNotification(
    val title: String,
    val artist: String,
    val isRadio: Boolean,
    val sourceLabel: String?,
    val isPlaying: Boolean
)

/**
 * Pure parser and heuristic classifier for media and OEM head-unit radio notifications,
 * supporting custom RemoteViews, EXTRA_BIG_TEXT, tickerText, and non-ongoing radio alerts.
 */
object RadioNotificationParser {

    private val oemMediaPackageKeywords = listOf(
        "radio", "fm", "tuner", "music", "audio", "player", "media",
        "syu", "fyt", "tw", "topway", "ts.main", "xyauto", "microntek",
        "qf", "hct", "jancar", "nwd", "autochips", "atc", "choiceway",
        "zjinnova", "car.radio", "carui", "headunit"
    )

    private val radioPackageKeywords = listOf("radio", "fm", "tuner")

    private val fmFrequencyRegex = Regex("""\b(8[7-9]|9\d|10[0-8])([.,]\d{1,2})?\s*MHz\b""", RegexOption.IGNORE_CASE)
    private val amFrequencyRegex = Regex("""\b(5\d{2}|[6-9]\d{2}|1[0-7]\d{2})\s*kHz\b""", RegexOption.IGNORE_CASE)
    private val bandFreqRegex = Regex("""\b(FM|AM)\s*[1-3]?\s*[-:]?\s*\d{2,4}([.,]\d{1,2})?\b""", RegexOption.IGNORE_CASE)
    private val radioLabelRegex = Regex("""\b(r[aá]dio\s*(fm|am)?|fm\s*radio|am\s*radio)\b""", RegexOption.IGNORE_CASE)
    private val amIndicatorRegex = Regex("""\b(AM\s*[1-3]?\s*[-:]?\s*\d{3,4}|kHz|r[aá]dio\s*am|am\s*radio)\b""", RegexOption.IGNORE_CASE)

    private val mutedOrOffKeywords = listOf("pausad", "mudo", "desligad", "muted", "off")

    fun isRadioText(text: String): Boolean {
        if (text.isBlank()) return false
        return fmFrequencyRegex.containsMatchIn(text) ||
            amFrequencyRegex.containsMatchIn(text) ||
            bandFreqRegex.containsMatchIn(text) ||
            radioLabelRegex.containsMatchIn(text)
    }

    fun isKnownOemMediaPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return oemMediaPackageKeywords.any { lower.contains(it) }
    }

    fun shouldCaptureAsMediaOrRadio(
        packageName: String,
        ownPackageName: String,
        preferredMusicPackage: String?,
        category: String?,
        hasMediaSessionExtra: Boolean,
        hasMediaStyle: Boolean,
        isOngoing: Boolean,
        allTextLines: List<String>
    ): Boolean {
        if (packageName.isBlank() ||
            packageName == ownPackageName ||
            packageName == LauncherSettings.MAPS_PACKAGE ||
            packageName == LauncherSettings.WAZE_PACKAGE
        ) {
            return false
        }

        val joined = allTextLines.joinToString(" • ")
        val looksLikeRadio = isRadioText(joined)

        if (packageName == "com.android.systemui" &&
            !hasMediaSessionExtra &&
            !hasMediaStyle &&
            !looksLikeRadio
        ) {
            return false
        }

        if (packageName == preferredMusicPackage) return true
        if (category == Notification.CATEGORY_TRANSPORT) return true
        if (hasMediaSessionExtra || hasMediaStyle) return true
        if (looksLikeRadio) return true
        return isOngoing && isKnownOemMediaPackage(packageName)
    }

    fun parse(
        packageName: String,
        title: String?,
        text: String?,
        subText: String?,
        bigText: String?,
        tickerText: String?,
        remoteViewsLines: List<String>,
        isOngoing: Boolean,
        actionLabels: List<String>
    ): ParsedMediaNotification? {
        val orderedLines = LinkedHashSet<String>()
        listOf(title, text, subText, bigText).forEach { value ->
            val clean = value?.trim()
            if (!clean.isNullOrEmpty()) orderedLines.add(clean)
        }
        remoteViewsLines.forEach { value ->
            val clean = value.trim()
            if (clean.isNotEmpty()) orderedLines.add(clean)
        }
        tickerText?.trim()?.takeIf { it.isNotEmpty() }?.let { orderedLines.add(it) }

        if (orderedLines.isEmpty()) return null

        val lines = orderedLines.toList()
        val joined = lines.joinToString(" • ")
        val pkgLower = packageName.lowercase()
        val isRadio = isRadioText(joined) || radioPackageKeywords.any { pkgLower.contains(it) }
        val isAm = amFrequencyRegex.containsMatchIn(joined) || amIndicatorRegex.containsMatchIn(joined)

        val sourceLabel = when {
            isAm -> "Rádio AM"
            isRadio -> "Rádio FM"
            else -> null
        }

        val freqLine = lines.firstOrNull {
            fmFrequencyRegex.containsMatchIn(it) ||
                amFrequencyRegex.containsMatchIn(it) ||
                bandFreqRegex.containsMatchIn(it)
        }

        val cleanTitle: String
        val cleanArtist: String
        if (isRadio && freqLine != null) {
            cleanTitle = freqLine
            cleanArtist = lines
                .filter { it != freqLine && !isGenericBandOnly(it) }
                .joinToString(" • ")
        } else {
            cleanTitle = lines.first()
            cleanArtist = lines.drop(1).joinToString(" • ")
        }

        val actionText = actionLabels.joinToString(" ").lowercase()
        val lowerJoined = joined.lowercase()
        val inferredPlaying = when {
            actionText.contains("pause") || actionText.contains("pausar") -> true
            actionText.contains("play") || actionText.contains("reproduz") || actionText.contains("tocar") -> false
            isRadio && mutedOrOffKeywords.none { lowerJoined.contains(it) } -> true
            else -> isOngoing
        }

        return ParsedMediaNotification(
            title = cleanTitle,
            artist = cleanArtist,
            isRadio = isRadio,
            sourceLabel = sourceLabel,
            isPlaying = inferredPlaying
        )
    }

    private fun isGenericBandOnly(value: String): Boolean {
        val norm = value.trim().uppercase()
        return norm == "FM" || norm == "AM" || norm == "FM1" || norm == "FM2" || norm == "FM3" ||
            norm == "AM1" || norm == "AM2" || norm == "RÁDIO" || norm == "RADIO"
    }
}
