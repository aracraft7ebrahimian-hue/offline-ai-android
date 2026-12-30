package com.offlineai.app.core.storage.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.offlineai.app.core.storage.chat.ChatDao
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.core.storage.chat.ChatSessionEntity
import com.offlineai.app.core.storage.floating.FloatingLexiconDao
import com.offlineai.app.core.storage.floating.PersonalDictionaryEntity
import com.offlineai.app.core.storage.floating.VoiceShortcutEntity
import com.offlineai.app.core.storage.search.EmbeddingCacheDao
import com.offlineai.app.core.storage.search.EmbeddingCacheEntity
import com.offlineai.app.core.storage.skin.MinecraftSkinDao
import com.offlineai.app.core.storage.skin.MinecraftSkinEntity

@Database(
    entities = [
        TranscriptionEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        EmbeddingCacheEntity::class,
        MinecraftSkinEntity::class,
        PersonalDictionaryEntity::class,
        VoiceShortcutEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transcriptionDao(): TranscriptionDao
    abstract fun chatDao(): ChatDao
    abstract fun embeddingCacheDao(): EmbeddingCacheDao
    abstract fun minecraftSkinDao(): MinecraftSkinDao
    abstract fun floatingLexiconDao(): FloatingLexiconDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chat_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chat_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` INTEGER NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `isIncomplete` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`sessionId`) REFERENCES `chat_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_chat_messages_sessionId` ON `chat_messages` (`sessionId`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_sessions` ADD COLUMN `mode` TEXT NOT NULL DEFAULT 'OFFLINE'")
                db.execSQL("ALTER TABLE `transcriptions` ADD COLUMN `tagLabel` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transcriptions` ADD COLUMN `summaryText` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `embedding_cache` (
                        `itemKey` TEXT NOT NULL,
                        `contentHash` INTEGER NOT NULL,
                        `vectorBlob` BLOB NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`itemKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `minecraft_skins` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `prompt` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `styleLabelFa` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `personal_dictionary` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `spokenForm` TEXT NOT NULL,
                        `preferredForm` TEXT NOT NULL,
                        `learnedAutomatically` INTEGER NOT NULL DEFAULT 0,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_shortcuts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `triggerPhrase` TEXT NOT NULL,
                        `expansionText` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "offline_ai_local.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
