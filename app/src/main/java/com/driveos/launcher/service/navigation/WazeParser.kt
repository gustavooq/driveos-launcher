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
        val extras = sbn.notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val icon = extractLargeIconBitmap(context, sbn.notification.getLargeIcon())

        return parseRaw(title, text, subText).copy(maneuverIcon = icon)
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
