# Preserve Android components, service classes, and audio state models under R8 shrinking
-keep class com.ambientflow.app.service.** { *; }
-keep class com.ambientflow.app.audio.AmbientSound { *; }
-keep class com.ambientflow.app.audio.CricketMixPreset { *; }
-keep class com.ambientflow.app.audio.RainType { *; }

# Keep enum values()/valueOf() methods used for intent serialization
-keepclassmembers enum com.ambientflow.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve line numbers for readable Play Console crash stack traces
-keepattributes SourceFile,LineNumberTable
