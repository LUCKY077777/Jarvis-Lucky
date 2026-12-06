package com.lucky.jarvis.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.lucky.jarvis.domain.model.RecognitionLanguageMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class JarvisPreferences(
    val assistantName: String = "JARVIS",
    val userName: String = "Lucky",
    val onboardingCompleted: Boolean = false,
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
    val soundEffectsEnabled: Boolean = true,
    val silentMode: Boolean = false,
    val reducedMotion: Boolean = false,
    val saveCommandHistory: Boolean = true,
    val requireConfirmationForSocialAndMessaging: Boolean = true,
    val excludedPackages: Set<String> = DEFAULT_EXCLUDED_PACKAGES,
    val activeVoskModelId: String = "vosk-model-small-en-in-0.4",
    val activeKwsModelId: String = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M",
    val showNumberOverlayOnWake: Boolean = false,
) {
    companion object {
        val DEFAULT_WAKE_WORDS = setOf(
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
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects_enabled")
        val SILENT_MODE = booleanPreferencesKey("silent_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SAVE_HISTORY = booleanPreferencesKey("save_command_history")
        val REQUIRE_CONFIRMATION = booleanPreferencesKey("require_confirmation")
        val EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")
        val ACTIVE_VOSK_MODEL = stringPreferencesKey("active_vosk_model_id")
        val ACTIVE_KWS_MODEL = stringPreferencesKey("active_kws_model_id")
        val SHOW_NUMBERS_ON_WAKE = booleanPreferencesKey("show_numbers_on_wake")
    }

    val preferences: Flow<JarvisPreferences> = dataStore.data.map { prefs ->
        val modeName = prefs[Keys.RECOGNITION_MODE] ?: RecognitionLanguageMode.MULTILINGUAL.name
        val recognitionMode = runCatching { RecognitionLanguageMode.valueOf(modeName) }
            .getOrDefault(RecognitionLanguageMode.MULTILINGUAL)

        JarvisPreferences(
            assistantName = prefs[Keys.ASSISTANT_NAME] ?: "JARVIS",
            userName = prefs[Keys.USER_NAME] ?: "Lucky",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            activeWakeWords = prefs[Keys.ACTIVE_WAKE_WORDS] ?: JarvisPreferences.DEFAULT_WAKE_WORDS,
            wakeWordSensitivity = prefs[Keys.WAKE_WORD_SENSITIVITY] ?: 0.65f,
            listeningTimeoutSec = prefs[Keys.LISTENING_TIMEOUT_SEC] ?: 8,
            continuousConversationMode = prefs[Keys.CONTINUOUS_MODE] ?: false,
            speechSpeed = prefs[Keys.SPEECH_SPEED] ?: 1.0f,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f,
            selectedVoiceName = prefs[Keys.SELECTED_VOICE] ?: "",
            responseLanguage = prefs[Keys.RESPONSE_LANGUAGE] ?: "en-IN",
            recognitionLanguageMode = recognitionMode,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: true,
            silentMode = prefs[Keys.SILENT_MODE] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            saveCommandHistory = prefs[Keys.SAVE_HISTORY] ?: true,
            requireConfirmationForSocialAndMessaging = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
            excludedPackages = prefs[Keys.EXCLUDED_PACKAGES] ?: JarvisPreferences.DEFAULT_EXCLUDED_PACKAGES,
            activeVoskModelId = prefs[Keys.ACTIVE_VOSK_MODEL] ?: "vosk-model-small-en-in-0.4",
            activeKwsModelId = prefs[Keys.ACTIVE_KWS_MODEL] ?: "sherpa-onnx-kws-zipformer-gigaspeech-3.3M",
            showNumberOverlayOnWake = prefs[Keys.SHOW_NUMBERS_ON_WAKE] ?: false,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setActiveWakeWords(words: Set<String>) {
        dataStore.edit { it[Keys.ACTIVE_WAKE_WORDS] = words }
    }

    suspend fun setWakeWordSensitivity(sensitivity: Float) {
        dataStore.edit { it[Keys.WAKE_WORD_SENSITIVITY] = sensitivity.coerceIn(0.2f, 0.95f) }
    }

    suspend fun setListeningTimeoutSec(seconds: Int) {
        dataStore.edit { it[Keys.LISTENING_TIMEOUT_SEC] = seconds.coerceIn(4, 20) }
    }

    suspend fun setContinuousConversationMode(enabled: Boolean) {
        dataStore.edit { it[Keys.CONTINUOUS_MODE] = enabled }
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
    ) {
        dataStore.edit {
            it[Keys.ASSISTANT_NAME] = assistantName.ifBlank { "JARVIS" }
            it[Keys.USER_NAME] = userName.ifBlank { "User" }
            it[Keys.SPEECH_SPEED] = speechSpeed.coerceIn(0.5f, 2.0f)
            it[Keys.VOICE_PITCH] = voicePitch.coerceIn(0.5f, 1.8f)
            it[Keys.SELECTED_VOICE] = selectedVoiceName
            it[Keys.RESPONSE_LANGUAGE] = responseLanguage
            it[Keys.RECOGNITION_MODE] = recognitionMode.name
            it[Keys.SOUND_EFFECTS] = soundEffectsEnabled
            it[Keys.SILENT_MODE] = silentMode
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setSaveHistory(enabled: Boolean) {
        dataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun setRequireConfirmation(enabled: Boolean) {
        dataStore.edit { it[Keys.REQUIRE_CONFIRMATION] = enabled }
    }

    suspend fun toggleExcludedPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_PACKAGES]?.toMutableSet()
                ?: JarvisPreferences.DEFAULT_EXCLUDED_PACKAGES.toMutableSet()
            if (current.contains(packageName)) current.remove(packageName) else current.add(packageName)
            prefs[Keys.EXCLUDED_PACKAGES] = current
        }
    }

    suspend fun setActiveVoskModelId(modelId: String) {
        dataStore.edit { it[Keys.ACTIVE_VOSK_MODEL] = modelId }
    }

    suspend fun setShowNumberOverlayOnWake(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_NUMBERS_ON_WAKE] = enabled }
    }
}
