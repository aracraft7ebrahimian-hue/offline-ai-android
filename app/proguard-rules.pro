# Keep JNI native bridge classes and callbacks intact during R8 minification
-keep class com.offlineai.app.engine.asr.TinyAsrNative {
    *;
}
-keep class com.offlineai.app.engine.chat.LlamaNative {
    *;
}
-keep interface com.offlineai.app.engine.chat.LlamaTokenCallback {
    *;
}
-keep class * implements com.offlineai.app.engine.chat.LlamaTokenCallback {
    public boolean onToken(byte[]);
}

# Keep Tesseract4Android and Leptonica JNI bridge classes
-keep class com.googlecode.tesseract.** {
    *;
}
-keep class com.googlecode.leptonica.** {
    *;
}

# Keep Home Screen AppWidget providers and Floating Overlay Service
-keep class com.offlineai.app.widget.** {
    *;
}
-keep class com.offlineai.app.floating.** {
    *;
}

# Keep ONNX Runtime & Shardy offline TTS JNI bridge
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
-keep class com.offlineai.app.engine.tts.EspeakNativeG2p { *; }

# Keep sherpa-onnx JNI config/model classes and WhisperNative bridge
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**
-keep class com.offlineai.app.engine.asr.WhisperNative { *; }
