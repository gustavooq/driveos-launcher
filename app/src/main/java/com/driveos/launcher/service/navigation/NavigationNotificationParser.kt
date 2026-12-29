package com.driveos.launcher.service.navigation

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.driveos.launcher.data.model.NavigationState

interface NavigationNotificationParser {
    val supportedPackage: String
    fun canParse(sbn: StatusBarNotification): Boolean
    fun parse(context: Context, sbn: StatusBarNotification): NavigationState.Active?
}

internal fun firstNonBlank(vararg values: CharSequence?): String? =
    values.firstNotNullOfOrNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }

internal fun extractTextLines(lines: Array<CharSequence>?): String? =
    lines?.mapNotNull { it.toString().trim().takeIf(String::isNotEmpty) }
        ?.takeIf { it.isNotEmpty() }
        ?.joinToString(" • ")

private fun drawableToBitmap(drawable: Drawable): Bitmap? = runCatching {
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

internal fun extractLargeIconBitmap(context: Context, icon: Icon?): Bitmap? {
    if (icon == null) return null
    return runCatching {
        val drawable = icon.loadDrawable(context) ?: return null
        drawableToBitmap(drawable)
    }.getOrNull()
}

@Suppress("DEPRECATION")
internal fun extractRemoteViewsContent(
    context: Context,
    notification: Notification
): Pair<List<String>, Bitmap?> {
    return runCatching {
        val remoteViews = notification.bigContentView ?: notification.contentView
            ?: return@runCatching emptyList<String>() to null
        val root = remoteViews.apply(context, FrameLayout(context))
        val texts = LinkedHashSet<String>()
        var bestIcon: Bitmap? = null
        var bestIconArea = 0

        fun walk(view: View) {
            if (view is TextView) {
                val value = view.text?.toString()?.trim()
                if (!value.isNullOrEmpty()) {
                    texts.add(value)
                }
            } else if (view is ImageView) {
                val drawable = view.drawable
                if (drawable != null) {
                    val w = drawable.intrinsicWidth
                    val h = drawable.intrinsicHeight
                    val tooSmall = (w in 1..15) || (h in 1..15)
                    if (!tooSmall) {
                        val area = if (w > 0 && h > 0) w * h else 96 * 96
                        if (bestIcon == null || area > bestIconArea) {
                            drawableToBitmap(drawable)?.let { bmp ->
                                bestIcon = bmp
                                bestIconArea = area
                            }
                        }
                    }
                }
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    walk(view.getChildAt(i))
                }
            }
        }

        walk(root)
        texts.toList() to bestIcon
    }.getOrDefault(emptyList<String>() to null)
}

internal val DISTANCE_REGEX = Regex("""\b\d+([.,]\d+)?\s*(m|km|ft|mi)\b""", RegexOption.IGNORE_CASE)
internal val ETA_REGEX = Regex("""\b(\d+\s*(min|h|hr|hrs|hora|horas)\b|\d{1,2}:\d{2}\b)""", RegexOption.IGNORE_CASE)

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
