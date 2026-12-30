package com.offlineai.app.core.storage.history

import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: TranscriptionDao) {

    fun observeAll(): Flow<List<TranscriptionEntity>> = dao.observeAll()

    fun search(query: String): Flow<List<TranscriptionEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) dao.observeAll() else dao.search(trimmed)
    }

    suspend fun getAllOnce(): List<TranscriptionEntity> = dao.getAllOnce()

    suspend fun getById(id: Long): TranscriptionEntity? = dao.getById(id)

    suspend fun saveNew(
        title: String,
        text: String,
        segmentsJson: String = "[]",
        sourceType: String,
        durationSeconds: Float = 0f,
        tagLabel: String = "",
        summaryText: String = ""
    ): Long {
        val now = System.currentTimeMillis()
        return dao.insert(
            TranscriptionEntity(
                title = title,
                text = text,
                segmentsJson = segmentsJson,
                sourceType = sourceType,
                durationSeconds = durationSeconds,
                createdAtMillis = now,
                updatedAtMillis = now,
                tagLabel = tagLabel,
                summaryText = summaryText
            )
        )
    }

    suspend fun updateText(id: Long, newTitle: String, newText: String): Boolean {
        val existing = dao.getById(id) ?: return false
        dao.update(
            existing.copy(
                title = newTitle,
                text = newText,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()
}
