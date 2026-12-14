# Neo Player R8 / ProGuard optimization rules

# Preserve application entry points, background playback service, and home screen widget
-keep class com.example.NeoPlayerApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.audio.CyberPlaybackService { *; }
-keep class com.example.widget.NeoPlayerWidgetProvider { *; }
-keep class com.example.model.** { *; }

# Keep Media3 ExoPlayer & MediaSession reflective classes / codecs
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-dontwarn android.support.v4.media.**

# Keep DataStore Preferences & Kotlin Coroutines runtime hooks
-keep class androidx.datastore.** { *; }
-dontwarn kotlinx.coroutines.**

# Keep Compose UI & runtime annotations safely
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# Keep Coil image pipeline & common compile-only annotation libraries
-dontwarn coil.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn com.google.common.**
-dontwarn com.google.errorprone.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Preserve clean stack traces while stripping unused code & icons
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
