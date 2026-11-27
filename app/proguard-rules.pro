# Keep Firebase AI @Generable schema metadata used by the KSP processor
-keep class eat.nomad.app.ai.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# kotlinx-serialization
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class eat.nomad.app.**$$serializer { *; }
-keepclassmembers class eat.nomad.app.** { *** Companion; }
-keepclasseswithmembers class eat.nomad.app.** { kotlinx.serialization.KSerializer serializer(...); }
