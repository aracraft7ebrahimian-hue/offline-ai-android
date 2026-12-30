package com.offlineai.app.core.storage.skin

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.io.File

@Entity(tableName = "minecraft_skins")
data class MinecraftSkinEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val prompt: String,
    val filePath: String,
    val styleLabelFa: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface MinecraftSkinDao {
    @Query("SELECT * FROM minecraft_skins ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<MinecraftSkinEntity>>

    @Query("SELECT * FROM minecraft_skins ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<MinecraftSkinEntity>

    @Insert
    suspend fun insert(entity: MinecraftSkinEntity): Long

    @Query("DELETE FROM minecraft_skins WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM minecraft_skins")
    suspend fun deleteAll()
}

class MinecraftSkinRepository(private val dao: MinecraftSkinDao) {
    fun observeAll(): Flow<List<MinecraftSkinEntity>> = dao.observeAll()

    suspend fun save(prompt: String, filePath: String, styleLabelFa: String): Long =
        dao.insert(
            MinecraftSkinEntity(
                prompt = prompt.trim(),
                filePath = filePath,
                styleLabelFa = styleLabelFa,
                createdAtMillis = System.currentTimeMillis()
            )
        )

    suspend fun delete(entity: MinecraftSkinEntity) {
        runCatching { File(entity.filePath).delete() }
        dao.deleteById(entity.id)
    }

    suspend fun deleteAll() {
        val all = dao.getAllOnce()
        for (item in all) {
            runCatching { File(item.filePath).delete() }
        }
        dao.deleteAll()
    }
}
