package com.offlineai.app.core.storage.search

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "embedding_cache")
data class EmbeddingCacheEntity(
    @PrimaryKey
    val itemKey: String,
    val contentHash: Int,
    val vectorBlob: ByteArray,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface EmbeddingCacheDao {
    @Query("SELECT * FROM embedding_cache WHERE itemKey = :key LIMIT 1")
    suspend fun getByKey(key: String): EmbeddingCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EmbeddingCacheEntity)

    @Query("DELETE FROM embedding_cache")
    suspend fun clearAll()
}
