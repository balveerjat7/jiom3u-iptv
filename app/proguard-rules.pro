# Keep annotations & metadata for Kotlin serialization, Compose, and Media3
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable

# kotlinx.serialization
-keepclassmembers class kotlinx.serialization.json.** { *; }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.jiom3u.app.model.**$$serializer { *; }
-keepclassmembers class com.jiom3u.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.jiom3u.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.jiom3u.app.model.** { *; }

# Media3 / ExoPlayer (HLS, DASH, SmoothStreaming, DRM, Session, OkHttp)
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp / Okio optional platform dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil image loader
-dontwarn coil.**
