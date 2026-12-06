package com.lucky.jarvis.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.lucky.jarvis.domain.model.AssistantPersonality
import com.lucky.jarvis.domain.model.RecognitionLanguageMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class JarvisPreferences(
    val assistantName: String = "Lucky",
    val userName: String = "Lucky",
    val onboardingCompleted: Boolean = false,
    val darkThemeEnabled: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val activeWakeWords: Set<String> = DEFAULT_WAKE_WORDS,
    val wakeWordSensitivity: Float = 0.65f,
    val listeningTimeoutSec: Int = 8,
    val continuousConversationMode: Boolean = false,
    val speechSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val selectedVoiceName: String = "",
    val responseLanguage: String = "en-IN",
    val recognitionLanguageMode: RecognitionLanguageMode = RecognitionLanguageMode.MULTILINGUAL,
    val assistantPersonality: AssistantPersonality = AssistantPersonality.FRIENDLY,
    val whisperModeEnabled: Boolean = false,
    val speakerPersonalizationEnabled: Boolean = false,
    val soundEffectsEnabled: Boolean = true,
    val silentMode: Boolean = false,
    val reducedMotion: Boolean = false,
    val saveCommandHistory: Boolean = true,
    val privateSessionMode: Boolean = false,
    val requireConfirmationForSocialAndMessaging: Boolean = true,
    val excludedPackages: Set<String> = DEFAULT_EXCLUDED_PACKAGES,
    val activeVoskModelId: String = "vosk-model-small-en-in-0.4",
    val activeKwsModelId: String = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M",
    val showNumberOverlayOnWake: Boolean = false,
    val floatingHudEnabled: Boolean = true,
    val uiAutomationEnabled: Boolean = true,
    val webSearchEnabled: Boolean = true,
    val autoMemoriesEnabled: Boolean = true,
    val replySuggestionsEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val morningWeatherEnabled: Boolean = true,
    val morningDropEnabled: Boolean = false,
    val lockScreenPopupEnabled: Boolean = true,
    val memoryWhatsAppEnabled: Boolean = false,
    val memoryRemindersEnabled: Boolean = true,
    val memoryCalendarEnabled: Boolean = false,
    val memoryNotificationsEnabled: Boolean = false,
    val notificationAllowedPackages: Set<String> = emptySet(),
    val hideNotificationsOnLockScreen: Boolean = true,
    val automationMasterEnabled: Boolean = true,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 7,
    val autoScrollSpeedWpm: Int = 180,
    val preferredMusicAppPackage: String = "com.spotify.music",
    val gestureControlEnabled: Boolean = false,
    val gazeControlEnabled: Boolean = false,
    val gestureCooldownMs: Long = 1200L,
    val gazeDwellMs: Long = 900L,
) {
    companion object {
        val DEFAULT_WAKE_WORDS = setOf(
            "hey lucky",
            "lucky",
            "hello lucky",
            "okay lucky",
            "hey jarvis",
            "jarvis",
        )

        internal val LEGACY_JARVIS_WAKE_WORDS = setOf(
            "hey jarvis",
            "jarvis",
            "hello jarvis",
            "okay jarvis",
        )

        val DEFAULT_EXCLUDED_PACKAGES = setOf(
            "com.google.android.apps.walletnfcrel",
            "com.phonepe.app",
            "net.one97.paytm",
            "com.google.android.apps.nbu.paisa.user",
            "com.android.packageinstaller",
        )
    }
}

@Singleton
class JarvisPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val USER_NAME = stringPreferencesKey("user_name")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val ACTIVE_WAKE_WORDS = stringSetPreferencesKey("active_wake_words")
        val WAKE_WORD_SENSITIVITY = floatPreferencesKey("wake_word_sensitivity")
        val LISTENING_TIMEOUT_SEC = intPreferencesKey("listening_timeout_sec")
        val CONTINUOUS_MODE = booleanPreferencesKey("continuous_conversation_mode")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val SELECTED_VOICE = stringPreferencesKey("selected_voice_name")
        val RESPONSE_LANGUAGE = stringPreferencesKey("response_language")
        val RECOGNITION_MODE = stringPreferencesKey("recognition_language_mode")
        val PERSONALITY = stringPreferencesKey("assistant_personality")
        val WHISPER_MODE = booleanPreferencesKey("whisper_mode_enabled")
        val SPEAKER_PERSONALIZATION = booleanPreferencesKey("speaker_personalization_enabled")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects_enabled")
        val SILENT_MODE = booleanPreferencesKey("silent_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SAVE_HISTORY = booleanPreferencesKey("save_command_history")
        val PRIVATE_SESSION = booleanPreferencesKey("private_session_mode")
        val REQUIRE_CONFIRMATION = booleanPreferencesKey("require_confirmation")
        val EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")
        val ACTIVE_VOSK_MODEL = stringPreferencesKey("active_vosk_model_id")
        val ACTIVE_KWS_MODEL = stringPreferencesKey("active_kws_model_id")
        val SHOW_NUMBERS_ON_WAKE = booleanPreferencesKey("show_numbers_on_wake")
        val FLOATING_HUD_ENABLED = booleanPreferencesKey("floating_hud_enabled")
        val UI_AUTOMATION = booleanPreferencesKey("ui_automation_enabled")
        val WEB_SEARCH = booleanPreferencesKey("web_search_enabled")
        val AUTO_MEMORIES = booleanPreferencesKey("auto_memories_enabled")
        val REPLY_SUGGESTIONS = booleanPreferencesKey("reply_suggestions_enabled")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback_enabled")
        val MORNING_WEATHER = booleanPreferencesKey("morning_weather_enabled")
        val MORNING_DROP = booleanPreferencesKey("morning_drop_enabled")
        val LOCK_SCREEN_POPUP = booleanPreferencesKey("lock_screen_popup_enabled")
        val MEM_WHATSAPP = booleanPreferencesKey("memory_whatsapp_enabled")
        val MEM_REMINDERS = booleanPreferencesKey("memory_reminders_enabled")
        val MEM_CALENDAR = booleanPreferencesKey("memory_calendar_enabled")
        val MEM_NOTIFICATIONS = booleanPreferencesKey("memory_notifications_enabled")
        val NOTIF_ALLOWED_PACKAGES = stringSetPreferencesKey("notification_allowed_packages")
        val HIDE_NOTIF_ON_LOCK = booleanPreferencesKey("hide_notifications_on_lock")
        val AUTOMATION_MASTER = booleanPreferencesKey("automation_master_enabled")
        val QUIET_START = intPreferencesKey("quiet_hours_start_hour")
        val QUIET_END = intPreferencesKey("quiet_hours_end_hour")
        val AUTO_SCROLL_WPM = intPreferencesKey("auto_scroll_speed_wpm")
        val MUSIC_APP_PKG = stringPreferencesKey("preferred_music_app_pkg")
        val GESTURE_ENABLED = booleanPreferencesKey("gesture_control_enabled")
        val GAZE_ENABLED = booleanPreferencesKey("gaze_control_enabled")
        val GESTURE_COOLDOWN = longPreferencesKey("gesture_cooldown_ms")
        val GAZE_DWELL = longPreferencesKey("gaze_dwell_ms")
    }

    val preferences: Flow<JarvisPreferences> = dataStore.data.map { prefs ->
        val modeName = prefs[Keys.RECOGNITION_MODE] ?: RecognitionLanguageMode.MULTILINGUAL.name
        val recognitionMode = runCatching { RecognitionLanguageMode.valueOf(modeName) }
            .getOrDefault(RecognitionLanguageMode.MULTILINGUAL)
        val personalityName = prefs[Keys.PERSONALITY] ?: AssistantPersonality.FRIENDLY.name
        val personality = runCatching { AssistantPersonality.valueOf(personalityName) }
            .getOrDefault(AssistantPersonality.FRIENDLY)

        val storedName = prefs[Keys.ASSISTANT_NAME]
        val resolvedName = if (storedName.isNullOrBlank() || storedName.equals("JARVIS", ignoreCase = true)) {
            "Lucky"
        } else {
            storedName
        }
        val storedWakeWords = prefs[Keys.ACTIVE_WAKE_WORDS]
        val resolvedWakeWords = if (storedWakeWords == null || storedWakeWords == JarvisPreferences.LEGACY_JARVIS_WAKE_WORDS) {
            JarvisPreferences.DEFAULT_WAKE_WORDS
        } else {
            storedWakeWords
        }

        JarvisPreferences(
            assistantName = resolvedName,
            userName = prefs[Keys.USER_NAME] ?: "Lucky",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            activeWakeWords = resolvedWakeWords,
            wakeWordSensitivity = prefs[Keys.WAKE_WORD_SENSITIVITY] ?: 0.65f,
            listeningTimeoutSec = prefs[Keys.LISTENING_TIMEOUT_SEC] ?: 8,
            continuousConversationMode = prefs[Keys.CONTINUOUS_MODE] ?: false,
            speechSpeed = prefs[Keys.SPEECH_SPEED] ?: 1.0f,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f,
            selectedVoiceName = prefs[Keys.SELECTED_VOICE] ?: "",
            responseLanguage = prefs[Keys.RESPONSE_LANGUAGE] ?: "en-IN",
            recognitionLanguageMode = recognitionMode,
            assistantPersonality = personality,
            whisperModeEnabled = prefs[Keys.WHISPER_MODE] ?: false,
            speakerPersonalizationEnabled = prefs[Keys.SPEAKER_PERSONALIZATION] ?: false,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: true,
            silentMode = prefs[Keys.SILENT_MODE] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            saveCommandHistory = prefs[Keys.SAVE_HISTORY] ?: true,
            privateSessionMode = prefs[Keys.PRIVATE_SESSION] ?: false,
            requireConfirmationForSocialAndMessaging = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
            excludedPackages = prefs[Keys.EXCLUDED_PACKAGES] ?: JarvisPreferences.DEFAULT_EXCLUDED_PACKAGES,
            activeVoskModelId = prefs[Keys.ACTIVE_VOSK_MODEL] ?: "vosk-model-small-en-in-0.4",
            activeKwsModelId = prefs[Keys.ACTIVE_KWS_MODEL] ?: "sherpa-onnx-kws-zipformer-gigaspeech-3.3M",
            showNumberOverlayOnWake = prefs[Keys.SHOW_NUMBERS_ON_WAKE] ?: false,
            floatingHudEnabled = prefs[Keys.FLOATING_HUD_ENABLED] ?: true,
            uiAutomationEnabled = prefs[Keys.UI_AUTOMATION] ?: true,
            webSearchEnabled = prefs[Keys.WEB_SEARCH] ?: true,
            autoMemoriesEnabled = prefs[Keys.AUTO_MEMORIES] ?: true,
            replySuggestionsEnabled = prefs[Keys.REPLY_SUGGESTIONS] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            morningWeatherEnabled = prefs[Keys.MORNING_WEATHER] ?: true,
            morningDropEnabled = prefs[Keys.MORNING_DROP] ?: false,
            lockScreenPopupEnabled = prefs[Keys.LOCK_SCREEN_POPUP] ?: true,
            memoryWhatsAppEnabled = prefs[Keys.MEM_WHATSAPP] ?: false,
            memoryRemindersEnabled = prefs[Keys.MEM_REMINDERS] ?: true,
            memoryCalendarEnabled = prefs[Keys.MEM_CALENDAR] ?: false,
            memoryNotificationsEnabled = prefs[Keys.MEM_NOTIFICATIONS] ?: false,
            notificationAllowedPackages = prefs[Keys.NOTIF_ALLOWED_PACKAGES] ?: emptySet(),
            hideNotificationsOnLockScreen = prefs[Keys.HIDE_NOTIF_ON_LOCK] ?: true,
            automationMasterEnabled = prefs[Keys.AUTOMATION_MASTER] ?: true,
            quietHoursStartHour = prefs[Keys.QUIET_START] ?: 22,
            quietHoursEndHour = prefs[Keys.QUIET_END] ?: 7,
            autoScrollSpeedWpm = prefs[Keys.AUTO_SCROLL_WPM] ?: 180,
            preferredMusicAppPackage = prefs[Keys.MUSIC_APP_PKG] ?: "com.spotify.music",
            gestureControlEnabled = prefs[Keys.GESTURE_ENABLED] ?: false,
            gazeControlEnabled = prefs[Keys.GAZE_ENABLED] ?: false,
            gestureCooldownMs = prefs[Keys.GESTURE_COOLDOWN] ?: 1200L,
            gazeDwellMs = prefs[Keys.GAZE_DWELL] ?: 900L,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) { dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed } }
    suspend fun setDarkThemeEnabled(enabled: Boolean) { dataStore.edit { it[Keys.DARK_THEME] = enabled } }
    suspend fun setWakeWordEnabled(enabled: Boolean) { dataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled } }
    suspend fun setActiveWakeWords(words: Set<String>) { dataStore.edit { it[Keys.ACTIVE_WAKE_WORDS] = words } }
    suspend fun setWakeWordSensitivity(sensitivity: Float) { dataStore.edit { it[Keys.WAKE_WORD_SENSITIVITY] = sensitivity.coerceIn(0.2f, 0.95f) } }
    suspend fun setListeningTimeoutSec(seconds: Int) { dataStore.edit { it[Keys.LISTENING_TIMEOUT_SEC] = seconds.coerceIn(4, 20) } }
    suspend fun setContinuousConversationMode(enabled: Boolean) { dataStore.edit { it[Keys.CONTINUOUS_MODE] = enabled } }

    suspend fun updateUserProfile(userName: String, assistantName: String) {
        dataStore.edit {
            it[Keys.USER_NAME] = userName.ifBlank { "Lucky" }
            it[Keys.ASSISTANT_NAME] = assistantName.ifBlank { "Lucky" }
        }
    }

    suspend fun updateVoiceSettings(
        assistantName: String,
        userName: String,
        speechSpeed: Float,
        voicePitch: Float,
        selectedVoiceName: String,
        responseLanguage: String,
        recognitionMode: RecognitionLanguageMode,
        soundEffectsEnabled: Boolean,
        silentMode: Boolean,
        personality: AssistantPersonality = AssistantPersonality.FRIENDLY,
        whisperMode: Boolean = false,
        speakerPersonalization: Boolean = false,
    ) {
        dataStore.edit {
            it[Keys.ASSISTANT_NAME] = assistantName.ifBlank { "Lucky" }
            it[Keys.USER_NAME] = userName.ifBlank { "Lucky" }
            it[Keys.SPEECH_SPEED] = speechSpeed.coerceIn(0.5f, 2.0f)
            it[Keys.VOICE_PITCH] = voicePitch.coerceIn(0.5f, 1.8f)
            it[Keys.SELECTED_VOICE] = selectedVoiceName
            it[Keys.RESPONSE_LANGUAGE] = responseLanguage
            it[Keys.RECOGNITION_MODE] = recognitionMode.name
            it[Keys.SOUND_EFFECTS] = soundEffectsEnabled
            it[Keys.SILENT_MODE] = silentMode
            it[Keys.PERSONALITY] = personality.name
            it[Keys.WHISPER_MODE] = whisperMode
            it[Keys.SPEAKER_PERSONALIZATION] = speakerPersonalization
        }
    }

    suspend fun setPersonality(personality: AssistantPersonality) { dataStore.edit { it[Keys.PERSONALITY] = personality.name } }
    suspend fun setWhisperModeEnabled(enabled: Boolean) { dataStore.edit { it[Keys.WHISPER_MODE] = enabled } }
    suspend fun setSpeakerPersonalizationEnabled(enabled: Boolean) { dataStore.edit { it[Keys.SPEAKER_PERSONALIZATION] = enabled } }
    suspend fun setPrivateSessionMode(enabled: Boolean) { dataStore.edit { it[Keys.PRIVATE_SESSION] = enabled } }
    suspend fun setReducedMotion(enabled: Boolean) { dataStore.edit { it[Keys.REDUCED_MOTION] = enabled } }
    suspend fun setSaveHistory(enabled: Boolean) { dataStore.edit { it[Keys.SAVE_HISTORY] = enabled } }
    suspend fun setRequireConfirmation(enabled: Boolean) { dataStore.edit { it[Keys.REQUIRE_CONFIRMATION] = enabled } }

    suspend fun toggleExcludedPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_PACKAGES]?.toMutableSet()
                ?: JarvisPreferences.DEFAULT_EXCLUDED_PACKAGES.toMutableSet()
            if (current.contains(packageName)) current.remove(packageName) else current.add(packageName)
            prefs[Keys.EXCLUDED_PACKAGES] = current
        }
    }

    suspend fun toggleAllowedNotificationPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTIF_ALLOWED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(packageName)) current.remove(packageName) else current.add(packageName)
            prefs[Keys.NOTIF_ALLOWED_PACKAGES] = current
        }
    }

    suspend fun setHideNotificationsOnLockScreen(enabled: Boolean) { dataStore.edit { it[Keys.HIDE_NOTIF_ON_LOCK] = enabled } }
    suspend fun setAutomationMasterEnabled(enabled: Boolean) { dataStore.edit { it[Keys.AUTOMATION_MASTER] = enabled } }
    suspend fun setQuietHours(startHour: Int, endHour: Int) {
        dataStore.edit {
            it[Keys.QUIET_START] = startHour.coerceIn(0, 23)
            it[Keys.QUIET_END] = endHour.coerceIn(0, 23)
        }
    }
    suspend fun setAutoScrollSpeedWpm(wpm: Int) { dataStore.edit { it[Keys.AUTO_SCROLL_WPM] = wpm.coerceIn(80, 420) } }
    suspend fun setPreferredMusicAppPackage(pkg: String) { dataStore.edit { it[Keys.MUSIC_APP_PKG] = pkg } }
    suspend fun setGestureControlEnabled(enabled: Boolean) { dataStore.edit { it[Keys.GESTURE_ENABLED] = enabled } }
    suspend fun setGazeControlEnabled(enabled: Boolean) { dataStore.edit { it[Keys.GAZE_ENABLED] = enabled } }
    suspend fun setGestureCooldownMs(ms: Long) { dataStore.edit { it[Keys.GESTURE_COOLDOWN] = ms.coerceIn(400L, 4000L) } }
    suspend fun setGazeDwellMs(ms: Long) { dataStore.edit { it[Keys.GAZE_DWELL] = ms.coerceIn(400L, 2500L) } }

    suspend fun setActiveVoskModelId(modelId: String) { dataStore.edit { it[Keys.ACTIVE_VOSK_MODEL] = modelId } }
    suspend fun setShowNumberOverlayOnWake(enabled: Boolean) { dataStore.edit { it[Keys.SHOW_NUMBERS_ON_WAKE] = enabled } }
    suspend fun setFloatingHudEnabled(enabled: Boolean) { dataStore.edit { it[Keys.FLOATING_HUD_ENABLED] = enabled } }
    suspend fun setUiAutomationEnabled(enabled: Boolean) { dataStore.edit { it[Keys.UI_AUTOMATION] = enabled } }
    suspend fun setWebSearchEnabled(enabled: Boolean) { dataStore.edit { it[Keys.WEB_SEARCH] = enabled } }
    suspend fun setAutoMemoriesEnabled(enabled: Boolean) { dataStore.edit { it[Keys.AUTO_MEMORIES] = enabled } }
    suspend fun setReplySuggestionsEnabled(enabled: Boolean) { dataStore.edit { it[Keys.REPLY_SUGGESTIONS] = enabled } }
    suspend fun setHapticFeedbackEnabled(enabled: Boolean) { dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled } }
    suspend fun setMorningWeatherEnabled(enabled: Boolean) { dataStore.edit { it[Keys.MORNING_WEATHER] = enabled } }
    suspend fun setMorningDropEnabled(enabled: Boolean) { dataStore.edit { it[Keys.MORNING_DROP] = enabled } }
    suspend fun setLockScreenPopupEnabled(enabled: Boolean) { dataStore.edit { it[Keys.LOCK_SCREEN_POPUP] = enabled } }

    suspend fun setMemorySourceEnabled(source: String, enabled: Boolean) {
        dataStore.edit {
            when (source.uppercase()) {
                "WHATSAPP" -> it[Keys.MEM_WHATSAPP] = enabled
                "REMINDER", "REMINDERS" -> it[Keys.MEM_REMINDERS] = enabled
                "CALENDAR" -> it[Keys.MEM_CALENDAR] = enabled
                "NOTIFICATION", "NOTIFICATIONS" -> it[Keys.MEM_NOTIFICATIONS] = enabled
            }
        }
    }
}
