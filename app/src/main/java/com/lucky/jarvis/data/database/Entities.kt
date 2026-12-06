package com.lucky.jarvis.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_commands")
data class CustomCommandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerPhrase: String,
    val description: String,
    val actionsJson: String,
    val isEnabled: Boolean = true,
    val usageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawTranscript: String,
    val normalizedCommand: String,
    val category: String,
    val targetApp: String?,
    val status: String,
    val responseText: String,
    val executionTimeMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "app_aliases")
data class AppAliasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alias: String,
    val packageName: String,
    val appLabel: String,
    val isCustom: Boolean = true,
)

@Entity(tableName = "offline_models")
data class OfflineModelEntity(
    @PrimaryKey val modelId: String,
    val name: String,
    val languageCode: String,
    val engineType: String,
    val sizeMb: Int,
    val downloadUrl: String,
    val archiveType: String,
    val license: String,
    val localPath: String? = null,
    val status: String = "NOT_INSTALLED",
    val progressPercent: Int = 0,
    val description: String = "",
)
