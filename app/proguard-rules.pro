# Keep Kotlinx Serialization generated classes
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.zhuang.ngapro.**$$serializer { *; }
-keepclassmembers class com.zhuang.ngapro.** { *** Companion; }
-keepclasseswithmembers class com.zhuang.ngapro.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.zhuang.ngapro.core.data.model.** { *; }
-keep class com.zhuang.ngapro.core.data.db.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil & Glide & FastJson
-dontwarn coil.**
-dontwarn com.bumptech.glide.**
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class com.alibaba.fastjson.** { *; }
-dontwarn com.alibaba.fastjson.**
