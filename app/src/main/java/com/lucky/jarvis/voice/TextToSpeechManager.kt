package com.lucky.jarvis.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.lucky.jarvis.data.preferences.JarvisPreferences
import com.lucky.jarvis.domain.model.AssistantPersonality
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

object AssistantPersonalityFormatter {
    fun formatResponse(raw: String, prefs: JarvisPreferences): String {
        val text = raw.trim()
        if (text.isBlank()) return text
        return when (prefs.assistantPersonality) {
            AssistantPersonality.CONCISE -> text.substringBefore(". ").let {
                if (it.length >= 16) "$it." else text
            }
            AssistantPersonality.PROFESSIONAL -> text
                .replace("hey,", "Hello,")
                .replace("i'm", "I am")
            AssistantPersonality.FRIENDLY -> text
        }
    }
}

@Singleton
class TextToSpeechManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var tts: TextToSpeech? = null
    private val readyDeferred = CompletableDeferred<Boolean>()
    private val utteranceWaiters = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableOfflineVoices = MutableStateFlow<List<Voice>>(emptyList())
    val availableOfflineVoices: StateFlow<List<Voice>> = _availableOfflineVoices.asStateFlow()

    init {
        initialize()
    }

    private fun initialize() {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = utteranceWaiters.size > 1
                        utteranceId?.let { utteranceWaiters.remove(it)?.complete(Unit) }
                        if (utteranceWaiters.isEmpty()) _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        utteranceId?.let { utteranceWaiters.remove(it)?.complete(Unit) }
                        if (utteranceWaiters.isEmpty()) _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        utteranceId?.let { utteranceWaiters.remove(it)?.complete(Unit) }
                        if (utteranceWaiters.isEmpty()) _isSpeaking.value = false
                    }
                })
                refreshAvailableVoices()
                readyDeferred.complete(true)
            } else {
                readyDeferred.complete(false)
            }
        }
    }

    fun refreshAvailableVoices() {
        val engine = tts ?: return
        val voices = runCatching {
            engine.voices
                ?.filter { !it.isNetworkConnectionRequired }
                ?.sortedWith(compareBy({ it.locale.language }, { it.name }))
                ?: emptyList()
        }.getOrDefault(emptyList())
        _availableOfflineVoices.value = voices
    }

    suspend fun speakAndAwait(text: String, prefs: JarvisPreferences) {
        if (prefs.silentMode || text.isBlank()) return
        val ready = withTimeoutOrNull(2500L) { readyDeferred.await() } ?: false
        if (!ready) return

        val shaped = AssistantPersonalityFormatter.formatResponse(text, prefs)
        val engine = tts ?: return
        val utteranceId = UUID.randomUUID().toString()
        val waiter = CompletableDeferred<Unit>()
        utteranceWaiters[utteranceId] = waiter

        withContext(Dispatchers.Main) {
            applyVoiceConfig(engine, prefs)
            _isSpeaking.value = true
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                if (prefs.whisperModeEnabled) {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.25f)
                }
            }
            val result = engine.speak(shaped, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            if (result == TextToSpeech.ERROR) {
                utteranceWaiters.remove(utteranceId)
                _isSpeaking.value = false
                waiter.complete(Unit)
            }
        }

        withTimeoutOrNull(12_000L) { waiter.await() }
        utteranceWaiters.remove(utteranceId)
        if (utteranceWaiters.isEmpty()) _isSpeaking.value = false
    }

    fun speakAsync(text: String, prefs: JarvisPreferences) {
        if (prefs.silentMode || text.isBlank()) return
        val engine = tts ?: return
        if (!readyDeferred.isCompleted) return
        val shaped = AssistantPersonalityFormatter.formatResponse(text, prefs)
        applyVoiceConfig(engine, prefs)
        val utteranceId = UUID.randomUUID().toString()
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            if (prefs.whisperModeEnabled) {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.25f)
            }
        }
        _isSpeaking.value = true
        engine.speak(shaped, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        utteranceWaiters.values.forEach { it.complete(Unit) }
        utteranceWaiters.clear()
        _isSpeaking.value = false
    }

    private fun applyVoiceConfig(engine: TextToSpeech, prefs: JarvisPreferences) {
        val locale = Locale.forLanguageTag(prefs.responseLanguage)
        engine.language = locale
        val speed = if (prefs.whisperModeEnabled) (prefs.speechSpeed * 0.90f).coerceIn(0.6f, 1.5f)
        else prefs.speechSpeed.coerceIn(0.5f, 2.0f)
        val pitch = if (prefs.whisperModeEnabled) (prefs.voicePitch * 0.88f).coerceIn(0.6f, 1.4f)
        else prefs.voicePitch.coerceIn(0.5f, 1.8f)

        engine.setSpeechRate(speed)
        engine.setPitch(pitch)

        if (prefs.selectedVoiceName.isNotBlank()) {
            val matched = _availableOfflineVoices.value.firstOrNull { it.name == prefs.selectedVoiceName }
            if (matched != null) {
                engine.voice = matched
            }
        }
    }
}
