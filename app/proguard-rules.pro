# Keep kotlinx.serialization models and ViewModel
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-dontwarn kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.rmx1971.fpgesture.data.** { *; }
-keep class com.rmx1971.fpgesture.ui.MainViewModel { *; }
