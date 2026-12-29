package com.driveos.launcher.service.system

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.driveos.launcher.data.model.LauncherSettings

class DrivingModeController(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var previousFilter: Int? = null
    private var previousPolicy: NotificationManager.Policy? = null
    private var active = false

    fun hasPolicyAccess(): Boolean = runCatching {
        notificationManager.isNotificationPolicyAccessGranted
    }.getOrDefault(false)

    fun applyDrivingMode(enabled: Boolean) {
        if (!hasPolicyAccess()) return
        runCatching {
            if (enabled) {
                if (!active) {
                    previousFilter = notificationManager.currentInterruptionFilter
                    previousPolicy = notificationManager.notificationPolicy
                    active = true
                }
                val suppressed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK or
                        NotificationManager.Policy.SUPPRESSED_EFFECT_FULL_SCREEN_INTENT
                } else {
                    @Suppress("DEPRECATION")
                    NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_ON
                }
                val categories = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or
                        NotificationManager.Policy.PRIORITY_CATEGORY_SYSTEM or
                        NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
                        NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
                } else {
                    NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                        NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS
                }
                notificationManager.notificationPolicy = NotificationManager.Policy(
                    categories,
                    NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                    NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                    suppressed
                )
                notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } else {
                restore()
            }
        }
    }

    fun restore() {
        if (!active || !hasPolicyAccess()) return
        runCatching {
            previousPolicy?.let { notificationManager.notificationPolicy = it }
            previousFilter?.let { notificationManager.setInterruptionFilter(it) }
        }
        previousPolicy = null
        previousFilter = null
        active = false
    }

    fun openPolicyAccessSettings(): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent); true }.getOrElse {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            false
        }
    }

    fun openGoogleMapsNotificationSettings(): Boolean {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, LauncherSettings.MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent); true }.getOrElse {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            false
        }
    }
}
