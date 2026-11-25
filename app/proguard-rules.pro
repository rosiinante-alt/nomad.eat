# Keep Firebase AI @Generable schema metadata used by the KSP processor
-keep class dev.nomayd.app.ai.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# kotlinx-serialization
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class dev.nomayd.app.**$$serializer { *; }
-keepclassmembers class dev.nomayd.app.** { *** Companion; }
-keepclasseswithmembers class dev.nomayd.app.** { kotlinx.serialization.KSerializer serializer(...); }
