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

@Entity(tableName = "memories")
data class MemoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val source: String = "USER", // USER, AUTO, REMINDER, CALENDAR, NOTIFICATION, WHATSAPP, TIMETABLE
    val category: String = "MEMORY", // MEMORY, PLAN, TIMETABLE, PREFERENCE
    val isPinned: Boolean = false,
    val dueTimeLabel: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isFromUser: Boolean,
    val text: String,
    val actionSummary: String? = null,
    val status: String = "DONE",
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerType: String, // TIME, HEADPHONES_CONNECTED, CHARGING_STARTED, LOW_BATTERY, TIMETABLE
    val triggerValue: String = "",
    val conditionJson: String = "",
    val actionsJson: String = "[]",
    val cooldownMinutes: Int = 15,
    val quietHoursOnly: Boolean = false,
    val lastTriggeredAtMs: Long = 0L,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "mode_presets")
data class ModePresetEntity(
    @PrimaryKey val presetKey: String, // study, good_night, good_morning, gaming, travel
    val title: String,
    val description: String,
    val targetVolumePercent: Int = 50,
    val targetBrightnessPercent: Int = 60,
    val ringerMode: String = "normal", // normal, vibrate, silent
    val musicPlaylist: String = "",
    val actionsJson: String = "[]",
    val previousSnapshotJson: String = "",
    val manualOverridesJson: String = "",
    val isActive: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sourceType: String, // PDF, TEXT, IMAGE
    val pageCount: Int = 1,
    val summaryHinglish: String,
    val notesJson: String = "[]",
    val vivaJson: String = "[]",
    val quizJson: String = "[]",
    val warningsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "paired_pcs")
data class PairedPcEntity(
    @PrimaryKey val pcId: String,
    val displayName: String,
    val host: String,
    val port: Int = 8765,
    val sharedSecretHex: String,
    val allowedFolderLabel: String = "Documents",
    val isPaired: Boolean = true,
    val lastConnectedMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "voice_profiles")
data class SpeakerProfileEntity(
    @PrimaryKey val profileId: String,
    val displayName: String,
    val sampleCount: Int = 0,
    val centroidRms: Float = 0f,
    val zeroCrossingMean: Float = 0f,
    val spectralTilt: Float = 0f,
    val enrolledAt: Long = System.currentTimeMillis(),
)
