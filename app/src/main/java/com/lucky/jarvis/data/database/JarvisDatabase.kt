package com.lucky.jarvis.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CustomCommandEntity::class,
        CommandHistoryEntity::class,
        AppAliasEntity::class,
        OfflineModelEntity::class,
        MemoryItemEntity::class,
        ChatMessageEntity::class,
        AutomationRuleEntity::class,
        ModePresetEntity::class,
        StudySessionEntity::class,
        PairedPcEntity::class,
        SpeakerProfileEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun commandHistoryDao(): CommandHistoryDao
    abstract fun appAliasDao(): AppAliasDao
    abstract fun offlineModelDao(): OfflineModelDao
    abstract fun memoryDao(): MemoryDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun automationRuleDao(): AutomationRuleDao
    abstract fun modePresetDao(): ModePresetDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun pairedPcDao(): PairedPcDao
    abstract fun speakerProfileDao(): SpeakerProfileDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `automation_rules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `triggerType` TEXT NOT NULL,
                        `triggerValue` TEXT NOT NULL,
                        `conditionJson` TEXT NOT NULL,
                        `actionsJson` TEXT NOT NULL,
                        `cooldownMinutes` INTEGER NOT NULL,
                        `quietHoursOnly` INTEGER NOT NULL,
                        `lastTriggeredAtMs` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mode_presets` (
                        `presetKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `targetVolumePercent` INTEGER NOT NULL,
                        `targetBrightnessPercent` INTEGER NOT NULL,
                        `ringerMode` TEXT NOT NULL,
                        `musicPlaylist` TEXT NOT NULL,
                        `actionsJson` TEXT NOT NULL,
                        `previousSnapshotJson` TEXT NOT NULL,
                        `manualOverridesJson` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`presetKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `summaryHinglish` TEXT NOT NULL,
                        `notesJson` TEXT NOT NULL,
                        `vivaJson` TEXT NOT NULL,
                        `quizJson` TEXT NOT NULL,
                        `warningsJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `paired_pcs` (
                        `pcId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `host` TEXT NOT NULL,
                        `port` INTEGER NOT NULL,
                        `sharedSecretHex` TEXT NOT NULL,
                        `allowedFolderLabel` TEXT NOT NULL,
                        `isPaired` INTEGER NOT NULL,
                        `lastConnectedMs` INTEGER NOT NULL,
                        PRIMARY KEY(`pcId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_profiles` (
                        `profileId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `sampleCount` INTEGER NOT NULL,
                        `centroidRms` REAL NOT NULL,
                        `zeroCrossingMean` REAL NOT NULL,
                        `spectralTilt` REAL NOT NULL,
                        `enrolledAt` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
