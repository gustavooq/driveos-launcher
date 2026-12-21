# Preserve Media3 playback service, media button receiver, and model classes under R8.
-keep class com.driveos.feature.music.playback.MusicPlaybackService {
    public <init>();
    public *;
}
-keep class androidx.media3.session.MediaButtonReceiver {
    public <init>();
    public *;
}
-keep class com.driveos.feature.music.model.** { *; }
