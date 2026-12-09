# Keep Kotlinx Serialization generated classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.zhuang.ngapro.**$$serializer { *; }
-keepclassmembers class com.zhuang.ngapro.** { *** Companion; }
-keepclasseswithmembers class com.zhuang.ngapro.** { kotlinx.serialization.KSerializer serializer(...); }
