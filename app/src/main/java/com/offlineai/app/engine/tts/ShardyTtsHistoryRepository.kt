package com.offlineai.app.engine.tts

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class TtsHistoryEntry(
    val id: String,
    val text: String,
    val createdAtMs: Long,
    val durationSec: Float,
    val charCount: Int,
    val wavFilePath: String?
)

/**
 * Lightweight local JSON history store for «صدای شاردی» utterances (zero Room migration risk).
 * Keeps audio cache bounded so 4 GB / low-storage phones stay clean.
 */
class ShardyTtsHistoryRepository(context: Context) {

    val historyDir: File = File(context.filesDir, "tts_history").apply { mkdirs() }
    private val indexFile = File(historyDir, "history.json")
    private val maxEntries = 40

    private val _entries = MutableStateFlow<List<TtsHistoryEntry>>(emptyList())
    val entries: StateFlow<List<TtsHistoryEntry>> = _entries.asStateFlow()

    init {
        _entries.value = loadFromDisk()
    }

    @Synchronized
    fun addEntry(text: String, durationSec: Float, cachedWavFile: File?): TtsHistoryEntry {
        val cleanText = text.trim()
        val id = UUID.randomUUID().toString()
        val entry = TtsHistoryEntry(
            id = id,
            text = cleanText,
            createdAtMs = System.currentTimeMillis(),
            durationSec = durationSec.coerceAtLeast(0f),
            charCount = cleanText.length,
            wavFilePath = cachedWavFile?.takeIf { it.exists() }?.absolutePath
        )

        val current = _entries.value.toMutableList()
        current.add(0, entry)
        while (current.size > maxEntries) {
            val removed = current.removeAt(current.lastIndex)
            removed.wavFilePath?.let { path -> runCatching { File(path).delete() } }
        }
        _entries.value = current
        saveToDisk(current)
        return entry
    }

    @Synchronized
    fun deleteEntry(id: String) {
        val current = _entries.value.toMutableList()
        val removed = current.find { it.id == id } ?: return
        current.remove(removed)
        removed.wavFilePath?.let { path -> runCatching { File(path).delete() } }
        _entries.value = current
        saveToDisk(current)
    }

    @Synchronized
    fun clearAll() {
        _entries.value.forEach { e ->
            e.wavFilePath?.let { path -> runCatching { File(path).delete() } }
        }
        historyDir.listFiles()?.forEach { f ->
            if (f.extension == "wav") runCatching { f.delete() }
        }
        _entries.value = emptyList()
        saveToDisk(emptyList())
    }

    fun newWavFile(): File {
        historyDir.mkdirs()
        return File(historyDir, "shardy_${System.currentTimeMillis()}.wav")
    }

    private fun loadFromDisk(): List<TtsHistoryEntry> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val path = o.optString("wavFilePath").takeIf { it.isNotBlank() && File(it).exists() }
                    add(
                        TtsHistoryEntry(
                            id = o.getString("id"),
                            text = o.getString("text"),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                            durationSec = o.optDouble("durationSec", 0.0).toFloat(),
                            charCount = o.optInt("charCount", 0),
                            wavFilePath = path
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveToDisk(list: List<TtsHistoryEntry>) {
        runCatching {
            val arr = JSONArray()
            for (e in list) {
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("text", e.text)
                        put("createdAtMs", e.createdAtMs)
                        put("durationSec", e.durationSec.toDouble())
                        put("charCount", e.charCount)
                        put("wavFilePath", e.wavFilePath ?: "")
                    }
                )
            }
            val tmp = File(historyDir, "history.json.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(indexFile)) {
                tmp.copyTo(indexFile, overwrite = true)
                tmp.delete()
            }
        }
    }
}
