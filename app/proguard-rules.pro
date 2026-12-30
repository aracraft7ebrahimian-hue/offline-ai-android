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
