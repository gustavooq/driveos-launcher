package com.driveos.launcher.service.navigation

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.NavigationState

class WazeParser : NavigationNotificationParser {

    override val supportedPackage: String = LauncherSettings.WAZE_PACKAGE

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
        if (!direct.isFallbackOnly) {
            return direct.copy(maneuverIcon = icon)
        }

        val (remoteLines, remoteIcon) = extractRemoteViewsContent(context, notification)
        val resolvedIcon = icon ?: remoteIcon
        val cleanedRemote = remoteLines
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.equals("Waze", ignoreCase = true) &&
                    GENERIC_PHRASES.none { line.lowercase().contains(it) }
            }
            .distinct()

        if (cleanedRemote.isNotEmpty()) {
            val remainingLine = cleanedRemote.firstOrNull { ETA_REGEX.containsMatchIn(it) }
            val nonRemaining = cleanedRemote.filterNot { it == remainingLine }
            val distanceLine = nonRemaining.firstOrNull { DISTANCE_REGEX.containsMatchIn(it) }
            val streetLine = nonRemaining.firstOrNull { it != distanceLine }
            val upgraded = parseRaw(
                title = distanceLine ?: streetLine,
                text = if (distanceLine != null) streetLine else nonRemaining.drop(1).firstOrNull(),
                subText = subText ?: remainingLine
            )
            if (!upgraded.isFallbackOnly) {
                return upgraded.copy(maneuverIcon = resolvedIcon)
            }
        }

        return direct.copy(maneuverIcon = resolvedIcon)
    }

    companion object {
        private val GENERIC_PHRASES = listOf(
            "waze está em execução",
            "waze is running",
            "running in background",
            "executando em segundo plano",
            "navegação ativa"
        )

        fun parseRaw(
            title: String?,
            text: String?,
            subText: String?
        ): NavigationState.Active {
            val cleanTitle = title?.trim().orEmpty()
            val cleanText = text?.trim().orEmpty()
            val cleanSub = subText?.trim()?.takeIf { it.isNotEmpty() }

            val combinedLower = "$cleanTitle $cleanText".lowercase()
            val isGenericOnly = (cleanTitle.isEmpty() && cleanText.isEmpty()) ||
                GENERIC_PHRASES.any { combinedLower.contains(it) } ||
                (cleanTitle.equals("Waze", ignoreCase = true) && cleanText.isEmpty())

            if (isGenericOnly) {
                return NavigationState.Active(
                    sourcePackage = LauncherSettings.WAZE_PACKAGE,
                    maneuverIcon = null,
                    distanceToTurn = null,
                    streetName = "Navegando no Waze",
                    remainingInfo = cleanSub,
                    isFallbackOnly = true
                )
            }

            val (distance, street) = splitDistanceAndStreet(cleanTitle, cleanText)
            val displayStreet = street.ifBlank { cleanTitle }.ifBlank { "Navegando no Waze" }

            return NavigationState.Active(
                sourcePackage = LauncherSettings.WAZE_PACKAGE,
                maneuverIcon = null,
                distanceToTurn = distance,
                streetName = displayStreet,
                remainingInfo = cleanSub,
                isFallbackOnly = distance == null && displayStreet.equals("Navegando no Waze", ignoreCase = true)
            )
        }
    }
}
