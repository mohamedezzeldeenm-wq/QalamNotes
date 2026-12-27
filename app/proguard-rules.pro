-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-keep class com.qalamnotes.app.data.model.** { *; }
-keep class com.qalamnotes.app.sync.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
