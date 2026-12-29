# ProGuard / R8 rules for DriveOS :feature-obd

# Keep Foreground Service referenced by AndroidManifest
-keep class com.driveos.feature.obd.service.ObdForegroundService { *; }

# Keep enums and models persisted/serialized by name
-keepclassmembers enum com.driveos.feature.obd.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.driveos.feature.obd.obd.model.** { *; }
-keep class com.driveos.feature.obd.domain.model.** { *; }

# Suppress harmless warnings
-dontwarn androidx.datastore.**
