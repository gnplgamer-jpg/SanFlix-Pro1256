# SanFlix-Pro Release ProGuard / R8 Rules
# Keeps app data models, Firebase/Firestore reflection, Google Sign-In,
# Media3/ExoPlayer + Jellyfin FFmpeg, Unity Ads, and Serialization/Gson safe
# while letting R8 strip unused SDK/library code for minimum APK size.

# Keep all app data, model, TMDB, AI, auth, player & notification classes
-keep class com.example.data.model.** { *; }
-keep class com.example.data.tmdb.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.notifications.** { *; }
-keep class com.example.ai.** { *; }
-keep class com.example.auth.** { *; }
-keep class com.example.player.** { *; }

# Keep @Keep annotated classes and members (used on all Firestore models)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep @com.google.android.gms.common.annotation.KeepName class * { *; }

# Keep Firebase Auth, Firestore, Messaging, AI Logic, App Check & initialization entry points
# (Firebase AARs also bundle their own consumer ProGuard rules)
-keep class com.google.firebase.provider.FirebaseInitProvider { *; }
-keep class com.google.firebase.FirebaseApp { *; }
-keep class com.google.firebase.FirebaseOptions { *; }
-keep class com.google.firebase.FirebaseOptions$Builder { *; }
-keep class com.google.firebase.FirebaseCommonRegistrar { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class com.google.android.gms.common.internal.StringResourceValueReader { *; }
-keep class com.google.firebase.firestore.IgnoreExtraProperties
-keep class com.google.firebase.firestore.DocumentId
-keep class com.google.firebase.firestore.PropertyName
-keep class com.google.firebase.appcheck.** { *; }
-dontwarn com.google.firebase.**

# Keep Google Sign-In, Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Keep Kotlinx Serialization models & generated serializers
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**

# Keep Gson models & type adapters if used by transitive SDKs
-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# Keep Application class & Coil ImageLoaderFactory
-keep class com.example.SanFlixApplication { *; }
-keep class * implements coil.ImageLoaderFactory { *; }

# Keep Media3 / ExoPlayer decoders, load control & Jellyfin FFmpeg JNI audio renderer
-keep class org.jellyfin.media3.ffmpeg.** { *; }
-keep class androidx.media3.exoplayer.video.** { *; }
-keep class androidx.media3.exoplayer.audio.** { *; }
-keep class androidx.media3.exoplayer.DefaultLoadControl { *; }
-keep class androidx.media3.exoplayer.DefaultRenderersFactory { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.datasource.okhttp.** { *; }
-dontwarn androidx.media3.**
-dontwarn org.jellyfin.media3.**

# Keep Unity Ads SDK classes, webview bridges, and listeners
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-keep class com.unity3d.scar.** { *; }
-dontwarn com.unity3d.**

# Suppress benign warnings from networking / logging transitive dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**

# Preserve source file & line numbers for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable
