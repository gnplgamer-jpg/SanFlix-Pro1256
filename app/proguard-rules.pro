# SanFlix-Pro Release ProGuard / R8 Rules
# Complete keep rules preventing R8 black-screen startup crashes while keeping APK size small.

# Preserve annotations, generics, inner classes, and readable stack traces
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Keep all app classes, models, Compose screens, and serializers
-keep class com.example.** { *; }
-keepclassmembers class com.example.** { *; }
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}

# Keep @Keep annotated classes and members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep @com.google.android.gms.common.annotation.KeepName class * { *; }

# Keep Gson models, TypeTokens, and @SerializedName fields
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-dontwarn com.google.gson.**

# Keep Kotlinx Serialization & Coroutines MainDispatcherFactory / ExceptionHandler
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
-keep class kotlinx.coroutines.android.** { *; }

# Keep Firebase, App Check, reCAPTCHA, Play Services, Google Sign-In & Credentials
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.recaptcha.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Keep AndroidX Startup, ProfileInstaller, Room & WorkManager if transitively included
-keep class androidx.startup.** { *; }
-keep class androidx.profileinstaller.** { *; }
-keep class androidx.room.** { *; }
-keep class androidx.work.** { *; }
-dontwarn androidx.room.**
-dontwarn androidx.work.**

# Keep Coil ImageLoaderFactory & disk/memory cache
-keep class * implements coil.ImageLoaderFactory { *; }
-keep class coil.** { *; }

# Keep Media3 / ExoPlayer & Jellyfin FFmpeg JNI audio renderer
-keep class androidx.media3.** { *; }
-keep class org.jellyfin.media3.ffmpeg.** { *; }
-dontwarn androidx.media3.**
-dontwarn org.jellyfin.media3.**

# Keep Unity Ads SDK classes, webview bridges, and listeners
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-keep class com.unity3d.scar.** { *; }
-dontwarn com.unity3d.ads.**
-dontwarn com.unity3d.**

# Suppress benign warnings from networking / logging transitive dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**
