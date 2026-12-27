# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sparklog.app.**$$serializer { *; }
-keepclassmembers class com.sparklog.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.sparklog.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
