package com.offlineai.app.engine.chat

import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class OnlineConnectionTestResult(
    val success: Boolean,
    val messageFa: String
)

/**
 * Streaming HTTPS client for "شاردی آنلاین".
 * - Uses ONLY the user's encrypted token from [SecureTokenStore]
 * - Never logs, prints, or exposes the token in error messages or history
 * - Supports instant mid-stream cancellation via [requestStop]
 */
class ShardyOnlineClient(
    private val tokenStore: SecureTokenStore,
    private val connectivityObserver: ConnectivityObserver
) {
    private val stopRequested = AtomicBoolean(false)
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    fun requestStop() {
        stopRequested.set(true)
        activeConnection.getAndSet(null)?.let { conn ->
            runCatching { conn.disconnect() }
        }
    }

    suspend fun testConnection(
        token: String,
        endpointBaseUrl: String = AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL
    ): OnlineConnectionTestResult = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        if (cleanToken.length < 8) {
            return@withContext OnlineConnectionTestResult(
                success = false,
                messageFa = "توکن واردشده کوتاه یا نامعتبر است."
            )
        }
        if (!connectivityObserver.isOnline()) {
            return@withContext OnlineConnectionTestResult(
                success = false,
                messageFa = "اتصال اینترنت برقرار نیست. برای تست اتصال شاردی آنلاین به اینترنت نیاز است."
            )
        }

        val cleanBase = endpointBaseUrl.trim().trimEnd('/').ifEmpty { AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL }
        if (!cleanBase.startsWith("https://")) {
            return@withContext OnlineConnectionTestResult(
                success = false,
                messageFa = "آدرس اتصال باید امن (https://) باشد."
            )
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL("$cleanBase/models")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 12_000
                setRequestProperty("Authorization", "Bearer $cleanToken")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Shardy-Android/3.0")
            }
            val code = conn.responseCode
            when {
                code in 200..299 -> OnlineConnectionTestResult(
                    success = true,
                    messageFa = "اتصال به شاردی آنلاین با موفقیت تأیید شد."
                )
                code == 401 || code == 403 -> OnlineConnectionTestResult(
                    success = false,
                    messageFa = "توکن شاردی معتبر نیست یا منقضی شده است. لطفاً توکن خود را بررسی کنید."
                )
                code == 404 -> {
                    // Some custom Shardy gateways only expose /chat/completions; probe gently
                    probeCompletionsEndpoint(cleanBase, cleanToken)
                }
                code == 429 -> OnlineConnectionTestResult(
                    success = false,
                    messageFa = "تعداد درخواست‌ها بیش از حد مجاز است. چند لحظه بعد دوباره امتحان کنید."
                )
                else -> OnlineConnectionTestResult(
                    success = false,
                    messageFa = "سرور شاردی آنلاین پاسخ نامعتبر داد (کد $code)."
                )
            }
        } catch (_: UnknownHostException) {
            OnlineConnectionTestResult(
                success = false,
                messageFa = "امکان دسترسی به سرور شاردی آنلاین وجود ندارد. اینترنت یا آدرس اتصال را بررسی کنید."
            )
        } catch (_: SocketTimeoutException) {
            OnlineConnectionTestResult(
                success = false,
                messageFa = "زمان پاسخ سرور به پایان رسید. وضعیت اینترنت خود را بررسی کنید."
            )
        } catch (_: Exception) {
            OnlineConnectionTestResult(
                success = false,
                messageFa = "برقراری اتصال با شاردی آنلاین ناموفق بود. لطفاً دوباره تلاش کنید."
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun probeCompletionsEndpoint(baseUrl: String, token: String): OnlineConnectionTestResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("$baseUrl/chat/completions")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "Shardy-Android/3.0")
            }
            val payload = JSONObject().apply {
                put("model", AppConfig.DEFAULT_SHARDY_ONLINE_MODEL_ID)
                put("max_tokens", 1)
                put("stream", false)
                put(
                    "messages",
                    JSONArray().put(
                        JSONObject().put("role", "user").put("content", "سلام")
                    )
                )
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            val code = conn.responseCode
            when {
                code in 200..299 -> OnlineConnectionTestResult(true, "اتصال به شاردی آنلاین با موفقیت تأیید شد.")
                code == 401 || code == 403 -> OnlineConnectionTestResult(false, "توکن شاردی نامعتبر است.")
                else -> OnlineConnectionTestResult(false, "پاسخ نامعتبر از سرور شاردی آنلاین (کد $code).")
            }
        } catch (_: Exception) {
            OnlineConnectionTestResult(false, "برقراری اتصال با سرور شاردی آنلاین ناموفق بود.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun streamReply(
        history: List<ChatMessageEntity>,
        continuationPrefix: String? = null,
        onTokenChunk: (String) -> Unit
    ): GenerationOutcome = withContext(Dispatchers.IO) {
        val token = tokenStore.getToken()
            ?: throw IllegalStateException("توکن شاردی وارد نشده است. لطفاً ابتدا از بخش «توکن شاردی» توکن خود را وارد کنید یا از «شاردی آفلاین» استفاده کنید.")

        if (!connectivityObserver.isOnline()) {
            throw IllegalStateException("اتصال اینترنت برقرار نیست. برای چت آنلاین به اینترنت نیاز دارید؛ در هر زمان می‌توانید روی «شاردی آفلاین» جابه‌جا شوید.")
        }

        stopRequested.set(false)
        val baseUrl = tokenStore.getEndpointUrl()
        val url = URL("$baseUrl/chat/completions")

        val messagesArr = JSONArray().apply {
            put(
                JSONObject()
                    .put("role", "system")
                    .put("content", AppConfig.DEFAULT_PERSIAN_SYSTEM_PROMPT)
            )
            history.takeLast(20).forEach { msg ->
                if (msg.content.isNotBlank()) {
                    put(
                        JSONObject()
                            .put("role", if (msg.role == "assistant") "assistant" else "user")
                            .put("content", msg.content.trim())
                    )
                }
            }
            if (!continuationPrefix.isNullOrBlank()) {
                put(
                    JSONObject()
                        .put("role", "assistant")
                        .put("content", continuationPrefix)
                )
                put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", "لطفاً ادامه پاسخ قبلی را دقیقاً از همان‌جا بدون تکرار بنویس.")
                )
            }
        }

        val bodyJson = JSONObject().apply {
            put("model", AppConfig.DEFAULT_SHARDY_ONLINE_MODEL_ID)
            put("stream", true)
            put("temperature", 0.65)
            put("messages", messagesArr)
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "text/event-stream, application/json")
                setRequestProperty("User-Agent", "Shardy-Android/3.0")
            }
            activeConnection.set(conn)

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson.toString())
                writer.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException(
                    when (code) {
                        401, 403 -> "توکن شاردی معتبر نیست یا منقضی شده است. لطفاً توکن خود را در تنظیمات بررسی کنید."
                        429 -> "تعداد درخواست‌های شاردی آنلاین به سقف مجاز رسیده است. کمی بعد دوباره امتحان کنید."
                        in 500..599 -> "سرور شاردی آنلاین موقتاً در دسترس نیست. می‌توانید از «شاردی آفلاین» استفاده کنید."
                        else -> "پاسخ نامعتبر از شاردی آنلاین (کد $code)."
                    }
                )
            }

            val contentType = conn.contentType.orEmpty().lowercase()
            if (contentType.contains("application/json")) {
                val raw = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                val root = JSONObject(raw)
                val content = root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "")
                    .orEmpty()
                if (content.isNotEmpty()) onTokenChunk(content)
                return@withContext GenerationOutcome.COMPLETED
            }

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    if (stopRequested.get()) {
                        return@withContext GenerationOutcome.STOPPED_BY_USER
                    }
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val data = trimmed.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isEmpty()) continue

                    val obj = runCatching { JSONObject(data) }.getOrNull() ?: continue
                    val delta = obj.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("delta")
                        ?.optString("content", "")
                        .orEmpty()
                    if (delta.isNotEmpty()) {
                        onTokenChunk(delta)
                    }
                }
            }
            if (stopRequested.get()) GenerationOutcome.STOPPED_BY_USER else GenerationOutcome.COMPLETED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (stopRequested.get()) {
                return@withContext GenerationOutcome.STOPPED_BY_USER
            }
            when (e) {
                is IllegalStateException -> throw e
                is UnknownHostException -> throw IllegalStateException(
                    "اتصال به سرور شاردی آنلاین برقرار نشد. اینترنت خود را بررسی کنید یا از «شاردی آفلاین» استفاده کنید."
                )
                is SocketTimeoutException -> throw IllegalStateException(
                    "زمان پاسخ شاردی آنلاین به پایان رسید. دوباره تلاش کنید."
                )
                else -> throw IllegalStateException(
                    "خطا در دریافت پاسخ از شاردی آنلاین. اینترنت یا توکن خود را بررسی کنید."
                )
            }
        } finally {
            activeConnection.set(null)
            runCatching { conn?.disconnect() }
        }
    }
}
