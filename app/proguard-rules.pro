# Retrofit / kotlinx.serialization / Room / Hilt ship consumer rules.
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class dev.patronhubdevs.weather.**$$serializer { *; }
-keepclassmembers class dev.patronhubdevs.weather.** { *** Companion; }
-keepclasseswithmembers class dev.patronhubdevs.weather.** { kotlinx.serialization.KSerializer serializer(...); }
