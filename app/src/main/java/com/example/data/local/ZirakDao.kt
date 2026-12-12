package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ApiProfileDao {
  @Query("SELECT * FROM api_profiles ORDER BY isDefault DESC, createdAt ASC")
  fun observeProfiles(): Flow<List<ApiProfileEntity>>

  @Query("SELECT * FROM api_profiles ORDER BY isDefault DESC, createdAt ASC")
  suspend fun getProfilesOnce(): List<ApiProfileEntity>

  @Query("SELECT * FROM api_profiles WHERE id = :id LIMIT 1")
  suspend fun getProfileById(id: Long): ApiProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertProfile(profile: ApiProfileEntity): Long

  @Update suspend fun updateProfile(profile: ApiProfileEntity)

  @Query("UPDATE api_profiles SET isDefault = 0")
  suspend fun clearDefaultFlags()

  @Query("UPDATE api_profiles SET isDefault = 1 WHERE id = :id")
  suspend fun markDefault(id: Long)

  @Transaction
  suspend fun setDefaultProfile(id: Long) {
    clearDefaultFlags()
    markDefault(id)
  }

  @Query("UPDATE api_profiles SET selectedModelId = :modelId WHERE id = :profileId")
  suspend fun updateSelectedModel(profileId: Long, modelId: String)

  @Query("DELETE FROM api_profiles WHERE id = :id")
  suspend fun deleteProfileById(id: Long)
}

@Dao
interface CachedModelDao {
  @Query("SELECT * FROM cached_models WHERE profileId = :profileId ORDER BY isFree DESC, displayName ASC")
  fun observeModelsForProfile(profileId: Long): Flow<List<CachedModelEntity>>

  @Query("SELECT * FROM cached_models WHERE profileId = :profileId ORDER BY isFree DESC, displayName ASC")
  suspend fun getModelsForProfileOnce(profileId: Long): List<CachedModelEntity>

  @Query("DELETE FROM cached_models WHERE profileId = :profileId")
  suspend fun deleteModelsForProfile(profileId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertModels(models: List<CachedModelEntity>)

  @Transaction
  suspend fun replaceModelsForProfile(profileId: Long, models: List<CachedModelEntity>) {
    deleteModelsForProfile(profileId)
    if (models.isNotEmpty()) insertModels(models)
  }
}

@Dao
interface ConversationDao {
  @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
  fun observeConversations(): Flow<List<ConversationEntity>>

  @Query(
    """
    SELECT
      c.id,
      c.title,
      c.profileId,
      c.modelId,
      c.isPinned,
      c.sessionType,
      c.createdAt,
      c.updatedAt,
      (SELECT COUNT(*) FROM chat_messages m WHERE m.conversationId = c.id) AS messageCount,
      COALESCE(
        (SELECT m.content FROM chat_messages m WHERE m.conversationId = c.id ORDER BY m.timestamp DESC, m.id DESC LIMIT 1),
        ''
      ) AS lastMessagePreview,
      COALESCE(
        (SELECT m.role FROM chat_messages m WHERE m.conversationId = c.id ORDER BY m.timestamp DESC, m.id DESC LIMIT 1),
        ''
      ) AS lastMessageRole
    FROM conversations c
    WHERE (:searchQuery = ''
      OR c.title LIKE '%' || :searchQuery || '%'
      OR c.modelId LIKE '%' || :searchQuery || '%'
      OR EXISTS (
        SELECT 1 FROM chat_messages m
        WHERE m.conversationId = c.id AND m.content LIKE '%' || :searchQuery || '%'
      ))
    ORDER BY c.isPinned DESC, c.updatedAt DESC
    """
  )
  fun observeConversationSummaries(searchQuery: String = ""): Flow<List<ConversationSessionSummary>>

  @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
  suspend fun getAllConversationsOnce(): List<ConversationEntity>

  @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
  suspend fun getConversationById(id: Long): ConversationEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConversation(conversation: ConversationEntity): Long

  @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateConversationMeta(id: Long, title: String, updatedAt: Long)

  @Query("UPDATE conversations SET title = :title WHERE id = :id")
  suspend fun renameConversation(id: Long, title: String)

  @Query("UPDATE conversations SET isPinned = :isPinned WHERE id = :id")
  suspend fun updateConversationPinned(id: Long, isPinned: Boolean)

  @Query("UPDATE conversations SET modelId = :modelId, profileId = :profileId, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateConversationModel(id: Long, profileId: Long?, modelId: String, updatedAt: Long)

  @Query("DELETE FROM conversations WHERE id = :id")
  suspend fun deleteConversationById(id: Long)

  @Query("DELETE FROM conversations")
  suspend fun deleteAllConversations()

  @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
  fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
  suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity>

  @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
  suspend fun getAllMessagesOnce(): List<ChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessage(message: ChatMessageEntity): Long
}

@Dao
interface MemoryFactDao {
  @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC")
  fun observeAllFacts(): Flow<List<MemoryFactEntity>>

  @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC")
  suspend fun getAllFactsOnce(): List<MemoryFactEntity>

  @Query("SELECT * FROM memory_facts WHERE isEnabled = 1 ORDER BY updatedAt DESC")
  suspend fun getEnabledFactsOnce(): List<MemoryFactEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertFact(fact: MemoryFactEntity): Long

  @Update suspend fun updateFact(fact: MemoryFactEntity)

  @Query("DELETE FROM memory_facts WHERE id = :id")
  suspend fun deleteFactById(id: Long)
}

@Dao
interface GeneratedImageDao {
  @Query("SELECT * FROM generated_images ORDER BY createdAt DESC")
  fun observeGeneratedImages(): Flow<List<GeneratedImageEntity>>

  @Query("SELECT * FROM generated_images WHERE id = :id LIMIT 1")
  suspend fun getGeneratedImageById(id: Long): GeneratedImageEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertGeneratedImage(image: GeneratedImageEntity): Long

  @Query("DELETE FROM generated_images WHERE id = :id")
  suspend fun deleteGeneratedImageById(id: Long)
}

@Dao
interface BackupDao {
  @Query("DELETE FROM chat_messages")
  suspend fun deleteAllMessages()

  @Query("DELETE FROM conversations")
  suspend fun deleteAllConversations()

  @Query("DELETE FROM memory_facts")
  suspend fun deleteAllMemoryFacts()

  @Query("SELECT * FROM conversations ORDER BY createdAt ASC")
  suspend fun getAllConversationsForBackup(): List<ConversationEntity>

  @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
  suspend fun getAllMessagesForBackup(): List<ChatMessageEntity>

  @Query("SELECT * FROM memory_facts ORDER BY createdAt ASC")
  suspend fun getAllMemoryFactsForBackup(): List<MemoryFactEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConversation(conversation: ConversationEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessages(messages: List<ChatMessageEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMemoryFacts(facts: List<MemoryFactEntity>)

  @Transaction
  suspend fun restoreSnapshot(
    replaceExisting: Boolean,
    conversationsWithMessages: List<Pair<ConversationEntity, List<ChatMessageEntity>>>,
    memoryFacts: List<MemoryFactEntity>,
  ): Triple<Int, Int, Int> {
    if (replaceExisting) {
      deleteAllMessages()
      deleteAllConversations()
      deleteAllMemoryFacts()
    }

    val existingFacts =
      if (replaceExisting) emptySet()
      else getAllMemoryFactsForBackup().map { it.content.trim() }.toSet()

    val existingConversationSignatures =
      if (replaceExisting) emptySet()
      else getAllConversationsForBackup().map { "${it.title.trim()}|${it.createdAt}" }.toSet()

    var insertedConvs = 0
    var insertedMsgs = 0

    for ((conv, msgs) in conversationsWithMessages) {
      val sig = "${conv.title.trim()}|${conv.createdAt}"
      if (!replaceExisting && sig in existingConversationSignatures) {
        continue
      }
      val newConvId = insertConversation(conv.copy(id = 0L, profileId = null))
      insertedConvs++
      if (msgs.isNotEmpty()) {
        val normalizedMsgs = msgs.map { it.copy(id = 0L, conversationId = newConvId) }
        insertMessages(normalizedMsgs)
        insertedMsgs += normalizedMsgs.size
      }
    }

    val factsToInsert =
      memoryFacts
        .filter { fact ->
          fact.content.isNotBlank() &&
            (replaceExisting || fact.content.trim() !in existingFacts)
        }
        .map { it.copy(id = 0L) }

    if (factsToInsert.isNotEmpty()) {
      insertMemoryFacts(factsToInsert)
    }

    return Triple(insertedConvs, insertedMsgs, factsToInsert.size)
  }
}
