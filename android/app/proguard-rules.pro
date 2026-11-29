# Release shrinking rules. Firebase, AndroidX and WorkManager ship their own consumer rules.

# Rive loads its native library and calls back by name.
-keep class app.rive.** { *; }
-dontwarn app.rive.**

# WorkManager creates these by reflection.
-keep class com.ajstudio.pomodecklauncher.agents.AgentWorker { *; }
-keep class com.ajstudio.pomodecklauncher.data.TaskWorker { *; }

# The release app never logs. Usage events, notes and asks must not reach logcat.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}