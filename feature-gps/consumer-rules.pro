# ProGuard / R8 rules for DriveOS :feature-gps

# Keep MapLibre native/JNI bridges and callbacks
-keep class org.maplibre.android.** { *; }
-keepclassmembers class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**

# Keep enums and models persisted/serialized by name
-keepclassmembers enum com.driveos.feature.gps.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.driveos.feature.gps.domain.radar.** { *; }

# Suppress harmless warnings
-dontwarn androidx.datastore.**
-dontwarn com.google.errorprone.annotations.**
