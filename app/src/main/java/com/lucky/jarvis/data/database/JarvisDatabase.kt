package com.lucky.jarvis.data.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CustomCommandEntity::class,
        CommandHistoryEntity::class,
        AppAliasEntity::class,
        OfflineModelEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun commandHistoryDao(): CommandHistoryDao
    abstract fun appAliasDao(): AppAliasDao
    abstract fun offlineModelDao(): OfflineModelDao
}
