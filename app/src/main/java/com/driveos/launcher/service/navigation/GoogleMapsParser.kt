package com.driveos.launcher.service.navigation

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.NavigationState

class GoogleMapsParser : NavigationNotificationParser {

    override val supportedPackage: String = LauncherSettings.MAPS_PACKAGE

    override fun canParse(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName != supportedPackage) return false
        val notification = sbn.notification ?: return false
        return notification.category == Notification.CATEGORY_NAVIGATION || sbn.isOngoing
    }

    override fun parse(context: Context, sbn: StatusBarNotification): NavigationState.Active? {
        val notification = sbn.notification ?: return null
        val extras = notification.extras
        val textLines = extractTextLines(extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES))
        val title = firstNonBlank(
            extras?.getCharSequence(Notification.EXTRA_TITLE),
            extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)
        )
        val text = firstNonBlank(
            extras?.getCharSequence(Notification.EXTRA_TEXT),
            extras?.getCharSequence(Notification.EXTRA_BIG_TEXT),
            textLines,
            notification.tickerText
        )
        val subText = firstNonBlank(extras?.getCharSequence(Notification.EXTRA_SUB_TEXT))
        val icon = extractLargeIconBitmap(context, notification.getLargeIcon())

        val direct = parseRaw(title, text, subText)
        if (direct != null) {
            return direct.copy(maneuverIcon = icon)
        }

        val (remoteLines, remoteIcon) = extractRemoteViewsContent(context, notification)
        val resolvedIcon = icon ?: remoteIcon
        val fromRemote = parseRawFromLines(remoteLines, subText)
        if (fromRemote != null) {
            return fromRemote.copy(maneuverIcon = resolvedIcon)
        }

        if (notification.category == Notification.CATEGORY_NAVIGATION) {
            return NavigationState.Active(
                sourcePackage = LauncherSettings.MAPS_PACKAGE,
                maneuverIcon = resolvedIcon,
                distanceToTurn = null,
                streetName = "Navegando no Google Maps",
                remainingInfo = subText,
                isFallbackOnly = true
            )
        }

        return null
    }

    companion object {
        private fun isGenericStatus(value: String): Boolean {
            return value.equals("Google Maps", ignoreCase = true) ||
                value.contains("running", ignoreCase = true) ||
                value.contains("em execução", ignoreCase = true) ||
                value.contains("em segundo plano", ignoreCase = true)
        }

        fun parseRaw(
            title: String?,
            text: String?,
            subText: String?
        ): NavigationState.Active? {
            val cleanTitle = title?.trim().orEmpty()
            val cleanText = text?.trim().orEmpty()
            val cleanSub = subText?.trim()?.takeIf { it.isNotEmpty() }

            if (cleanTitle.isEmpty() && cleanText.isEmpty()) return null

            val (distance, street) = splitDistanceAndStreet(cleanTitle, cleanText)
            if (distance == null && street.isBlank()) return null

            val normalizedStreet = street.ifBlank { cleanTitle }
            if (isGenericStatus(normalizedStreet) && distance == null) return null

            return NavigationState.Active(
                sourcePackage = LauncherSettings.MAPS_PACKAGE,
                maneuverIcon = null,
                distanceToTurn = distance,
                streetName = normalizedStreet,
                remainingInfo = cleanSub,
                isFallbackOnly = false
            )
        }

        fun parseRawFromLines(
            lines: List<String>,
            subText: String?
        ): NavigationState.Active? {
            val cleaned = lines
                .map { it.trim() }
                .filter { it.isNotEmpty() && !isGenericStatus(it) }
                .distinct()

            if (cleaned.isEmpty()) return null

            val cleanSub = subText?.trim()?.takeIf { it.isNotEmpty() }
            val remainingLine = cleaned.firstOrNull { line ->
                ETA_REGEX.containsMatchIn(line) && !line.contains("vire", ignoreCase = true)
            }
            val nonRemaining = cleaned.filterNot { it == remainingLine }
            val distanceLine = nonRemaining.firstOrNull { DISTANCE_REGEX.containsMatchIn(it) }
            val streetLine = nonRemaining.firstOrNull { it != distanceLine }

            val parsed = parseRaw(
                title = distanceLine ?: streetLine,
                text = if (distanceLine != null) streetLine else nonRemaining.drop(1).firstOrNull(),
                subText = cleanSub ?: remainingLine
            )
            if (parsed != null) return parsed

            if (remainingLine != null) {
                return NavigationState.Active(
                    sourcePackage = LauncherSettings.MAPS_PACKAGE,
                    maneuverIcon = null,
                    distanceToTurn = null,
                    streetName = "Navegando no Google Maps",
                    remainingInfo = cleanSub ?: remainingLine,
                    isFallbackOnly = true
                )
            }
            return null
        }
    }
}
