# Add project specific ProGuard rules here.
# Preserve Kotlinx Serialization metadata & serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.zreach.app.**$$serializer { *; }
-keepclassmembers class com.zreach.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.zreach.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve AccessibilityService and TileService referenced by AndroidManifest.xml
-keep class com.zreach.app.service.** { *; }
