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
        val extras = sbn.notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val icon = extractLargeIconBitmap(context, sbn.notification.getLargeIcon())

        val parsed = parseRaw(title, text, subText) ?: return null
        return parsed.copy(maneuverIcon = icon)
    }

    companion object {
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
            val isGenericStatus = normalizedStreet.equals("Google Maps", ignoreCase = true) ||
                normalizedStreet.contains("running", ignoreCase = true) ||
                normalizedStreet.contains("em execução", ignoreCase = true)

            if (isGenericStatus && distance == null) return null

            return NavigationState.Active(
                sourcePackage = LauncherSettings.MAPS_PACKAGE,
                maneuverIcon = null,
                distanceToTurn = distance,
                streetName = normalizedStreet,
                remainingInfo = cleanSub,
                isFallbackOnly = false
            )
        }
    }
}
