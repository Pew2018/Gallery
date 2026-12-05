# Keep Compose runtime metadata used by release shrinking.
-dontwarn androidx.compose.**

# Index snapshot cache uses kotlinx.serialization.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class org.fossify.gallery.next.index.**$$serializer { *; }
-keepclassmembers class org.fossify.gallery.next.index.** {
    *** Companion;
}
-keepclasseswithmembers class org.fossify.gallery.next.index.** {
    kotlinx.serialization.KSerializer serializer(...);
}
