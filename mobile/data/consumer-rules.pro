# DTO kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class id.binlocator.data.remote.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class id.binlocator.data.remote.**$$serializer { *; }
