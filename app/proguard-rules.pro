# ONNX Runtime JNI classes must not be stripped
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
