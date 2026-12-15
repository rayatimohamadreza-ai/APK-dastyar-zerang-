package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "api_profiles")
data class ApiProfileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val providerId: String,
  val encryptedApiKey: String,
  val maskedApiKey: String,
  val baseUrl: String,
  val selectedModelId: String,
  val isDefault: Boolean,
  val autoFallbackEnabled: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "cached_models",
  foreignKeys =
    [
      ForeignKey(
        entity = ApiProfileEntity::class,
        parentColumns = ["id"],
        childColumns = ["profileId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("profileId")],
)
data class CachedModelEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val profileId: Long,
  val modelId: String,
  val displayName: String,
  val categoryId: String,
  val isFree: Boolean,
  val quotaNote: String,
  val supportsVision: Boolean,
  val contextLength: Int,
)

@Entity(
  tableName = "conversations",
  indices = [Index("updatedAt")],
)
data class ConversationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val profileId: Long?,
  val modelId: String,
  val isPinned: Boolean = false,
  val sessionType: String = "TEXT", // "TEXT", "VOICE", or "LIVE"
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

data class ConversationSessionSummary(
  val id: Long,
  val title: String,
  val profileId: Long?,
  val modelId: String,
  val isPinned: Boolean,
  val sessionType: String,
  val createdAt: Long,
  val updatedAt: Long,
  val messageCount: Int,
  val lastMessagePreview: String,
  val lastMessageRole: String,
)

@Entity(
  tableName = "chat_messages",
  foreignKeys =
    [
      ForeignKey(
        entity = ConversationEntity::class,
        parentColumns = ["id"],
        childColumns = ["conversationId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("conversationId")],
)
data class ChatMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val conversationId: Long,
  val role: String, // "USER" or "ASSISTANT"
  val content: String,
  val imageUri: String? = null,
  val attachmentMimeType: String? = null,
  val attachmentDisplayName: String? = null,
  val modelUsed: String = "",
  val isError: Boolean = false,
  val groundingJson: String? = null,
  val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val content: String,
  val category: String = "ترجیح کاربر",
  val isEnabled: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "generated_images")
data class GeneratedImageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val originalPrompt: String,
  val enhancedPrompt: String,
  val styleId: String,
  val aspectRatioId: String,
  val providerName: String,
  val modelUsed: String,
  val isFreeTierModel: Boolean,
  val localFilePath: String,
  val createdAt: Long = System.currentTimeMillis(),
)
