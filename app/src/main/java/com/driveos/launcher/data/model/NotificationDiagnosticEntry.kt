package com.driveos.launcher.data.model

data class NotificationDiagnosticEntry(
    val timestamp: String,
    val packageName: String,
    val category: String?,
    val isOngoing: Boolean,
    val title: String?,
    val text: String?,
    val subText: String?,
    val bigText: String?,
    val hasLargeIcon: Boolean,
    val extraKeys: String
)
