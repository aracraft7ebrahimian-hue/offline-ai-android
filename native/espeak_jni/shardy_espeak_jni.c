#include <jni.h>
#include <pthread.h>
#include <stdlib.h>
#include <string.h>
#include <espeak-ng/speak_lib.h>

static pthread_mutex_t g_espeak_mutex = PTHREAD_MUTEX_INITIALIZER;
static int g_initialized = 0;
static char g_active_voice[32] = {0};

static int ensure_voice_locked(const char *voice) {
    if (voice == NULL || voice[0] == '\0') {
        voice = "fa";
    }
    if (strcmp(g_active_voice, voice) == 0) {
        return 0;
    }
    if (espeak_SetVoiceByName(voice) == EE_OK) {
        strncpy(g_active_voice, voice, sizeof(g_active_voice) - 1);
        g_active_voice[sizeof(g_active_voice) - 1] = '\0';
        return 0;
    }
    return -1;
}

static void append_str(char **buf, size_t *len, size_t *cap, const char *src, size_t add_len) {
    if (add_len == 0) return;
    if (*len + add_len + 1 > *cap) {
        size_t new_cap = (*cap == 0) ? 256 : *cap * 2;
        while (new_cap < *len + add_len + 1) {
            new_cap *= 2;
        }
        char *grown = (char *)realloc(*buf, new_cap);
        if (!grown) return;
        *buf = grown;
        *cap = new_cap;
    }
    memcpy(*buf + *len, src, add_len);
    *len += add_len;
    (*buf)[*len] = '\0';
}

/* Strip inline espeak language-switch tags such as "(en)" or "(fa)" */
static void append_filtered_ipa(char **buf, size_t *len, size_t *cap, const char *ipa) {
    if (!ipa) return;
    const char *p = ipa;
    while (*p != '\0') {
        if (*p == '(') {
            const char *q = p + 1;
            int is_lang_tag = 0;
            size_t tag_len = 0;
            while (*q != '\0' && *q != ')' && tag_len < 12) {
                char c = *q;
                if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '-' || c == '_')) {
                    break;
                }
                q++;
                tag_len++;
            }
            if (tag_len >= 2 && *q == ')') {
                is_lang_tag = 1;
            }
            if (is_lang_tag) {
                p = q + 1;
                continue;
            }
        }
        append_str(buf, len, cap, p, 1);
        p++;
    }
}

JNIEXPORT jboolean JNICALL
Java_com_offlineai_app_engine_tts_EspeakNativeG2p_nativeInit(
    JNIEnv *env,
    jobject thiz,
    jstring dataPath
) {
    (void)thiz;
    if (!dataPath) return JNI_FALSE;
    const char *path = (*env)->GetStringUTFChars(env, dataPath, NULL);
    if (!path) return JNI_FALSE;

    pthread_mutex_lock(&g_espeak_mutex);
    if (g_initialized) {
        pthread_mutex_unlock(&g_espeak_mutex);
        (*env)->ReleaseStringUTFChars(env, dataPath, path);
        return JNI_TRUE;
    }

    int sr = espeak_Initialize(AUDIO_OUTPUT_SYNCHRONOUS, 0, path, 0);
    (*env)->ReleaseStringUTFChars(env, dataPath, path);

    if (sr <= 0) {
        pthread_mutex_unlock(&g_espeak_mutex);
        return JNI_FALSE;
    }

    g_initialized = 1;
    g_active_voice[0] = '\0';
    int voice_ok = ensure_voice_locked("fa");
    pthread_mutex_unlock(&g_espeak_mutex);
    return (voice_ok == 0) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_offlineai_app_engine_tts_EspeakNativeG2p_nativeTextToIpa(
    JNIEnv *env,
    jobject thiz,
    jstring text,
    jstring voiceName
) {
    (void)thiz;
    if (!text) return (*env)->NewStringUTF(env, "");

    const char *utf8_text = (*env)->GetStringUTFChars(env, text, NULL);
    const char *utf8_voice = voiceName ? (*env)->GetStringUTFChars(env, voiceName, NULL) : NULL;
    if (!utf8_text) {
        if (utf8_voice) (*env)->ReleaseStringUTFChars(env, voiceName, utf8_voice);
        return (*env)->NewStringUTF(env, "");
    }

    pthread_mutex_lock(&g_espeak_mutex);
    if (!g_initialized) {
        pthread_mutex_unlock(&g_espeak_mutex);
        (*env)->ReleaseStringUTFChars(env, text, utf8_text);
        if (utf8_voice) (*env)->ReleaseStringUTFChars(env, voiceName, utf8_voice);
        return (*env)->NewStringUTF(env, "");
    }

    ensure_voice_locked(utf8_voice ? utf8_voice : "fa");

    char *out = NULL;
    size_t out_len = 0;
    size_t out_cap = 0;

    const void *cursor = (const void *)utf8_text;
    while (cursor != NULL && *((const char *)cursor) != '\0') {
        const char *clause = espeak_TextToPhonemes(&cursor, espeakCHARS_UTF8, espeakPHONEMES_IPA);
        if (clause && clause[0] != '\0') {
            if (out_len > 0 && out[out_len - 1] != ' ') {
                append_str(&out, &out_len, &out_cap, " ", 1);
            }
            append_filtered_ipa(&out, &out_len, &out_cap, clause);
        }
        /* Safety guard against non-advancing pointer on unusual bytes */
        if (cursor == NULL) break;
    }

    pthread_mutex_unlock(&g_espeak_mutex);

    (*env)->ReleaseStringUTFChars(env, text, utf8_text);
    if (utf8_voice) (*env)->ReleaseStringUTFChars(env, voiceName, utf8_voice);

    jstring result = (*env)->NewStringUTF(env, out ? out : "");
    free(out);
    return result;
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_tts_EspeakNativeG2p_nativeTerminate(
    JNIEnv *env,
    jobject thiz
) {
    (void)env;
    (void)thiz;
    pthread_mutex_lock(&g_espeak_mutex);
    if (g_initialized) {
        espeak_Terminate();
        g_initialized = 0;
        g_active_voice[0] = '\0';
    }
    pthread_mutex_unlock(&g_espeak_mutex);
}
