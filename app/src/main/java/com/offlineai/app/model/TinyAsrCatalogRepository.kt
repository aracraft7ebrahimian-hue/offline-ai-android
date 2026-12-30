package com.offlineai.app.model

import android.content.Context
import com.offlineai.app.core.network.ConnectivityObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

data class TinyAsrCatalogItem(
    val id: String,               // e.g. "tiny_ar", "tiny_en-es-it-pt"
    val primaryLangCode: String,  // e.g. "ar", "en", "fa", "tr"
    val nativeName: String,       // Language name in its OWN script
    val searchTags: String,       // Persian + English + ISO code search keywords
    val remotePath: String,       // e.g. "models/ar.tzf.gz"
    val downloadUrl: String,
    val downloadSizeBytes: Long,
    val requiredRamGb: Int = 4,
    val speedLabelFa: String = "بسیار سریع",
    val accuracyLabelFa: String = "خوب"
)

sealed class TinyCatalogLoadState {
    data object Idle : TinyCatalogLoadState()
    data object Loading : TinyCatalogLoadState()
    data class Ready(val fromLiveNetwork: Boolean) : TinyCatalogLoadState()
    data class OfflineOrError(val messageFa: String) : TinyCatalogLoadState()
}

/**
 * Dynamic Hugging Face catalog for TelegramMessenger/TinyASR (.tzf.gz models):
 * - Fetches the live file tree from Hugging Face with clean language search
 * - Resumable HTTP 206 download + GZIP decompression (.tzf.gz -> .tzf) + integrity validation
 * - Delete with automatic active-model fallback to default Persian ASR
 * - Works 100% offline for already-downloaded models even if catalog fetch fails
 */
class TinyAsrCatalogRepository(
    context: Context,
    private val modelsRootDir: File,
    private val connectivityObserver: ConnectivityObserver? = null,
    private val onActiveTinyChanged: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val tinyDir = File(modelsRootDir, "tinyasr_catalog").apply { mkdirs() }
    private val prefs = appContext.getSharedPreferences("shardy_tinyasr_catalog", Context.MODE_PRIVATE)
    private val downloader = ResumableDownloader()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _catalog = MutableStateFlow<List<TinyAsrCatalogItem>>(curatedFallbackCatalog())
    val catalog: StateFlow<List<TinyAsrCatalogItem>> = _catalog.asStateFlow()

    private val _loadState = MutableStateFlow<TinyCatalogLoadState>(TinyCatalogLoadState.Idle)
    val loadState: StateFlow<TinyCatalogLoadState> = _loadState.asStateFlow()

    private val _statuses = MutableStateFlow<Map<String, ModelStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, ModelStatus>> = _statuses.asStateFlow()

    /** Empty string means default built-in Persian fast model (Shenava Rizeh). */
    private val _activeTinyId = MutableStateFlow(prefs.getString(KEY_ACTIVE_TINY_ID, "") ?: "")
    val activeTinyId: StateFlow<String> = _activeTinyId.asStateFlow()

    companion object {
        private const val KEY_ACTIVE_TINY_ID = "active_tiny_catalog_id"
        private const val HF_TREE_API = "https://huggingface.co/api/models/TelegramMessenger/TinyASR/tree/main/models"
        private const val HF_RESOLVE_BASE = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/"
        private const val MIN_VALID_TZF_BYTES = 2_000_000L

        private val LANG_NATIVE_MAP: Map<String, Pair<String, String>> = mapOf(
            "fa" to ("فارسی (تاینی)" to "persian farsi فارسی fa"),
            "en-fa" to ("English + فارسی" to "english persian فارسی انگلیسی en fa"),
            "en-es-it-pt" to ("English • Español • Italiano • Português" to "english spanish italian portuguese انگلیسی اسپانیایی ایتالیایی پرتغالی en es it pt"),
            "ar" to ("العربية" to "arabic عربی العربیة ar"),
            "fr-de" to ("Français • Deutsch" to "french german فرانسوی آلمانی fr de"),
            "tr-az" to ("Türkçe • Azərbaycan" to "turkish azerbaijani ترکی آذربایجانی tr az"),
            "en-ru-uk" to ("English • Русский • Українська" to "english russian ukrainian روسی اوکراینی انگلیسی ru uk en"),
            "ja" to ("日本語" to "japanese ژاپنی ja"),
            "ko" to ("한국어" to "korean کره‌ای ko"),
            "zh" to ("中文" to "chinese mandarin چینی zh"),
            "yue" to ("粵語 (Cantonese)" to "cantonese کانتونی چینی yue"),
            "hi-mr-ur" to ("हिन्दी • मराठी • اردو" to "hindi urdu marathi هندی اردو hi ur"),
            "ku" to ("کوردی" to "kurdish کردی کوردی ku"),
            "tg" to ("Тоҷикӣ" to "tajik تاجیکی tg"),
            "uz" to ("Oʻzbekcha" to "uzbek ازبکی uz"),
            "tk" to ("Türkmençe" to "turkmen ترکمنی tk"),
            "kk-ky" to ("Қазақша • Кыргызча" to "kazakh kyrgyz قزاقی قرقیزی kk ky"),
            "he" to ("עברית" to "hebrew عبری he"),
            "el" to ("Ελληνικά" to "greek یونانی el"),
            "nl-sv-no-da-is-af" to ("Nederlands • Svenska • Norsk • Dansk" to "dutch swedish norwegian danish هلندی سوئدی نروژی دانمارکی nl sv no da"),
            "pl-cs-sk" to ("Polski • Čeština • Slovenčina" to "polish czech slovak لهستانی چکی اسلواکی pl cs sk"),
            "id-ms" to ("Bahasa Indonesia • Melayu" to "indonesian malay اندونزیایی مالایی id ms"),
            "vi" to ("Tiếng Việt" to "vietnamese ویتنامی vi"),
            "th-lo" to ("ไทย • ລາວ" to "thai lao تایلندی لائوسی th lo"),
            "bn" to ("বাংলা" to "bengali بنگالی bn"),
            "ka-hy" to ("ქართული • Հայերեն" to "georgian armenian گرجی ارمنی ka hy"),
            "bg-sr-hr-bs-sl-mk" to ("Български • Srpski • Hrvatski" to "bulgarian serbian croatian بلغاری صربی کرواتی bg sr hr"),
            "hu-fi-et" to ("Magyar • Suomi • Eesti" to "hungarian finnish estonian مجاری فنلاندی استونیایی hu fi et"),
            "ro-sq" to ("Română • Shqip" to "romanian albanian رومانیایی آلبانیایی ro sq"),
            "am" to ("አማርኛ" to "amharic امهری am"),
            "be" to ("Беларуская" to "belarusian بلاروسی be"),
            "lt-lv" to ("Lietuvių • Latviešu" to "lithuanian latvian لیتوانیایی لتونیایی lt lv"),
            "mn" to ("Монгол" to "mongolian مغولی mn"),
            "my" to ("မြန်မာ" to "burmese برمه‌ای my"),
            "en-km" to ("English • ខ្មែរ" to "english khmer کامبوجی انگلیسی km"),
            "ta-te-kn-ml" to ("தமிழ் • తెలుగు • ಕನ್ನಡ • മലയാളം" to "tamil telugu kannada malayalam تامیلی ta te"),
            "gu-bn-pa-si-or-as" to ("ગુજરાતી • ਪੰਜਾਬੀ • සිංහල" to "gujarati punjabi sinhala گجراتی پنجابی gu pa"),
            "tt-ba" to ("Татарча • Башҡортса" to "tatar bashkir تاتاری tt ba")
        )

        fun curatedFallbackCatalog(): List<TinyAsrCatalogItem> = listOf(
            buildItem("models/en-es-it-pt.tzf.gz", 32_201_841L),
            buildItem("models/ar.tzf.gz", 31_288_180L),
            buildItem("models/en-fa.tzf.gz", 30_111_631L),
            buildItem("models/fa.tzf.gz", 35_815_690L),
            buildItem("models/fr-de.tzf.gz", 32_274_593L),
            buildItem("models/tr-az.tzf.gz", 31_313_496L),
            buildItem("models/en-ru-uk.tzf.gz", 33_400_935L),
            buildItem("models/ja.tzf.gz", 38_764_152L),
            buildItem("models/ko.tzf.gz", 37_771_646L),
            buildItem("models/zh.tzf.gz", 37_248_428L),
            buildItem("models/hi-mr-ur.tzf.gz", 31_845_582L),
            buildItem("models/ku.tzf.gz", 36_787_158L),
            buildItem("models/tg.tzf.gz", 36_742_394L)
        )

        fun buildItem(remotePath: String, sizeBytes: Long): TinyAsrCatalogItem {
            val base = remotePath.substringAfterLast('/').removeSuffix(".tzf.gz")
            val primaryCode = base.substringBefore('-')
            val mapped = LANG_NATIVE_MAP[base]
            val nativeName = mapped?.first ?: base.uppercase()
            val tags = mapped?.second ?: "$base $primaryCode"
            return TinyAsrCatalogItem(
                id = "tiny_$base",
                primaryLangCode = primaryCode,
                nativeName = nativeName,
                searchTags = "$nativeName $tags $base",
                remotePath = remotePath,
                downloadUrl = "$HF_RESOLVE_BASE$remotePath",
                downloadSizeBytes = sizeBytes.coerceAtLeast(1L)
            )
        }
    }

    init {
        refreshDiskStates()
    }

    fun resolvedTzfFile(item: TinyAsrCatalogItem): File =
        File(tinyDir, "${item.id}.tzf")

    fun activeTinyModelFile(): File? {
        val id = _activeTinyId.value
        if (id.isBlank()) return null
        val item = _catalog.value.find { it.id == id } ?: return null
        return resolvedTzfFile(item).takeIf { it.exists() && it.length() >= MIN_VALID_TZF_BYTES }
    }

    fun activeTinyItem(): TinyAsrCatalogItem? {
        val id = _activeTinyId.value
        if (id.isBlank()) return null
        return _catalog.value.find { it.id == id }
            ?.takeIf { resolvedTzfFile(it).exists() }
    }

    fun clearActiveTinySelection() {
        _activeTinyId.value = ""
        prefs.edit().putString(KEY_ACTIVE_TINY_ID, "").apply()
        onActiveTinyChanged()
    }

    fun selectActiveTinyModel(id: String): Boolean {
        val item = _catalog.value.find { it.id == id } ?: return false
        val file = resolvedTzfFile(item)
        if (!file.exists() || file.length() < MIN_VALID_TZF_BYTES) return false
        _activeTinyId.value = id
        prefs.edit().putString(KEY_ACTIVE_TINY_ID, id).apply()
        onActiveTinyChanged()
        return true
    }

    fun filterCatalog(query: String): List<TinyAsrCatalogItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return _catalog.value
        return _catalog.value.filter { it.searchTags.lowercase().contains(q) }
    }

    suspend fun fetchLiveCatalog(apiUrlOverride: String = HF_TREE_API): Boolean = withContext(Dispatchers.IO) {
        if (connectivityObserver != null && !connectivityObserver.isOnline()) {
            _loadState.value = TinyCatalogLoadState.OfflineOrError(
                "اتصال اینترنت برقرار نیست. مدل‌های دانلودشده همچنان آفلاین کار می‌کنند."
            )
            return@withContext false
        }
        _loadState.value = TinyCatalogLoadState.Loading
        runCatching {
            val conn = (URL(apiUrlOverride).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONArray(raw)
                val parsed = mutableListOf<TinyAsrCatalogItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path", "")
                    if (!path.endsWith(".tzf.gz")) continue
                    val size = obj.optLong("size", 32_000_000L)
                    parsed.add(buildItem(path, size))
                }
                if (parsed.isNotEmpty()) {
                    // Keep English, Arabic, Persian at top for fast discovery
                    val priority = listOf("tiny_fa", "tiny_en-es-it-pt", "tiny_ar", "tiny_en-fa")
                    val sorted = parsed.sortedWith(
                        compareBy<TinyAsrCatalogItem> {
                            val idx = priority.indexOf(it.id)
                            if (idx >= 0) idx else 100
                        }.thenBy { it.nativeName }
                    )
                    _catalog.value = sorted
                    refreshDiskStates()
                    _loadState.value = TinyCatalogLoadState.Ready(fromLiveNetwork = true)
                    true
                } else {
                    _loadState.value = TinyCatalogLoadState.OfflineOrError("فهرست مدل‌های تاینی دریافت نشد. دوباره تلاش کنید.")
                    false
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            _loadState.value = TinyCatalogLoadState.OfflineOrError(
                "امکان دریافت فهرست آنلاین مدل‌های تاینی نبود. اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
            )
            false
        }
    }

    fun refreshDiskStates() {
        val map = LinkedHashMap<String, ModelStatus>()
        for (item in _catalog.value) {
            val existing = _statuses.value[item.id]
            if (activeJobs.containsKey(item.id) &&
                (existing is ModelStatus.Downloading || existing is ModelStatus.Extracting)
            ) {
                map[item.id] = existing
                continue
            }
            val finalFile = resolvedTzfFile(item)
            val partFile = File(tinyDir, "${item.id}.tzf.part")
            map[item.id] = when {
                finalFile.exists() && finalFile.length() >= MIN_VALID_TZF_BYTES ->
                    ModelStatus.Ready(finalFile.length(), verifiedHealthy = true)
                partFile.exists() && partFile.length() > 0L ->
                    ModelStatus.Paused(partFile.length(), item.downloadSizeBytes)
                else -> ModelStatus.NotDownloaded
            }
        }
        _statuses.value = map
        // Reconcile active selection if deleted
        if (_activeTinyId.value.isNotBlank() && activeTinyModelFile() == null) {
            clearActiveTinySelection()
        }
    }

    fun startDownload(itemId: String) {
        val item = _catalog.value.find { it.id == itemId } ?: return
        if (activeJobs[itemId]?.isActive == true) return

        val job = scope.launch {
            try {
                val artifact = ModelArtifact(
                    id = item.id,
                    downloadUrl = item.downloadUrl,
                    finalFileName = "${item.id}.tzf",
                    expectedCompressedBytes = item.downloadSizeBytes,
                    expectedUncompressedBytes = item.downloadSizeBytes,
                    isGzipped = true
                )
                _statuses.update { it + (itemId to ModelStatus.Downloading(0L, item.downloadSizeBytes, 0L)) }
                val tzfFinal = downloader.downloadAndPrepare(
                    artifact = artifact,
                    moduleDir = tinyDir,
                    onProgress = { dl, total, speed ->
                        _statuses.update {
                            it + (itemId to ModelStatus.Downloading(dl, total.coerceAtLeast(item.downloadSizeBytes), speed))
                        }
                    },
                    onExtracting = {
                        _statuses.update { it + (itemId to ModelStatus.Extracting) }
                    }
                )
                if (tzfFinal.length() < MIN_VALID_TZF_BYTES) {
                    tzfFinal.delete()
                    error("فایل بازشده ناقص است.")
                }
                _statuses.update { it + (itemId to ModelStatus.Ready(tzfFinal.length(), verifiedHealthy = true)) }
            } catch (_: CancellationException) {
                refreshDiskStates()
            } catch (_: Throwable) {
                val partBytes = File(tinyDir, "${item.id}.tzf.part").takeIf { it.exists() }?.length() ?: 0L
                _statuses.update {
                    it + (itemId to ModelStatus.Error(
                        messageFa = "دانلود متوقف شد؛ اتصال اینترنت را بررسی کرده و ادامه دهید.",
                        downloadedBytes = partBytes,
                        totalBytes = item.downloadSizeBytes
                    ))
                }
            } finally {
                activeJobs.remove(itemId)
            }
        }
        activeJobs[itemId] = job
    }

    fun pauseDownload(itemId: String) {
        activeJobs.remove(itemId)?.cancel()
        refreshDiskStates()
    }

    fun deleteModel(itemId: String) {
        activeJobs.remove(itemId)?.cancel()
        val item = _catalog.value.find { it.id == itemId } ?: return
        resolvedTzfFile(item).delete()
        File(tinyDir, "${item.id}.tzf.gz").delete()
        File(tinyDir, "${item.id}.tzf.gz.part").delete()
        File(tinyDir, "${item.id}.tzf.tmp").delete()
        if (_activeTinyId.value == itemId) {
            clearActiveTinySelection()
        }
        refreshDiskStates()
    }

    fun totalOccupiedBytes(): Long =
        tinyDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L

    private fun decompressGzipVerified(gzFile: File, outFile: File) {
        GZIPInputStream(FileInputStream(gzFile).buffered(64 * 1024)).use { gis ->
            FileOutputStream(outFile).buffered(64 * 1024).use { fos ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = gis.read(buf)
                    if (read <= 0) break
                    fos.write(buf, 0, read)
                }
                fos.flush()
            }
        }
    }
}
