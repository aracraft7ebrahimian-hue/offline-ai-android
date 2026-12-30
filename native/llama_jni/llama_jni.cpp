#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <jni.h>
#include <sched.h>
#include <android/log.h>

#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "OfflineAI-Llama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct LlamaSession {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    int32_t n_ctx = 2048;
    int32_t n_batch = 256;
    std::atomic<bool> stop_requested{false};
};

bool abort_callback_fn(void * data) {
    auto * session = static_cast<LlamaSession *>(data);
    return session != nullptr && session->stop_requested.load(std::memory_order_relaxed);
}

void throw_illegal_state(JNIEnv * env, const char * msg) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls != nullptr) {
        env->ThrowNew(cls, (msg != nullptr && msg[0] != '\0') ? msg : "Llama native error");
        env->DeleteLocalRef(cls);
    }
}

int pin_current_thread_to_big_cores() {
    int cap[CPU_SETSIZE];
    int n = 0;
    int max_cap = 0;
    int big_count = 0;

    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        std::snprintf(path, sizeof(path), "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE * f = std::fopen(path, "r");
        if (f == nullptr) break;
        if (std::fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        std::fclose(f);
        if (cap[n] > max_cap) max_cap = cap[n];
    }

    if (max_cap <= 0 || n <= 0) return 0;

    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (cap[i] * 10 >= max_cap * 9) {
            CPU_SET(i, &set);
            big_count++;
        }
    }

    if (big_count > 0) {
        if (sched_setaffinity(0, sizeof(set), &set) != 0) {
            return 0;
        }
    }
    return big_count;
}

// Returns the length of the longest valid UTF-8 prefix of `buf`, leaving any
// trailing incomplete multi-byte Persian/Unicode character in the buffer.
size_t valid_utf8_prefix_len(const std::string & buf) {
    size_t i = 0;
    const size_t n = buf.size();
    while (i < n) {
        unsigned char c = static_cast<unsigned char>(buf[i]);
        size_t need = 1;
        if ((c & 0x80) == 0x00) {
            need = 1;
        } else if ((c & 0xE0) == 0xC0) {
            need = 2;
        } else if ((c & 0xF0) == 0xE0) {
            need = 3;
        } else if ((c & 0xF8) == 0xF0) {
            need = 4;
        } else {
            // Invalid leading byte; skip one byte so we never stall
            i += 1;
            continue;
        }
        if (i + need > n) {
            break; // Incomplete multi-byte sequence at tail; wait for next token
        }
        i += need;
    }
    return i;
}

std::atomic<bool> g_backend_initialized{false};

} // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeInitBackend(JNIEnv * env, jclass clazz) {
    (void)env;
    (void)clazz;
    bool expected = false;
    if (g_backend_initialized.compare_exchange_strong(expected, true)) {
        llama_backend_init();
        LOGI("llama.cpp backend initialized");
    }
}

JNIEXPORT jint JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativePinToBigCores(JNIEnv * env, jclass clazz) {
    (void)env;
    (void)clazz;
    return static_cast<jint>(pin_current_thread_to_big_cores());
}

JNIEXPORT jlong JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeLoadModel(
    JNIEnv * env,
    jclass clazz,
    jstring modelPath,
    jint nCtx,
    jint nThreads,
    jboolean lowMemoryMode
) {
    (void)clazz;
    if (modelPath == nullptr) {
        throw_illegal_state(env, "مسیر فایل مدل نامعتبر است.");
        return 0;
    }

    const char * path_c = env->GetStringUTFChars(modelPath, nullptr);
    if (path_c == nullptr) {
        throw_illegal_state(env, "خطا در خواندن مسیر مدل.");
        return 0;
    }

    std::string path(path_c);
    env->ReleaseStringUTFChars(modelPath, path_c);

    bool expected = false;
    if (g_backend_initialized.compare_exchange_strong(expected, true)) {
        llama_backend_init();
    }

    auto * session = new (std::nothrow) LlamaSession();
    if (session == nullptr) {
        throw_illegal_state(env, "حافظه رم برای بارگذاری مدل کافی نیست.");
        return 0;
    }

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    mparams.check_tensors = false;

    session->model = llama_model_load_from_file(path.c_str(), mparams);
    if (session->model == nullptr) {
        delete session;
        throw_illegal_state(env, "MODEL_LOAD_FAILED");
        return 0;
    }

    const int32_t safe_ctx = nCtx >= 512 ? nCtx : 2048;
    const int32_t safe_threads = nThreads >= 1 ? nThreads : 2;
    const int32_t batch_size = lowMemoryMode ? 256 : 512;

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = static_cast<uint32_t>(safe_ctx);
    cparams.n_batch = static_cast<uint32_t>(batch_size);
    cparams.n_ubatch = static_cast<uint32_t>(lowMemoryMode ? 128 : 256);
    cparams.n_threads = safe_threads;
    cparams.n_threads_batch = safe_threads;
    cparams.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_AUTO;
    cparams.no_perf = true;
    cparams.abort_callback = abort_callback_fn;
    cparams.abort_callback_data = session;

    if (lowMemoryMode) {
        cparams.type_k = GGML_TYPE_Q8_0;
        cparams.type_v = GGML_TYPE_Q8_0;
    }

    session->ctx = llama_init_from_model(session->model, cparams);
    if (session->ctx == nullptr) {
        llama_model_free(session->model);
        delete session;
        throw_illegal_state(env, "CTX_ALLOC_FAILED");
        return 0;
    }

    session->n_ctx = safe_ctx;
    session->n_batch = batch_size;

    LOGI("Loaded Qwen/GGUF model: ctx=%d, threads=%d, lowMem=%d", safe_ctx, safe_threads, lowMemoryMode ? 1 : 0);
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeRequestStop(
    JNIEnv * env,
    jclass clazz,
    jlong handle
) {
    (void)env;
    (void)clazz;
    auto * session = reinterpret_cast<LlamaSession *>(handle);
    if (session != nullptr) {
        session->stop_requested.store(true, std::memory_order_relaxed);
    }
}

JNIEXPORT jint JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeGenerate(
    JNIEnv * env,
    jclass clazz,
    jlong handle,
    jbyteArray promptUtf8,
    jint maxTokens,
    jfloat temperature,
    jfloat topP,
    jfloat repeatPenalty,
    jobject callback
) {
    (void)clazz;
    auto * session = reinterpret_cast<LlamaSession *>(handle);
    if (session == nullptr || session->ctx == nullptr || session->model == nullptr) {
        return -1;
    }
    if (promptUtf8 == nullptr || callback == nullptr) {
        return -1;
    }

    session->stop_requested.store(false, std::memory_order_relaxed);

    jclass cbClass = env->GetObjectClass(callback);
    jmethodID onTokenMethod = env->GetMethodID(cbClass, "onToken", "([B)Z");
    env->DeleteLocalRef(cbClass);
    if (onTokenMethod == nullptr) {
        return -1;
    }

    jsize promptLen = env->GetArrayLength(promptUtf8);
    std::string prompt(static_cast<size_t>(promptLen), '\0');
    if (promptLen > 0) {
        env->GetByteArrayRegion(promptUtf8, 0, promptLen, reinterpret_cast<jbyte *>(&prompt[0]));
    }

    const llama_vocab * vocab = llama_model_get_vocab(session->model);
    if (vocab == nullptr) {
        return -1;
    }

    // Tokenize prompt (parse_special=true so <|im_start|> / <|im_end|> / <think> are special tokens)
    int32_t n_prompt_est = -llama_tokenize(
        vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
        nullptr, 0, true, true
    );
    if (n_prompt_est <= 0) {
        return -1;
    }

    std::vector<llama_token> prompt_tokens(static_cast<size_t>(n_prompt_est));
    int32_t n_prompt = llama_tokenize(
        vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
        prompt_tokens.data(), static_cast<int32_t>(prompt_tokens.size()),
        true, true
    );
    if (n_prompt <= 0) {
        return -1;
    }
    prompt_tokens.resize(static_cast<size_t>(n_prompt));

    // Trim oldest middle tokens if prompt exceeds context window, preserving system + latest user turn
    const int32_t max_prompt_tokens = session->n_ctx - 128;
    if (n_prompt > max_prompt_tokens && max_prompt_tokens > 128) {
        const int32_t keep_head = 96;
        const int32_t keep_tail = max_prompt_tokens - keep_head;
        std::vector<llama_token> trimmed;
        trimmed.reserve(static_cast<size_t>(max_prompt_tokens));
        trimmed.insert(trimmed.end(), prompt_tokens.begin(), prompt_tokens.begin() + keep_head);
        trimmed.insert(trimmed.end(), prompt_tokens.end() - keep_tail, prompt_tokens.end());
        prompt_tokens.swap(trimmed);
        n_prompt = static_cast<int32_t>(prompt_tokens.size());
    }

    // Clear KV cache cleanly for deterministic generation
    llama_memory_clear(llama_get_memory(session->ctx), true);

    // Evaluate prompt in batches
    const int32_t batch_cap = session->n_batch > 0 ? session->n_batch : 256;
    for (int32_t i = 0; i < n_prompt; i += batch_cap) {
        if (session->stop_requested.load(std::memory_order_relaxed)) {
            return 1;
        }
        int32_t n_eval = n_prompt - i;
        if (n_eval > batch_cap) n_eval = batch_cap;

        llama_batch batch = llama_batch_get_one(&prompt_tokens[static_cast<size_t>(i)], n_eval);
        int32_t rc = llama_decode(session->ctx, batch);
        if (rc == 2 || session->stop_requested.load(std::memory_order_relaxed)) {
            return 1; // Aborted by user
        }
        if (rc != 0) {
            LOGE("Prompt llama_decode failed: rc=%d", rc);
            return -2;
        }
    }

    // Build sampler chain
    auto sparams = llama_sampler_chain_default_params();
    llama_sampler * sampler = llama_sampler_chain_init(sparams);
    if (repeatPenalty > 1.0f) {
        llama_sampler_chain_add(
            sampler,
            llama_sampler_init_penalties(llama_vocab_n_tokens(vocab), 64, repeatPenalty, 0.0f, 0.0f)
        );
    }
    llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(topP > 0.0f ? topP : 0.9f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_min_p(0.05f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(temperature > 0.0f ? temperature : 0.65f));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(static_cast<uint32_t>(std::time(nullptr))));

    const int32_t budget = std::min<int32_t>(
        maxTokens > 0 ? maxTokens : 512,
        std::max<int32_t>(32, session->n_ctx - n_prompt - 8)
    );

    std::string utf8_pending;
    utf8_pending.reserve(64);
    char piece_buf[256];
    int32_t status = 2; // 2 = max tokens reached

    for (int32_t step = 0; step < budget; ++step) {
        if (session->stop_requested.load(std::memory_order_relaxed)) {
            status = 1;
            break;
        }

        llama_token next_tok = llama_sampler_sample(sampler, session->ctx, -1);
        llama_sampler_accept(sampler, next_tok);

        if (llama_vocab_is_eog(vocab, next_tok)) {
            status = 0; // Completed naturally
            break;
        }

        int32_t piece_len = llama_token_to_piece(vocab, next_tok, piece_buf, sizeof(piece_buf), 0, false);
        if (piece_len > 0) {
            utf8_pending.append(piece_buf, static_cast<size_t>(piece_len));
            size_t emit_len = valid_utf8_prefix_len(utf8_pending);
            if (emit_len > 0) {
                jbyteArray chunk = env->NewByteArray(static_cast<jsize>(emit_len));
                if (chunk != nullptr) {
                    env->SetByteArrayRegion(
                        chunk, 0, static_cast<jsize>(emit_len),
                        reinterpret_cast<const jbyte *>(utf8_pending.data())
                    );
                    jboolean keep_going = env->CallBooleanMethod(callback, onTokenMethod, chunk);
                    env->DeleteLocalRef(chunk);
                    if (env->ExceptionCheck()) {
                        env->ExceptionClear();
                        status = 1;
                        break;
                    }
                    if (!keep_going) {
                        status = 1;
                        break;
                    }
                }
                utf8_pending.erase(0, emit_len);
            }
        }

        llama_batch next_batch = llama_batch_get_one(&next_tok, 1);
        int32_t rc = llama_decode(session->ctx, next_batch);
        if (rc == 2 || session->stop_requested.load(std::memory_order_relaxed)) {
            status = 1;
            break;
        }
        if (rc != 0) {
            LOGE("Token llama_decode failed: rc=%d", rc);
            status = -2;
            break;
        }
    }

    // Flush any remaining UTF-8 bytes
    if (!utf8_pending.empty() && status != -2) {
        jbyteArray chunk = env->NewByteArray(static_cast<jsize>(utf8_pending.size()));
        if (chunk != nullptr) {
            env->SetByteArrayRegion(
                chunk, 0, static_cast<jsize>(utf8_pending.size()),
                reinterpret_cast<const jbyte *>(utf8_pending.data())
            );
            env->CallBooleanMethod(callback, onTokenMethod, chunk);
            env->DeleteLocalRef(chunk);
            if (env->ExceptionCheck()) {
                env->ExceptionClear();
            }
        }
    }

    llama_sampler_free(sampler);
    return status;
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeFree(
    JNIEnv * env,
    jclass clazz,
    jlong handle
) {
    (void)env;
    (void)clazz;
    auto * session = reinterpret_cast<LlamaSession *>(handle);
    if (session != nullptr) {
        if (session->ctx != nullptr) {
            llama_free(session->ctx);
            session->ctx = nullptr;
        }
        if (session->model != nullptr) {
            llama_model_free(session->model);
            session->model = nullptr;
        }
        delete session;
        LOGI("Freed llama.cpp session & model memory");
    }
}

JNIEXPORT jlong JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeLoadEmbeddingModel(
    JNIEnv * env,
    jclass clazz,
    jstring modelPath,
    jint nThreads
) {
    (void)clazz;
    if (modelPath == nullptr) {
        throw_illegal_state(env, "مسیر فایل مدل جستجوی معنایی نامعتبر است.");
        return 0;
    }

    const char * path_c = env->GetStringUTFChars(modelPath, nullptr);
    if (path_c == nullptr) {
        throw_illegal_state(env, "خطا در خواندن مسیر مدل جستجوی معنایی.");
        return 0;
    }
    std::string path(path_c);
    env->ReleaseStringUTFChars(modelPath, path_c);

    bool expected = false;
    if (g_backend_initialized.compare_exchange_strong(expected, true)) {
        llama_backend_init();
    }

    auto * session = new (std::nothrow) LlamaSession();
    if (session == nullptr) {
        throw_illegal_state(env, "حافظه رم برای بارگذاری موتور جستجوی معنایی کافی نیست.");
        return 0;
    }

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    mparams.check_tensors = false;

    session->model = llama_model_load_from_file(path.c_str(), mparams);
    if (session->model == nullptr) {
        delete session;
        throw_illegal_state(env, "MODEL_LOAD_FAILED");
        return 0;
    }

    const int32_t safe_threads = nThreads >= 1 ? nThreads : 2;
    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = 512;
    cparams.n_batch = 512;
    cparams.n_ubatch = 512;
    cparams.n_threads = safe_threads;
    cparams.n_threads_batch = safe_threads;
    cparams.embeddings = true;
    cparams.pooling_type = LLAMA_POOLING_TYPE_MEAN;
    cparams.no_perf = true;

    session->ctx = llama_init_from_model(session->model, cparams);
    if (session->ctx == nullptr) {
        llama_model_free(session->model);
        delete session;
        throw_illegal_state(env, "CTX_ALLOC_FAILED");
        return 0;
    }

    session->n_ctx = 512;
    session->n_batch = 512;
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT jfloatArray JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeComputeEmbedding(
    JNIEnv * env,
    jclass clazz,
    jlong handle,
    jbyteArray textUtf8
) {
    (void)clazz;
    auto * session = reinterpret_cast<LlamaSession *>(handle);
    if (session == nullptr || session->ctx == nullptr || session->model == nullptr || textUtf8 == nullptr) {
        return nullptr;
    }

    jsize textLen = env->GetArrayLength(textUtf8);
    if (textLen <= 0) return nullptr;

    std::string text(static_cast<size_t>(textLen), '\0');
    env->GetByteArrayRegion(textUtf8, 0, textLen, reinterpret_cast<jbyte *>(&text[0]));

    const llama_vocab * vocab = llama_model_get_vocab(session->model);
    if (vocab == nullptr) return nullptr;

    int32_t n_est = -llama_tokenize(
        vocab, text.c_str(), static_cast<int32_t>(text.size()),
        nullptr, 0, true, false
    );
    if (n_est <= 0) return nullptr;

    std::vector<llama_token> tokens(static_cast<size_t>(n_est));
    int32_t n_tok = llama_tokenize(
        vocab, text.c_str(), static_cast<int32_t>(text.size()),
        tokens.data(), static_cast<int32_t>(tokens.size()),
        true, false
    );
    if (n_tok <= 0) return nullptr;
    if (n_tok > session->n_ctx) n_tok = session->n_ctx;
    tokens.resize(static_cast<size_t>(n_tok));

    llama_memory_clear(llama_get_memory(session->ctx), true);
    llama_batch batch = llama_batch_get_one(tokens.data(), n_tok);

    int32_t rc = llama_model_has_encoder(session->model)
        ? llama_encode(session->ctx, batch)
        : llama_decode(session->ctx, batch);
    if (rc != 0) {
        LOGE("Embedding compute failed: rc=%d", rc);
        return nullptr;
    }

    const int32_t n_embd = llama_model_n_embd(session->model);
    if (n_embd <= 0) return nullptr;

    const float * emb = llama_get_embeddings_seq(session->ctx, 0);
    if (emb == nullptr) {
        emb = llama_get_embeddings_ith(session->ctx, -1);
    }
    if (emb == nullptr) {
        emb = llama_get_embeddings(session->ctx);
    }
    if (emb == nullptr) return nullptr;

    // L2-normalize so cosine similarity reduces to dot product
    std::vector<float> norm(static_cast<size_t>(n_embd));
    double sum_sq = 0.0;
    for (int32_t i = 0; i < n_embd; ++i) {
        double v = static_cast<double>(emb[i]);
        sum_sq += v * v;
    }
    const float inv_norm = sum_sq > 1e-12 ? static_cast<float>(1.0 / std::sqrt(sum_sq)) : 1.0f;
    for (int32_t i = 0; i < n_embd; ++i) {
        norm[static_cast<size_t>(i)] = emb[i] * inv_norm;
    }

    jfloatArray out = env->NewFloatArray(static_cast<jsize>(n_embd));
    if (out != nullptr) {
        env->SetFloatArrayRegion(out, 0, static_cast<jsize>(n_embd), norm.data());
    }
    return out;
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_chat_LlamaNative_nativeFreeEmbedding(
    JNIEnv * env,
    jclass clazz,
    jlong handle
) {
    Java_com_offlineai_app_engine_chat_LlamaNative_nativeFree(env, clazz, handle);
}

} // extern "C"
