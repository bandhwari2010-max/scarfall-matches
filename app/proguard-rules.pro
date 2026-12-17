# ScarDrop R8 / ProGuard Keep Rules

# Preserve line numbers for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Preserve @Keep annotated classes (Firestore models & DTOs)
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * {
    <fields>;
    <init>(...);
    <methods>;
}

# Preserve Firestore data models and enum wire values
-keepclassmembers class com.example.data.model.** { *; }
-keep enum com.example.data.model.** { *; }

# Preserve Retrofit interfaces, Moshi DTOs, and KSP-generated JsonAdapters
-keep interface com.example.data.payment.PaymentGatewayApi { *; }
-keep interface com.example.data.sync.BotSyncApi { *; }
-keepclassmembers class com.example.data.payment.** { *; }
-keepclassmembers class com.example.data.sync.** { *; }
-keepclassmembers class * implements com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(...);
}
-keepnames class com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

# Preserve BuildConfig fields injected via Secrets Gradle Plugin
-keep class com.example.BuildConfig { *; }

# Suppress optional reflection warnings from OkHttp / Retrofit / Play Services
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
