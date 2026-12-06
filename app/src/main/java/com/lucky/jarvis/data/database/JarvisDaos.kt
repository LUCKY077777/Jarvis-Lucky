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
