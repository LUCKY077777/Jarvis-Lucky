package com.lucky.jarvis.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomCommandDao {
    @Query("SELECT * FROM custom_commands ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CustomCommandEntity>>

    @Query("SELECT * FROM custom_commands WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<CustomCommandEntity>

    @Query("SELECT COUNT(*) FROM custom_commands")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CustomCommandEntity): Long

    @Update
    suspend fun update(entity: CustomCommandEntity)

    @Query("DELETE FROM custom_commands WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE custom_commands SET usageCount = usageCount + 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun incrementUsage(id: Long, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface CommandHistoryDao {
    @Query("SELECT * FROM command_history ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<CommandHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CommandHistoryEntity): Long

    @Query("DELETE FROM command_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM command_history")
    suspend fun clearAll()
}

@Dao
interface AppAliasDao {
    @Query("SELECT * FROM app_aliases ORDER BY alias ASC")
    fun observeAll(): Flow<List<AppAliasEntity>>

    @Query("SELECT * FROM app_aliases")
    suspend fun getAllOnce(): List<AppAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AppAliasEntity): Long

    @Query("DELETE FROM app_aliases WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface OfflineModelDao {
    @Query("SELECT * FROM offline_models ORDER BY engineType DESC, sizeMb ASC")
    fun observeAll(): Flow<List<OfflineModelEntity>>

    @Query("SELECT * FROM offline_models WHERE modelId = :modelId LIMIT 1")
    suspend fun getById(modelId: String): OfflineModelEntity?

    @Query("SELECT * FROM offline_models WHERE status = 'INSTALLED'")
    suspend fun getInstalledOnce(): List<OfflineModelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(models: List<OfflineModelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(model: OfflineModelEntity)

    @Query("UPDATE offline_models SET status = :status, progressPercent = :progress, localPath = :localPath WHERE modelId = :modelId")
    suspend fun updateStatus(modelId: String, status: String, progress: Int, localPath: String?)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<MemoryItemEntity>>

    @Query("SELECT * FROM memories ORDER BY isPinned DESC, createdAt DESC")
    suspend fun getAllOnce(): List<MemoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MemoryItemEntity): Long

    @Update
    suspend fun update(item: MemoryItemEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memories WHERE source = :source")
    suspend fun deleteBySource(source: String)

    @Query("DELETE FROM memories")
    suspend fun clearAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC LIMIT 200")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface AutomationRuleDao {
    @Query("SELECT * FROM automation_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AutomationRuleEntity>>

    @Query("SELECT * FROM automation_rules WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<AutomationRuleEntity>

    @Query("SELECT COUNT(*) FROM automation_rules")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: AutomationRuleEntity): Long

    @Update
    suspend fun update(rule: AutomationRuleEntity)

    @Query("UPDATE automation_rules SET lastTriggeredAtMs = :triggeredAt WHERE id = :id")
    suspend fun markTriggered(id: Long, triggeredAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM automation_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ModePresetDao {
    @Query("SELECT * FROM mode_presets ORDER BY presetKey ASC")
    fun observeAll(): Flow<List<ModePresetEntity>>

    @Query("SELECT * FROM mode_presets")
    suspend fun getAllOnce(): List<ModePresetEntity>

    @Query("SELECT * FROM mode_presets WHERE presetKey = :key LIMIT 1")
    suspend fun getByKey(key: String): ModePresetEntity?

    @Query("SELECT COUNT(*) FROM mode_presets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(presets: List<ModePresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: ModePresetEntity)
}

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY createdAt DESC LIMIT 50")
    fun observeAll(): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: StudySessionEntity): Long

    @Query("DELETE FROM study_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PairedPcDao {
    @Query("SELECT * FROM paired_pcs ORDER BY lastConnectedMs DESC")
    fun observeAll(): Flow<List<PairedPcEntity>>

    @Query("SELECT * FROM paired_pcs WHERE isPaired = 1 LIMIT 1")
    suspend fun getActivePc(): PairedPcEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pc: PairedPcEntity)

    @Query("DELETE FROM paired_pcs WHERE pcId = :pcId")
    suspend fun deleteById(pcId: String)
}

@Dao
interface SpeakerProfileDao {
    @Query("SELECT * FROM voice_profiles ORDER BY enrolledAt DESC")
    fun observeAll(): Flow<List<SpeakerProfileEntity>>

    @Query("SELECT * FROM voice_profiles LIMIT 1")
    suspend fun getPrimaryProfile(): SpeakerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: SpeakerProfileEntity)

    @Query("DELETE FROM voice_profiles")
    suspend fun clearAll()
}
