# Keep serializable data models: kotlinx.serialization accesses generated
# serializers through the companion / reflective lookup, which R8 cannot see.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class loyalty.card.wallet.**$$serializer { *; }
-keepclassmembers class loyalty.card.wallet.** {
    *** Companion;
}
-keepclasseswithmembers class loyalty.card.wallet.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# zxing-cpp loads its native library by name; keep the JNI entry points.
-keep class zxingcpp.** { *; }
