package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      ApiProfileEntity::class,
      CachedModelEntity::class,
      ConversationEntity::class,
      ChatMessageEntity::class,
      MemoryFactEntity::class,
      GeneratedImageEntity::class,
    ],
  version = 5,
  exportSchema = false,
)
abstract class ZirakDatabase : RoomDatabase() {
  abstract fun apiProfileDao(): ApiProfileDao
  abstract fun cachedModelDao(): CachedModelDao
  abstract fun conversationDao(): ConversationDao
  abstract fun memoryFactDao(): MemoryFactDao
  abstract fun generatedImageDao(): GeneratedImageDao
  abstract fun backupDao(): BackupDao

  companion object {
    @Volatile private var instance: ZirakDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `generated_images` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `originalPrompt` TEXT NOT NULL,
              `enhancedPrompt` TEXT NOT NULL,
              `styleId` TEXT NOT NULL,
              `aspectRatioId` TEXT NOT NULL,
              `providerName` TEXT NOT NULL,
              `modelUsed` TEXT NOT NULL,
              `isFreeTierModel` INTEGER NOT NULL,
              `localFilePath` TEXT NOT NULL,
              `createdAt` INTEGER NOT NULL
            )
            """
              .trimIndent()
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `conversations` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
          db.execSQL(
            "ALTER TABLE `conversations` ADD COLUMN `sessionType` TEXT NOT NULL DEFAULT 'TEXT'"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_conversations_updatedAt` ON `conversations` (`updatedAt`)"
          )
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `attachmentMimeType` TEXT")
          db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `attachmentDisplayName` TEXT")
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `groundingJson` TEXT")
        }
      }

    fun getInstance(context: Context): ZirakDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                ZirakDatabase::class.java,
                "zirak_local.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
              .build()
              .also { instance = it }
        }
    }
  }
}
