-repackageclasses 'o'
-allowaccessmodification
-overloadaggressively
-mergeinterfacesaggressively
-optimizationpasses 5

-renamesourcefileattribute ""
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNull(...);
    public static void checkNotNullParameter(...);
    public static void checkNotNullExpressionValue(...);
    public static void checkExpressionValueIsNotNull(...);
    public static void checkReturnedValueIsNotNull(...);
    public static void checkFieldIsNotNull(...);
}

-assumenosideeffects class kotlinx.coroutines.DebugKt {
    boolean getASSERTIONS_ENABLED() return false;
    boolean getDEBUG() return false;
    boolean getRECOVER_STACK_TRACES() return false;
}

-assumenosideeffects class kotlinx.coroutines.internal.FastServiceLoader {
    boolean getANDROID_DETECTED() return true;
}

-keep class com.santhoshveer.buzzit.notifications.BuzzReminderReceiver { *; }
-keep class com.santhoshveer.buzzit.notifications.BuzzReminderReceiver$* { *; }
-keep class com.santhoshveer.buzzit.notifications.BuzzReminderWorker { *; }
-keep class com.santhoshveer.buzzit.notifications.BuzzWatchdogWorker { *; }

-keep class * extends androidx.room.RoomDatabase {
    void <init>();
}

-keep class * implements androidx.startup.Initializer {
    void <init>();
}

-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

-keep class * extends androidx.work.InputMerger {
    public <init>();
}

-keepattributes *Annotation*

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
}
