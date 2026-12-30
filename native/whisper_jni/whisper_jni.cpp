#include <jni.h>
#include <android/log.h>
#include <atomic>
#include <cstring>
#include <sstream>
#include <string>
#include <vector>
#include "whisper.h"

#define LOG_TAG "Shardy-Whisper"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct WhisperSession {
    whisper_context * ctx = nullptr;
    std::atomic<bool> abort_flag{false};
};

bool whisper_abort_cb(void * user_data) {
    auto * s = static_cast<WhisperSession *>(user_data);
    return s != nullptr && s->abort_flag.load(std::memory_order_relaxed);
}

std::string json_escape(const char * src) {
    if (!src) return "";
    std::string out;
    for (const unsigned char * p = reinterpret_cast<const unsigned char *>(src); *p; ++p) {
        switch (*p) {
            case '\"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\n': out += "\\n"; break;
            case '\r': out += "\\r"; break;
            case '\t': out += "\\t"; break;
            default:
                if (*p < 0x20) {
                    char buf[8];
                    std::snprintf(buf, sizeof(buf), "\\u%04x", *p);
                    out += buf;
                } else {
                    out.push_back(static_cast<char>(*p));
                }
                break;
        }
    }
    return out;
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_offlineai_app_engine_asr_WhisperNative_nativeLoadModel(
    JNIEnv * env,
    jclass clazz,
    jstring modelPath
) {
    (void)clazz;
    if (!modelPath) return 0;
    const char * path = env->GetStringUTFChars(modelPath, nullptr);
    if (!path) return 0;

    whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    cparams.flash_attn = true;

    whisper_context * ctx = whisper_init_from_file_with_params(path, cparams);
    env->ReleaseStringUTFChars(modelPath, path);

    if (!ctx) {
        LOGE("whisper_init_from_file_with_params failed");
        return 0;
    }

    auto * session = new (std::nothrow) WhisperSession();
    if (!session) {
        whisper_free(ctx);
        return 0;
    }
    session->ctx = ctx;
    LOGI("Loaded whisper.cpp model successfully");
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_WhisperNative_nativeRequestStop(
    JNIEnv * env,
    jclass clazz,
    jlong handle
) {
    (void)env;
    (void)clazz;
    auto * session = reinterpret_cast<WhisperSession *>(handle);
    if (session) {
        session->abort_flag.store(true, std::memory_order_relaxed);
    }
}

/**
 * Runs whisper_full on 16 kHz mono float32 PCM and returns a UTF-8 JSON array of segments:
 * [{"startSec":0.0,"endSec":2.5,"text":"..."}, ...]
 */
JNIEXPORT jbyteArray JNICALL
Java_com_offlineai_app_engine_asr_WhisperNative_nativeTranscribe(
    JNIEnv * env,
    jclass clazz,
    jlong handle,
    jfloatArray pcm16k,
    jint length,
    jint nThreads,
    jstring language
) {
    (void)clazz;
    auto * session = reinterpret_cast<WhisperSession *>(handle);
    if (!session || !session->ctx || !pcm16k || length <= 0) {
        return nullptr;
    }

    session->abort_flag.store(false, std::memory_order_relaxed);

    jsize arrLen = env->GetArrayLength(pcm16k);
    int safeLen = length < arrLen ? length : static_cast<int>(arrLen);
    std::vector<float> samples(static_cast<size_t>(safeLen));
    env->GetFloatArrayRegion(pcm16k, 0, safeLen, samples.data());

    const char * lang_c = language ? env->GetStringUTFChars(language, nullptr) : nullptr;
    std::string lang_str = (lang_c && lang_c[0] != '\0') ? lang_c : "fa";
    if (lang_c) env->ReleaseStringUTFChars(language, lang_c);

    whisper_full_params wparams = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wparams.n_threads = nThreads >= 1 ? nThreads : 4;
    wparams.language = lang_str.c_str();
    wparams.translate = false;
    wparams.print_realtime = false;
    wparams.print_progress = false;
    wparams.print_timestamps = false;
    wparams.print_special = false;
    wparams.no_timestamps = false;
    wparams.single_segment = false;
    wparams.suppress_blank = true;
    wparams.suppress_nst = true;
    wparams.abort_callback = whisper_abort_cb;
    wparams.abort_callback_user_data = session;

    int rc = whisper_full(session->ctx, wparams, samples.data(), safeLen);
    if (rc != 0) {
        LOGE("whisper_full returned rc=%d", rc);
        return nullptr;
    }

    int n_seg = whisper_full_n_segments(session->ctx);
    std::ostringstream oss;
    oss << "[";
    bool first = true;
    for (int i = 0; i < n_seg; ++i) {
        const char * text = whisper_full_get_segment_text(session->ctx, i);
        if (!text || text[0] == '\0') continue;
        int64_t t0 = whisper_full_get_segment_t0(session->ctx, i); // centiseconds
        int64_t t1 = whisper_full_get_segment_t1(session->ctx, i);
        if (!first) oss << ",";
        first = false;
        oss << "{\"startSec\":" << (static_cast<double>(t0) / 100.0)
            << ",\"endSec\":" << (static_cast<double>(t1) / 100.0)
            << ",\"text\":\"" << json_escape(text) << "\"}";
    }
    oss << "]";

    std::string json = oss.str();
    jbyteArray out = env->NewByteArray(static_cast<jsize>(json.size()));
    if (out && !json.empty()) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(json.size()), reinterpret_cast<const jbyte *>(json.data()));
    }
    return out;
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_WhisperNative_nativeFree(
    JNIEnv * env,
    jclass clazz,
    jlong handle
) {
    (void)env;
    (void)clazz;
    auto * session = reinterpret_cast<WhisperSession *>(handle);
    if (session) {
        if (session->ctx) {
            whisper_free(session->ctx);
            session->ctx = nullptr;
        }
        delete session;
        LOGI("Freed whisper.cpp session");
    }
}

} // extern "C"
