package com.lucky.jarvis.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.lucky.jarvis.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.vosk.Recognizer
import javax.inject.Inject
import javax.inject.Singleton

data class SpeechRecognitionResult(
    val text: String,
    val confidence: Float,
    val usedOfflineModel: Boolean,
    val errorMessage: String? = null,
)

@Singleton
class SpeechRecognitionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioRecorder: JarvisAudioRecorder,
    private val wakeWordDetector: WakeWordDetector,
    private val ttsManager: TextToSpeechManager,
) {
    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _isListeningForCommand = MutableStateFlow(false)
    val isListeningForCommand: StateFlow<Boolean> = _isListeningForCommand.asStateFlow()

    @Volatile
    private var activeSpeechRecognizer: SpeechRecognizer? = null

    @Volatile
    private var cancelRequested = false

    suspend fun captureSingleCommand(prefs: JarvisPreferences): SpeechRecognitionResult {
        cancelRequested = false
        _partialTranscript.value = ""
        _isListeningForCommand.value = true

        // Wait briefly if TTS is still finishing so JARVIS doesn't capture its own voice
        var waitCycles = 0
        while (ttsManager.isSpeaking.value && waitCycles < 20) {
            delay(100)
            waitCycles++
        }

        // Release any active wake-word recorder before opening command capture
        audioRecorder.releaseActiveRecorder()

        return try {
            val voskModel = wakeWordDetector.getInstalledVoskModelSync()
            if (voskModel != null) {
                captureWithVosk(voskModel, prefs.listeningTimeoutSec)
            } else {
                captureWithAndroidSpeechRecognizer(prefs)
            }
        } finally {
            _isListeningForCommand.value = false
        }
    }

    fun cancelCapture() {
        cancelRequested = true
        _isListeningForCommand.value = false
        audioRecorder.releaseActiveRecorder()
        val sr = activeSpeechRecognizer
        activeSpeechRecognizer = null
        if (sr != null) {
            CoroutineScope(Dispatchers.Main).launch {
                runCatching {
                    sr.cancel()
                    sr.destroy()
                }
            }
        }
    }

    private suspend fun captureWithVosk(
        model: org.vosk.Model,
        timeoutSec: Int,
    ): SpeechRecognitionResult {
        val recognizer = runCatching {
            Recognizer(model, JarvisAudioRecorder.SAMPLE_RATE_HZ.toFloat())
        }.getOrNull() ?: return SpeechRecognitionResult("", 0f, true, "Unable to initialize Vosk recognizer")

        var finalTranscript = ""
        var speechDetected = false
        var lastVoiceActivityMs = System.currentTimeMillis()
        val startMs = System.currentTimeMillis()
        val timeoutMs = timeoutSec * 1000L

        val captureJob = CoroutineScope(Dispatchers.IO).launch {
            audioRecorder.streamPcmAudio(
                shouldPauseCapture = { cancelRequested || ttsManager.isSpeaking.value },
            ) { buffer, readCount, rmsNorm ->
                val now = System.currentTimeMillis()
                if (rmsNorm > 0.08f) {
                    speechDetected = true
                    lastVoiceActivityMs = now
                }

                val isFinal = recognizer.acceptWaveForm(buffer, readCount)
                if (isFinal) {
                    val text = extractField(recognizer.result, "text")
                    if (text.isNotBlank()) {
                        finalTranscript = if (finalTranscript.isBlank()) text else "$finalTranscript $text"
                        _partialTranscript.value = finalTranscript
                    }
                } else {
                    val partial = extractField(recognizer.partialResult, "partial")
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = if (finalTranscript.isBlank()) partial else "$finalTranscript $partial"
                    }
                }

                // Endpoint after 1.6s of post-speech silence, or overall timeout
                val silenceAfterSpeech = speechDetected && (now - lastVoiceActivityMs > 1600L)
                val timedOut = (now - startMs) > timeoutMs
                if (silenceAfterSpeech || timedOut || cancelRequested) {
                    audioRecorder.releaseActiveRecorder()
                }
            }
        }

        captureJob.join()
        val tail = extractField(recognizer.finalResult, "text")
        if (tail.isNotBlank()) {
            finalTranscript = if (finalTranscript.isBlank()) tail else "$finalTranscript $tail"
        }
        runCatching { recognizer.close() }

        val cleaned = finalTranscript.trim()
        return if (cleaned.isNotEmpty()) {
            SpeechRecognitionResult(cleaned, 0.90f, usedOfflineModel = true)
        } else {
            SpeechRecognitionResult("", 0f, usedOfflineModel = true, errorMessage = "No speech detected")
        }
    }

    private suspend fun captureWithAndroidSpeechRecognizer(prefs: JarvisPreferences): SpeechRecognitionResult {
        val deferred = CompletableDeferred<SpeechRecognitionResult>()

        withContext(Dispatchers.Main) {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                deferred.complete(
                    SpeechRecognitionResult(
                        text = "",
                        confidence = 0f,
                        usedOfflineModel = false,
                        errorMessage = "Speech recognition service unavailable. Download an offline Vosk model in Offline Model Setup or type a command.",
                    )
                )
                return@withContext
            }

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            activeSpeechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone unavailable."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        else -> "Voice recognition interrupted (code $error)."
                    }
                    runCatching { recognizer.destroy() }
                    activeSpeechRecognizer = null
                    if (!deferred.isCompleted) {
                        deferred.complete(SpeechRecognitionResult("", 0f, false, msg))
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                    val best = matches.firstOrNull().orEmpty().trim()
                    val conf = scores?.firstOrNull()?.takeIf { it >= 0f } ?: if (best.isNotEmpty()) 0.85f else 0f
                    _partialTranscript.value = best
                    runCatching { recognizer.destroy() }
                    activeSpeechRecognizer = null
                    if (!deferred.isCompleted) {
                        deferred.complete(SpeechRecognitionResult(best, conf, false))
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) _partialTranscript.value = partial
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.recognitionLanguageMode.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer.startListening(intent)
        }

        return withTimeoutOrNull((prefs.listeningTimeoutSec + 2) * 1000L) {
            deferred.await()
        } ?: run {
            cancelCapture()
            SpeechRecognitionResult("", 0f, false, "Listening timed out.")
        }
    }

    private fun extractField(json: String, key: String): String {
        val regex = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"")
        return regex.find(json)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }
}
