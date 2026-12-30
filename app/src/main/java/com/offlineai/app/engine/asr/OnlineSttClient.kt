package com.offlineai.app.engine.asr

import android.util.Base64
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.OnlineSttProvider
import com.offlineai.app.core.storage.OnlineSttSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

sealed class OnlineSttError(val userMessageFa: String) {
    data object MissingKey : OnlineSttError("کلید API صوت آنلاین تنظیم نشده است. ابتدا در تنظیمات کلید خود را وارد کنید.")
    data object NoInternet : OnlineSttError("اتصال اینترنت برقرار نیست. می‌توانید همین صدا را به‌صورت آفلاین تبدیل کنید.")
    data object InvalidKey : OnlineSttError("کلید API واردشده معتبر نیست یا دسترسی آن رد شده است. لطفاً کلید را بررسی کنید.")
    data object QuotaExceeded : OnlineSttError("سهمیه یا محدودیت درخواست کلید API شما تمام شده است. کمی بعد تلاش کنید یا از حالت آفلاین استفاده کنید.")
    data class ServerOrNetwork(val detailFa: String = "سرور صوت آنلاین پاسخ نداد. می‌توانید همین صدا را آفلاین تبدیل کنید.") : OnlineSttError(detailFa)
}

sealed class OnlineSttResult {
    data class Success(val text: String, val durationMs: Long) : OnlineSttResult()
    data class Failure(val error: OnlineSttError) : OnlineSttResult()
}

sealed class OnlineSttTestResult {
    data class Ok(val messageFa: String) : OnlineSttTestResult()
    data class Error(val error: OnlineSttError) : OnlineSttTestResult()
}

/**
 * Online Speech-to-Text client supporting user-supplied API keys for:
 * - Google Gemini (generateContent with inline audio data)
 * - OpenAI-Compatible (/audio/transcriptions multipart upload)
 *
 * Security & Privacy:
 * - Never logs API keys or audio contents.
 * - Never exposes raw HTTP JSON / stacktraces to the UI.
 * - Separates Invalid Key (401/403), Quota Exceeded (429), and No Internet errors into plain Persian messages.
 */
class OnlineSttClient(
    private val tokenStore: SecureTokenStore,
    private val connectivityObserver: ConnectivityObserver? = null
) {

    suspend fun testConnection(
        apiKeyOverride: String?,
        settings: OnlineSttSettings
    ): OnlineSttTestResult = withContext(Dispatchers.IO) {
        val key = (apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() } ?: tokenStore.getOnlineSttKey())
            ?: return@withContext OnlineSttTestResult.Error(OnlineSttError.MissingKey)

        if (connectivityObserver != null && !connectivityObserver.isOnline()) {
            return@withContext OnlineSttTestResult.Error(OnlineSttError.NoInternet)
        }

        val endpoint = settings.effectiveEndpoint
        val model = settings.effectiveModel
        runCatching {
            val conn = when (settings.provider) {
                OnlineSttProvider.GEMINI -> {
                    val url = URL("$endpoint/models/$model?key=${java.net.URLEncoder.encode(key, "UTF-8")}")
                    (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 10_000
                        readTimeout = 12_000
                    }
                }
                OnlineSttProvider.OPENAI_COMPAT -> {
                    val url = URL("$endpoint/models")
                    (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 10_000
                        readTimeout = 12_000
                        setRequestProperty("Authorization", "Bearer $key")
                    }
                }
            }
            try {
                val code = conn.responseCode
                when (code) {
                    in 200..299 -> OnlineSttTestResult.Ok("اتصال برقرار شد و کلید API آماده تبدیل صوت آنلاین است.")
                    else -> OnlineSttTestResult.Error(classifyHttpError(code))
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { t ->
            OnlineSttTestResult.Error(classifyException(t))
        }
    }

    /**
     * Transcribes an audio or video file (WAV, M4A, MP3, OGG, MP4) using the configured Online provider.
     * Returns cleaned, punctuated text or a structured Persian error so the caller can offer 1-tap Offline fallback.
     */
    suspend fun transcribeFile(
        audioFile: File,
        mimeType: String,
        languageHint: String,
        settings: OnlineSttSettings,
        apiKeyOverride: String? = null
    ): OnlineSttResult = withContext(Dispatchers.IO) {
        val key = (apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() } ?: tokenStore.getOnlineSttKey())
            ?: return@withContext OnlineSttResult.Failure(OnlineSttError.MissingKey)

        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext OnlineSttResult.Failure(
                OnlineSttError.ServerOrNetwork("فایل صوتی خالی یا نامعتبر است.")
            )
        }
        if (connectivityObserver != null && !connectivityObserver.isOnline()) {
            return@withContext OnlineSttResult.Failure(OnlineSttError.NoInternet)
        }

        val t0 = System.currentTimeMillis()
        runCatching {
            val rawText = when (settings.provider) {
                OnlineSttProvider.GEMINI -> transcribeViaGemini(audioFile, mimeType, languageHint, settings, key)
                OnlineSttProvider.OPENAI_COMPAT -> transcribeViaOpenAiCompat(audioFile, mimeType, languageHint, settings, key)
            }
            val cleaned = rawText.trim()
            if (cleaned.isEmpty()) {
                OnlineSttResult.Failure(OnlineSttError.ServerOrNetwork("متنی از صدا تشخیص داده نشد. می‌توانید حالت آفلاین را امتحان کنید."))
            } else {
                OnlineSttResult.Success(cleaned, (System.currentTimeMillis() - t0).coerceAtLeast(1L))
            }
        }.getOrElse { t ->
            val err = if (t is HttpErrorException) classifyHttpError(t.code) else classifyException(t)
            OnlineSttResult.Failure(err)
        }
    }

    private fun transcribeViaGemini(
        file: File,
        mimeType: String,
        languageHint: String,
        settings: OnlineSttSettings,
        apiKey: String
    ): String {
        val endpoint = settings.effectiveEndpoint
        val model = settings.effectiveModel
        val url = URL("$endpoint/models/$model:generateContent?key=${java.net.URLEncoder.encode(apiKey, "UTF-8")}")
        val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)

        val promptText = when (languageHint) {
            "en" -> "Transcribe this audio accurately into clean, properly punctuated English text. Return ONLY the transcript."
            "ar" -> "حوّل هذا الصوت بدقة إلى نص عربي نظيف مع علامات الترقيم. أرجع النص فقط دون شرح."
            else -> "این صدا را دقیق و با علائم نگارشی کامل و نیم‌فاصله استاندارد فارسی به متن تبدیل کن. فقط متن نهایی را برگردان و توضیح اضافه ننویس."
        }

        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", promptText))
                    put(JSONObject().put("inlineData", JSONObject().apply {
                        put("mimeType", mimeType)
                        put("data", b64)
                    }))
                })
            }))
        }

        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) throw HttpErrorException(code)
            val resp = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(resp)
            val candidates = json.optJSONArray("candidates") ?: return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                sb.append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
            }
            return sb.toString()
        } finally {
            conn.disconnect()
        }
    }

    private fun transcribeViaOpenAiCompat(
        file: File,
        mimeType: String,
        languageHint: String,
        settings: OnlineSttSettings,
        apiKey: String
    ): String {
        val endpoint = settings.effectiveEndpoint
        val model = settings.effectiveModel
        val targetUrl = if (endpoint.endsWith("/audio/transcriptions")) endpoint else "$endpoint/audio/transcriptions"
        val boundary = "----ShardyBoundary${System.currentTimeMillis()}"

        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }

        try {
            val payload = ByteArrayOutputStream()
            DataOutputStream(payload).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes("\r\n")
                }
                writeField("model", model)
                if (languageHint.isNotBlank()) writeField("language", languageHint)
                writeField("response_format", "json")

                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"${file.name}\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                out.write(file.readBytes())
                out.writeBytes("\r\n--$boundary--\r\n")
            }
            conn.outputStream.use { it.write(payload.toByteArray()) }
            val code = conn.responseCode
            if (code !in 200..299) throw HttpErrorException(code)
            val resp = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return JSONObject(resp).optString("text", "")
        } finally {
            conn.disconnect()
        }
    }

    private class HttpErrorException(val code: Int) : IOException("HTTP $code")

    companion object {
        fun classifyHttpError(code: Int): OnlineSttError = when (code) {
            401, 403 -> OnlineSttError.InvalidKey
            429 -> OnlineSttError.QuotaExceeded
            else -> OnlineSttError.ServerOrNetwork("خطا در پاسخ سرور صوت آنلاین. می‌توانید از تبدیل آفلاین استفاده کنید.")
        }

        fun classifyException(t: Throwable): OnlineSttError = when (t) {
            is UnknownHostException -> OnlineSttError.NoInternet
            is SocketTimeoutException -> OnlineSttError.ServerOrNetwork("زمان انتظار پاسخ سرور به پایان رسید. اتصال اینترنت را بررسی کنید.")
            else -> OnlineSttError.ServerOrNetwork()
        }
    }
}
