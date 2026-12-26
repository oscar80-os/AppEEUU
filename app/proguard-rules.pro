# Keep line numbers for crash debugging without leaking local paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room database & entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class com.example.data.local.** { *; }

# Keep TTS listener callbacks and BuildConfig
-keep class android.speech.tts.UtteranceProgressListener { *; }
-keep class com.example.BuildConfig { *; }

# DataStore Preferences / Protobuf
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Preserve Coil resource decoding safely
-dontwarn okhttp3.**
-dontwarn okio.**
