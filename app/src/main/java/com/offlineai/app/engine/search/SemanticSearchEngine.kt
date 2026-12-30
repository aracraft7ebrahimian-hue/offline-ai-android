package com.offlineai.app.engine.search

import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.core.storage.search.EmbeddingCacheDao
import com.offlineai.app.core.storage.search.EmbeddingCacheEntity
import com.offlineai.app.engine.chat.LlamaNative
import com.offlineai.app.model.ModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class SearchItemKind(val labelFa: String) {
    VOICE("صدا به متن"),
    NOTE("یادداشت هوشمند"),
    OCR("عکس به متن"),
    SUBTITLE("زیرنویس ویدیو"),
    AGENT("ایجنت آفلاین"),
    CHAT_OFFLINE("چت آفلاین"),
    CHAT_ONLINE("چت آنلاین")
}

data class SemanticSearchHit(
    val id: Long,
    val isChatSession: Boolean,
    val kind: SearchItemKind,
    val title: String,
    val snippet: String,
    val highlightTerms: List<String>,
    val score: Float,
    val timestampMillis: Long,
    val usedVectorModel: Boolean
)

/**
 * Unified offline semantic search across all local records (Voice, Notes, OCR, Subtitles, Agents,
 * Offline Chats, and Online Chats).
 *
 * Uses the downloaded multilingual GGUF embedding model via [LlamaNative] + cached Room vectors
 * for true cosine-similarity matching, and automatically unloads the embedding model right after
 * search to keep RAM free on 4 GB phones.
 */
class SemanticSearchEngine(
    private val modelManager: ModelManager,
    private val historyRepository: HistoryRepository,
    private val chatRepository: ChatRepository,
    private val embeddingCacheDao: EmbeddingCacheDao
) {
    companion object {
        fun normalizePersian(text: String): String {
            return text
                .lowercase()
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace('ة', 'ه')
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace("\u200c", " ")
                .replace(Regex("[\\u064B-\\u065F]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun cosineDot(a: FloatArray, b: FloatArray): Float {
            if (a.size != b.size || a.isEmpty()) return 0f
            var sum = 0f
            for (i in a.indices) sum += a[i] * b[i]
            return sum
        }

        fun extractSnippet(fullText: String, queryTerms: List<String>, maxLen: Int = 180): String {
            val clean = fullText.replace('\n', ' ').trim()
            if (clean.length <= maxLen) return clean
            val normText = normalizePersian(clean)
            var bestPos = -1
            for (term in queryTerms) {
                if (term.length < 2) continue
                val idx = normText.indexOf(term)
                if (idx >= 0) {
                    bestPos = idx
                    break
                }
            }
            if (bestPos < 0) return clean.take(maxLen).trimEnd() + "…"
            val start = (bestPos - 45).coerceAtLeast(0)
            val end = (start + maxLen).coerceAtMost(clean.length)
            val prefix = if (start > 0) "…" else ""
            val suffix = if (end < clean.length) "…" else ""
            return prefix + clean.substring(start, end).trim() + suffix
        }

        fun lexicalOverlapScore(queryNorm: String, contentNorm: String): Float {
            if (queryNorm.isBlank() || contentNorm.isBlank()) return 0f
            if (contentNorm.contains(queryNorm)) return 0.95f
            val qTokens = queryNorm.split(' ').filter { it.length >= 2 }.distinct()
            if (qTokens.isEmpty()) return 0f
            var matched = 0f
            for (qt in qTokens) {
                when {
                    contentNorm.contains(qt) -> matched += 1f
                    qt.length >= 4 && contentNorm.contains(qt.take(qt.length - 1)) -> matched += 0.65f
                }
            }
            return (matched / qTokens.size.toFloat()).coerceIn(0f, 0.9f)
        }
    }

    private data class CorpusDoc(
        val key: String,
        val id: Long,
        val isChatSession: Boolean,
        val kind: SearchItemKind,
        val title: String,
        val fullText: String,
        val timestampMillis: Long
    )

    suspend fun search(query: String): List<SemanticSearchHit> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        val corpus = buildCorpus()
        if (corpus.isEmpty()) return@withContext emptyList()

        val normQuery = normalizePersian(cleanQuery)
        val queryTerms = normQuery.split(' ').filter { it.length >= 2 }.distinct()

        val embFile = modelManager.semanticEmbeddingFile()
        if (embFile != null && LlamaNative.isAvailable) {
            var handle = 0L
            try {
                LlamaNative.nativeInitBackend()
                handle = LlamaNative.nativeLoadEmbeddingModel(embFile.absolutePath, 2)
                val queryVec = LlamaNative.nativeComputeEmbedding(
                    handle,
                    "query: $cleanQuery".toByteArray(Charsets.UTF_8)
                )
                if (queryVec != null && queryVec.isNotEmpty()) {
                    val hits = ArrayList<SemanticSearchHit>(corpus.size)
                    for (doc in corpus) {
                        val docVec = getOrComputeEmbedding(handle, doc)
                        val vecScore = if (docVec != null) cosineDot(queryVec, docVec) else 0f
                        val lexScore = lexicalOverlapScore(
                            normQuery,
                            normalizePersian("${doc.title} ${doc.fullText}")
                        )
                        val combined = (vecScore * 0.75f + lexScore * 0.25f)
                        if (combined >= 0.42f || lexScore >= 0.35f) {
                            hits.add(
                                SemanticSearchHit(
                                    id = doc.id,
                                    isChatSession = doc.isChatSession,
                                    kind = doc.kind,
                                    title = doc.title,
                                    snippet = extractSnippet(doc.fullText, queryTerms),
                                    highlightTerms = queryTerms,
                                    score = combined.coerceIn(0f, 1f),
                                    timestampMillis = doc.timestampMillis,
                                    usedVectorModel = true
                                )
                            )
                        }
                    }
                    return@withContext hits.sortedByDescending { it.score }.take(30)
                }
            } catch (_: Exception) {
                // Fall back smoothly to normalized Persian lexical matching below
            } finally {
                if (handle != 0L) {
                    runCatching { LlamaNative.nativeFreeEmbedding(handle) }
                }
            }
        }

        // Fast normalized Persian matching when embedding model is not downloaded yet
        corpus.mapNotNull { doc ->
            val score = lexicalOverlapScore(normQuery, normalizePersian("${doc.title} ${doc.fullText}"))
            if (score >= 0.2f) {
                SemanticSearchHit(
                    id = doc.id,
                    isChatSession = doc.isChatSession,
                    kind = doc.kind,
                    title = doc.title,
                    snippet = extractSnippet(doc.fullText, queryTerms),
                    highlightTerms = queryTerms,
                    score = score,
                    timestampMillis = doc.timestampMillis,
                    usedVectorModel = false
                )
            } else null
        }.sortedByDescending { it.score }.take(30)
    }

    private suspend fun buildCorpus(): List<CorpusDoc> {
        val docs = ArrayList<CorpusDoc>()
        val records = historyRepository.getAllOnce()
        for (r in records) {
            val kind = when {
                r.sourceType == "NOTE" -> SearchItemKind.NOTE
                r.sourceType == "OCR" -> SearchItemKind.OCR
                r.sourceType == "SUBTITLE" -> SearchItemKind.SUBTITLE
                r.sourceType.startsWith("AGENT_") -> SearchItemKind.AGENT
                else -> SearchItemKind.VOICE
            }
            val combinedText = listOf(r.summaryText, r.text).filter { it.isNotBlank() }.joinToString("\n")
            docs.add(
                CorpusDoc(
                    key = "rec_${r.id}",
                    id = r.id,
                    isChatSession = false,
                    kind = kind,
                    title = r.title,
                    fullText = combinedText,
                    timestampMillis = r.createdAtMillis
                )
            )
        }

        val sessions = chatRepository.getAllSessionsOnce()
        for (s in sessions) {
            val msgs = chatRepository.getMessagesOnce(s.id)
            val body = msgs.joinToString("\n") { it.content }.take(1800)
            if (body.isBlank()) continue
            docs.add(
                CorpusDoc(
                    key = "chat_${s.id}",
                    id = s.id,
                    isChatSession = true,
                    kind = if (s.mode == "ONLINE") SearchItemKind.CHAT_ONLINE else SearchItemKind.CHAT_OFFLINE,
                    title = s.title,
                    fullText = body,
                    timestampMillis = s.updatedAtMillis
                )
            )
        }
        return docs
    }

    private suspend fun getOrComputeEmbedding(handle: Long, doc: CorpusDoc): FloatArray? {
        val passage = "passage: ${doc.title}\n${doc.fullText.take(650)}"
        val hash = passage.hashCode()
        val cached = embeddingCacheDao.getByKey(doc.key)
        if (cached != null && cached.contentHash == hash && cached.vectorBlob.isNotEmpty()) {
            return bytesToFloatArray(cached.vectorBlob)
        }
        val vec = LlamaNative.nativeComputeEmbedding(handle, passage.toByteArray(Charsets.UTF_8))
            ?: return null
        embeddingCacheDao.upsert(
            EmbeddingCacheEntity(
                itemKey = doc.key,
                contentHash = hash,
                vectorBlob = floatArrayToBytes(vec)
            )
        )
        return vec
    }

    private fun floatArrayToBytes(arr: FloatArray): ByteArray {
        val buf = ByteBuffer.allocate(arr.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in arr) buf.putFloat(v)
        return buf.array()
    }

    private fun bytesToFloatArray(bytes: ByteArray): FloatArray {
        val count = bytes.size / 4
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(count) { buf.float }
    }
}
