# Keep serializable data models and ViewModel; kotlinx_serialization_core exports its own R8 rules.
-keep class com.rmx1971.fpgesture.data.** { *; }
-keep class com.rmx1971.fpgesture.ui.MainViewModel { *; }
