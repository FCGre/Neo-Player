# Neo Player R8 / ProGuard optimization rules

# Preserve application entry points, background playback service, home screen widgets, and tile service
-keep class com.example.NeoPlayerApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.viewmodel.** {
    public <init>(...);
    *;
}
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keep class * extends androidx.startup.Initializer { *; }
-keep class com.example.audio.CyberPlaybackService { *; }
-keep class com.example.audio.CyberDspAudioProcessor { *; }
-keep class com.example.audio.WalkmanAudioProcessorChain { *; }
-keep class com.example.audio.WalkmanBitmapLoader { *; }
-keep class com.example.audio.WalkmanQuickTileService { *; }
-keep class com.example.widget.NeoPlayerWidgetProvider { *; }
-keep class com.example.widget.WalkmanCompactWidgetProvider { *; }
-keep class com.example.widget.WalkmanExpandedWidgetProvider { *; }
-keep class com.example.data.db.** { *; }
-keep class com.example.model.** { *; }

# Keep Media3 ExoPlayer & MediaSession reflective entry points cleanly while allowing R8 to strip unused media3 code
-keep class androidx.media3.exoplayer.ExoPlayer$Builder { *; }
-keep class androidx.media3.exoplayer.audio.DefaultAudioSink* { *; }
-keep class androidx.media3.exoplayer.DefaultRenderersFactory { *; }
-keep class androidx.media3.session.MediaSession* { *; }
-keepclassmembers class * implements androidx.media3.common.Bundleable { *; }
-dontwarn androidx.media3.**
-dontwarn android.support.v4.media.**

# Keep DataStore Preferences & Kotlin Coroutines runtime hooks
-keep class androidx.datastore.** { *; }
-keep class androidx.datastore.preferences.protobuf.** { *; }
-keepclassmembers class * extends kotlinx.coroutines.CoroutineExceptionHandler { *; }
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Keep Compose UI & runtime annotations safely
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# Keep Coil 3 image pipeline & common compile-only annotation libraries
-dontwarn coil3.**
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
