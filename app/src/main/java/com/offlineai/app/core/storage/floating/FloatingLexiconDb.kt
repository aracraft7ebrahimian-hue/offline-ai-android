package com.offlineai.app.core.storage.floating

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "personal_dictionary")
data class PersonalDictionaryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val spokenForm: String,
    val preferredForm: String,
    val learnedAutomatically: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_shortcuts")
data class VoiceShortcutEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val triggerPhrase: String,
    val expansionText: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface FloatingLexiconDao {
    @Query("SELECT * FROM personal_dictionary ORDER BY createdAtMillis DESC")
    fun observeDictionary(): Flow<List<PersonalDictionaryEntity>>

    @Query("SELECT * FROM personal_dictionary ORDER BY LENGTH(spokenForm) DESC")
    suspend fun getAllDictionaryOnce(): List<PersonalDictionaryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDictionary(entry: PersonalDictionaryEntity): Long

    @Query("DELETE FROM personal_dictionary WHERE id = :id")
    suspend fun deleteDictionaryById(id: Long)

    @Query("SELECT * FROM voice_shortcuts ORDER BY createdAtMillis DESC")
    fun observeShortcuts(): Flow<List<VoiceShortcutEntity>>

    @Query("SELECT * FROM voice_shortcuts ORDER BY LENGTH(triggerPhrase) DESC")
    suspend fun getAllShortcutsOnce(): List<VoiceShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(entry: VoiceShortcutEntity): Long

    @Query("DELETE FROM voice_shortcuts WHERE id = :id")
    suspend fun deleteShortcutById(id: Long)
}

class FloatingLexiconRepository(private val dao: FloatingLexiconDao) {
    fun observeDictionary(): Flow<List<PersonalDictionaryEntity>> = dao.observeDictionary()
    suspend fun getDictionaryMap(): Map<String, String> =
        dao.getAllDictionaryOnce().associate { it.spokenForm to it.preferredForm }

    suspend fun addDictionaryEntry(spoken: String, preferred: String, learned: Boolean = false): Long {
        val s = spoken.trim()
        val p = preferred.trim()
        if (s.isEmpty() || p.isEmpty() || s == p) return -1L
        return dao.insertDictionary(
            PersonalDictionaryEntity(
                spokenForm = s,
                preferredForm = p,
                learnedAutomatically = learned
            )
        )
    }

    suspend fun deleteDictionaryById(id: Long) = dao.deleteDictionaryById(id)

    fun observeShortcuts(): Flow<List<VoiceShortcutEntity>> = dao.observeShortcuts()
    suspend fun getShortcutsMap(): Map<String, String> =
        dao.getAllShortcutsOnce().associate { it.triggerPhrase to it.expansionText }

    suspend fun addShortcut(trigger: String, expansion: String): Long {
        val t = trigger.trim()
        val e = expansion.trim()
        if (t.isEmpty() || e.isEmpty()) return -1L
        return dao.insertShortcut(VoiceShortcutEntity(triggerPhrase = t, expansionText = e))
    }

    suspend fun deleteShortcutById(id: Long) = dao.deleteShortcutById(id)
}
