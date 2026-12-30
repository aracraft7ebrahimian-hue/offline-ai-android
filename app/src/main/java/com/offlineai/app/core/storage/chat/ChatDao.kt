package com.offlineai.app.core.storage.chat

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAtMillis DESC")
    fun observeAllSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE mode = :mode ORDER BY updatedAtMillis DESC")
    fun observeSessionsByMode(mode: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions ORDER BY updatedAtMillis DESC")
    suspend fun getAllSessionsOnce(): List<ChatSessionEntity>

    @Query(
        "SELECT DISTINCT s.* FROM chat_sessions s " +
            "LEFT JOIN chat_messages m ON s.id = m.sessionId " +
            "WHERE (s.title LIKE '%' || :query || '%' OR m.content LIKE '%' || :query || '%') " +
            "ORDER BY s.updatedAtMillis DESC"
    )
    fun searchSessions(query: String): Flow<List<ChatSessionEntity>>

    @Query(
        "SELECT DISTINCT s.* FROM chat_sessions s " +
            "LEFT JOIN chat_messages m ON s.id = m.sessionId " +
            "WHERE s.mode = :mode AND (s.title LIKE '%' || :query || '%' OR m.content LIKE '%' || :query || '%') " +
            "ORDER BY s.updatedAtMillis DESC"
    )
    fun searchSessionsByMode(mode: String, query: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Update
    suspend fun updateSession(session: ChatSessionEntity)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM chat_sessions WHERE mode = :mode")
    suspend fun deleteSessionsByMode(mode: String)

    @Query("DELETE FROM chat_sessions")
    suspend fun deleteAllSessions()

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY id ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY id ASC")
    suspend fun getMessagesOnce(sessionId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Update
    suspend fun updateMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId AND id > :afterMessageId")
    suspend fun deleteMessagesAfter(sessionId: Long, afterMessageId: Long)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)
}
