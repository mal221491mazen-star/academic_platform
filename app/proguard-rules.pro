# Add project specific ProGuard/R8 rules here.
# See http://developer.android.com/guide/developing/tools/proguard.html

# Preserve source file & line numbers for crash stack traces and reflection metadata
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-renamesourcefileattribute SourceFile

# Kotlin metadata & coroutines
-keep class kotlin.Metadata { *; }
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# Keep all app models & Firestore DTOs used for reflective serialization/deserialization
-keep class com.example.core.model.** { *; }
-keep class com.example.core.identity.**Dto { *; }
-keep class com.example.core.catalog.**Dto { *; }
-keep class com.example.core.roster.**Dto { *; }
-keep class com.example.core.audit.**Dto { *; }
-keep class com.example.features.**.model.**Dto { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.Exclude <methods>;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * {
    <init>();
    <fields>;
    <methods>;
}

# Preserve enums used in Firestore mapping and Intent extras
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Firebase SDKs (Firestore, Auth, Storage, Messaging, Functions, App Check)
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Firestore gRPC / Protobuf / OkHttp internals
-dontwarn io.grpc.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Jetpack Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# Keep FirebaseMessagingService & BroadcastReceiver components referenced in AndroidManifest.xml
-keep class com.example.core.notifications.AcademicFirebaseMessagingService { *; }
-keep class com.example.core.notifications.BootCompletedReceiver { *; }
-keep class com.example.core.notifications.TaskReminderReceiver { *; }
