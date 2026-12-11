# ProGuard / R8 Rules for AuraFit Production Release Builds

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Keep kotlinx.serialization DTOs and generated serializers
-keep class com.aurafit.app.ai.** { *; }
-keep class com.aurafit.app.data.importdata.** { *; }
-keep class com.aurafit.app.data.backup.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep,includedescriptorclasses class com.aurafit.app.**$$serializer { *; }
-keepclassmembers class com.aurafit.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.aurafit.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room entities, DAOs, and WorkManager workers
-keep class com.aurafit.app.data.database.** { *; }
-keep class com.aurafit.app.data.sync.AuraFitSyncWorker { *; }
-keep class com.aurafit.app.service.WorkoutForegroundService { *; }

# Suppress benign OkHttp / Kotlin warnings under R8
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
