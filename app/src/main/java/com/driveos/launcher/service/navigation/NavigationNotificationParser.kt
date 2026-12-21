package com.driveos.launcher.service.navigation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.service.notification.StatusBarNotification
import com.driveos.launcher.data.model.NavigationState

interface NavigationNotificationParser {
    val supportedPackage: String
    fun canParse(sbn: StatusBarNotification): Boolean
    fun parse(context: Context, sbn: StatusBarNotification): NavigationState.Active?
}

internal fun extractLargeIconBitmap(context: Context, icon: Icon?): Bitmap? {
    if (icon == null) return null
    return runCatching {
        val drawable = icon.loadDrawable(context) ?: return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 96
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap
    }.getOrNull()
}

internal val DISTANCE_REGEX = Regex("""\b\d+([.,]\d+)?\s*(m|km|ft|mi)\b""", RegexOption.IGNORE_CASE)

internal fun splitDistanceAndStreet(
    title: String?,
    text: String?
): Pair<String?, String> {
    val cleanTitle = title?.trim().orEmpty()
    val cleanText = text?.trim().orEmpty()

    if (cleanTitle.isEmpty() && cleanText.isEmpty()) {
        return null to ""
    }

    val titleHasDistance = DISTANCE_REGEX.containsMatchIn(cleanTitle)
    val textHasDistance = DISTANCE_REGEX.containsMatchIn(cleanText)

    return when {
        titleHasDistance && !textHasDistance -> {
            val match = DISTANCE_REGEX.find(cleanTitle)?.value
            val remainder = cleanTitle.replace(DISTANCE_REGEX, "").trim(' ', '-', '•', '·', ',')
            val street = when {
                cleanText.isNotEmpty() -> cleanText
                remainder.isNotEmpty() -> remainder
                else -> cleanTitle
            }
            match to street
        }
        !titleHasDistance && textHasDistance -> {
            val match = DISTANCE_REGEX.find(cleanText)?.value
            val street = if (cleanTitle.isNotEmpty()) cleanTitle else cleanText
            match to street
        }
        titleHasDistance && textHasDistance -> {
            val match = DISTANCE_REGEX.find(cleanTitle)?.value
            match to cleanText
        }
        else -> {
            val street = if (cleanText.isNotEmpty()) cleanText else cleanTitle
            null to street
        }
    }
}
