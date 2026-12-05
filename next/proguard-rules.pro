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
-keep,includedescriptorclasses class org.fossify.gallery.next.userdata.**$$serializer { *; }
-keepclassmembers class org.fossify.gallery.next.userdata.** {
    *** Companion;
}
-keep,includedescriptorclasses class org.fossify.gallery.next.security.**$$serializer { *; }
-keepclassmembers class org.fossify.gallery.next.security.** {
    *** Companion;
}
-keepclasseswithmembers class org.fossify.gallery.next.security.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class org.fossify.gallery.next.backup.**$$serializer { *; }
-keepclassmembers class org.fossify.gallery.next.backup.** {
    *** Companion;
}
-keepclasseswithmembers class org.fossify.gallery.next.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Decoders / players introduced in stage 5.
-keep class pl.droidsonroids.gif.** { *; }
-keep class com.github.penfeizhou.animation.** { *; }
-keep class com.caverock.androidsvg.** { *; }
-keep class com.awxkee.jxlcoder.** { *; }
-dontwarn com.awxkee.jxlcoder.**
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
