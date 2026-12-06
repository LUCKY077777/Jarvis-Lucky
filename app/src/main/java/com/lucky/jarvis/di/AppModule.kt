package com.lucky.jarvis.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.lucky.jarvis.data.database.AppAliasDao
import com.lucky.jarvis.data.database.AutomationRuleDao
import com.lucky.jarvis.data.database.ChatMessageDao
import com.lucky.jarvis.data.database.CommandHistoryDao
import com.lucky.jarvis.data.database.CustomCommandDao
import com.lucky.jarvis.data.database.JarvisDatabase
import com.lucky.jarvis.data.database.MemoryDao
import com.lucky.jarvis.data.database.ModePresetDao
import com.lucky.jarvis.data.database.OfflineModelDao
import com.lucky.jarvis.data.database.PairedPcDao
import com.lucky.jarvis.data.database.SpeakerProfileDao
import com.lucky.jarvis.data.database.StudySessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_preferences")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJarvisDatabase(@ApplicationContext context: Context): JarvisDatabase =
        Room.databaseBuilder(context, JarvisDatabase::class.java, "jarvis_local.db")
            .addMigrations(JarvisDatabase.MIGRATION_2_3)
            .build()

    @Provides
    fun provideCustomCommandDao(db: JarvisDatabase): CustomCommandDao = db.customCommandDao()

    @Provides
    fun provideCommandHistoryDao(db: JarvisDatabase): CommandHistoryDao = db.commandHistoryDao()

    @Provides
    fun provideAppAliasDao(db: JarvisDatabase): AppAliasDao = db.appAliasDao()

    @Provides
    fun provideOfflineModelDao(db: JarvisDatabase): OfflineModelDao = db.offlineModelDao()

    @Provides
    fun provideMemoryDao(db: JarvisDatabase): MemoryDao = db.memoryDao()

    @Provides
    fun provideChatMessageDao(db: JarvisDatabase): ChatMessageDao = db.chatMessageDao()

    @Provides
    fun provideAutomationRuleDao(db: JarvisDatabase): AutomationRuleDao = db.automationRuleDao()

    @Provides
    fun provideModePresetDao(db: JarvisDatabase): ModePresetDao = db.modePresetDao()

    @Provides
    fun provideStudySessionDao(db: JarvisDatabase): StudySessionDao = db.studySessionDao()

    @Provides
    fun providePairedPcDao(db: JarvisDatabase): PairedPcDao = db.pairedPcDao()

    @Provides
    fun provideSpeakerProfileDao(db: JarvisDatabase): SpeakerProfileDao = db.speakerProfileDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.jarvisDataStore

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
