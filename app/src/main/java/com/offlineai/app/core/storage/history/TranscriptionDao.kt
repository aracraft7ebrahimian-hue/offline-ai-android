package com.offlineai.app.core.storage.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TranscriptionDao {
    @Query("SELECT * FROM transcriptions ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<TranscriptionEntity>>

    @Query("SELECT * FROM transcriptions ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<TranscriptionEntity>

    @Query(
        "SELECT * FROM transcriptions " +
            "WHERE text LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' OR tagLabel LIKE '%' || :query || '%' OR summaryText LIKE '%' || :query || '%' " +
            "ORDER BY createdAtMillis DESC"
    )
    fun search(query: String): Flow<List<TranscriptionEntity>>

    @Query("SELECT * FROM transcriptions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TranscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TranscriptionEntity): Long

    @Update
    suspend fun update(entity: TranscriptionEntity)

    @Query("DELETE FROM transcriptions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transcriptions")
    suspend fun deleteAll()
}
