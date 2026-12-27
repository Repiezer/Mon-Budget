# Room Database
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**

# Moshi & JSON Data Models
-keepclassmembers class * {
    @com.squareup.moshi.Json *;
}
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** { *; }

# Coil Image Loader
-keep class coil.** { *; }
-dontwarn coil.**

# OkHttp & Okio
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**

