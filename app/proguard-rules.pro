# Keep JNI native bindings
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.tinyflow.app.asr.TinyAsrNative { *; }
