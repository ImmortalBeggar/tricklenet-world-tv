# Keep JSON/data models reflected by org.json and Compose/minified callers.
-keep class com.tricklenet.tv.data.** { *; }
# MediaSessionService callback and custom session commands are bound by Media3 via Binder.
-keep class com.tricklenet.tv.player.PlaybackService { *; }
-keep class com.tricklenet.tv.player.PlaybackService$** { *; }
-keep class androidx.media3.session.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn com.google.common.**
-dontwarn androidx.media3.**
