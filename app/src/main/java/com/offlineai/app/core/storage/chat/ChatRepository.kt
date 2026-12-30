package com.offlineai.app.core.storage.chat

import kotlinx.coroutines.flow.Flow

class ChatRepository(private val dao: ChatDao) {

    fun observeSessions(query: String = "", mode: String? = null): Flow<List<ChatSessionEntity>> {
        val trimmed = query.trim()
        return when {
            mode != null && trimmed.isEmpty() -> dao.observeSessionsByMode(mode)
            mode != null -> dao.searchSessionsByMode(mode, trimmed)
            trimmed.isEmpty() -> dao.observeAllSessions()
            else -> dao.searchSessions(trimmed)
        }
    }

    suspend fun getAllSessionsOnce(): List<ChatSessionEntity> = dao.getAllSessionsOnce()

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(sessionId)

    suspend fun getMessagesOnce(sessionId: Long): List<ChatMessageEntity> =
        dao.getMessagesOnce(sessionId)

    suspend fun getSessionById(sessionId: Long): ChatSessionEntity? =
        dao.getSessionById(sessionId)

    suspend fun createSessionFromFirstMessage(
        firstMessageText: String,
        mode: String = "OFFLINE"
    ): Long {
        val now = System.currentTimeMillis()
        val title = buildAutoTitle(firstMessageText)
        return dao.insertSession(
            ChatSessionEntity(
                title = title,
                createdAtMillis = now,
                updatedAtMillis = now,
                mode = mode
            )
        )
    }

    suspend fun addMessage(
        sessionId: Long,
        role: String,
        content: String,
        isIncomplete: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val msgId = dao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                content = content,
                createdAtMillis = now,
                isIncomplete = isIncomplete
            )
        )
        dao.getSessionById(sessionId)?.let { session ->
            dao.updateSession(session.copy(updatedAtMillis = now))
        }
        return msgId
    }

    suspend fun updateMessage(message: ChatMessageEntity) {
        dao.updateMessage(message)
        dao.getSessionById(message.sessionId)?.let { session ->
            dao.updateSession(session.copy(updatedAtMillis = System.currentTimeMillis()))
        }
    }

    suspend fun updateSessionTitleIfFirst(sessionId: Long, newTitleSource: String) {
        val session = dao.getSessionById(sessionId) ?: return
        dao.updateSession(
            session.copy(
                title = buildAutoTitle(newTitleSource),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMessagesAfter(sessionId: Long, messageId: Long) {
        dao.deleteMessagesAfter(sessionId, messageId)
    }

    suspend fun deleteMessageById(messageId: Long) {
        dao.deleteMessageById(messageId)
    }

    suspend fun deleteSession(sessionId: Long) = dao.deleteSessionById(sessionId)

    suspend fun deleteSessionsByMode(mode: String) = dao.deleteSessionsByMode(mode)

    suspend fun deleteAllSessions() = dao.deleteAllSessions()

    private fun buildAutoTitle(text: String): String {
        val clean = text.replace('\n', ' ').trim()
        return when {
            clean.isEmpty() -> "گفتگوی جدید"
            clean.length <= 40 -> clean
            else -> clean.take(40).trimEnd() + "…"
        }
    }
}
