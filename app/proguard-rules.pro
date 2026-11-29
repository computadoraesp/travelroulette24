# Keep kotlinx.serialization generated serializers and models
-keepattributes *Annotation*, ElementValueAttribute, Signature, InnerClasses, EnclosingMethod, Exceptions
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.travelroulette24.**$$serializer { *; }
-keepclassmembers class com.example.travelroulette24.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.travelroulette24.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum * { *; }

# Keep TravelRoulette data models and engine serializers
-keep class com.example.travelroulette24.engine.TravelIntelligenceEngine$** { *; }
-keep class com.example.travelroulette24.budget.BudgetGuardian$** { *; }
-keep class com.example.travelroulette24.data.byok.CustomTravelProvider { *; }

# Keep WorkManager, internal RoomDatabase (WorkDatabase_Impl), and App Startup Initializers (R8 Full Mode)
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
    <init>(...);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.InputMerger {
    public <init>();
}
-keep class * extends androidx.startup.Initializer {
    public <init>();
}
-keep class com.example.travelroulette24.workers.BackgroundDealAlertWorker { *; }

# Keep ZXing QR Code
-keep class com.google.zxing.qrcode.** { *; }

# Keep OkHttp interfaces & ignore optional platform warnings
-dontwarn okhttp3.**
-dontwarn okio.**
