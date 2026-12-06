package com.lucky.jarvis.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.lucky.jarvis.data.repository.JarvisRepository
import com.lucky.jarvis.domain.model.WakeWordEngineType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline Wake Word Detector supporting:
 * 1) Sherpa-ONNX Zipformer KeywordSpotter (when Sherpa-ONNX AAR & KWS model are installed)
 * 2) Vosk Grammar-Constrained Keyword Spotter (built-in via com.alphacephei:vosk-android)
 * 3) On-Device Hybrid Fallback: Continuous Android SpeechRecognizer (EXTRA_PREFER_OFFLINE)
 *    wake-word listener so 'Hey Jarvis' works immediately even before downloading a Vosk pack.
 */
@Singleton
class WakeWordDetector @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: JarvisRepository,
    private val audioRecorder: JarvisAudioRecorder,
    private val ttsManager: TextToSpeechManager,
) {
    companion object {
        private const val TAG = "JarvisWakeWord"
        private const val WAKE_COOLDOWN_MS = 2200L
    }

    private val _activeEngine = MutableStateFlow(WakeWordEngineType.ON_DEVICE_HYBRID)
    val activeEngine: StateFlow<WakeWordEngineType> = _activeEngine.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _noiseFloor = MutableStateFlow(0.05f)
    val noiseFloor: StateFlow<Float> = _noiseFloor.asStateFlow()

    private var voskModel: Model? = null
    private var voskModelPath: String? = null
    private var sherpaSpotter: Any? = null
    private var sherpaStream: Any? = null
    private var lastTriggerTimeMs = 0L

    @Volatile
    private var paused = false

    @Volatile
    private var stoppedDeliberately = false

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
    }

    fun setStoppedDeliberately(stopped: Boolean) {
        stoppedDeliberately = stopped
        if (stopped) {
            audioRecorder.releaseActiveRecorder()
        }
    }

    suspend fun prepareEngine(activeVoskModelId: String) = withContext(Dispatchers.IO) {
        val installed = repository.getInstalledModelsOnce()

        // 1. Check Sherpa-ONNX KWS first if AAR + KWS model exist
        val kwsModel = installed.firstOrNull { it.engineType == "SHERPA_KWS" && !it.localPath.isNullOrBlank() }
        if (kwsModel != null && tryInitSherpaKws(File(kwsModel.localPath!!))) {
            _activeEngine.value = WakeWordEngineType.SHERPA_ONNX_KWS
            _statusMessage.value = "Sherpa-ONNX Zipformer KWS active"
            return@withContext
        }

        // 2. Load installed Vosk model for grammar-constrained offline wake-word spotting
        val preferredVosk = installed.firstOrNull { it.modelId == activeVoskModelId && !it.localPath.isNullOrBlank() }
            ?: installed.firstOrNull { it.engineType == "VOSK" && !it.localPath.isNullOrBlank() }

        if (preferredVosk != null) {
            val path = preferredVosk.localPath!!
            if (voskModelPath != path || voskModel == null) {
                runCatching {
                    voskModel?.close()
                    voskModel = Model(path)
                    voskModelPath = path
                }.onFailure {
                    Log.e(TAG, "Failed loading Vosk model at $path", it)
                    voskModel = null
                    voskModelPath = null
                }
            }
            if (voskModel != null) {
                _activeEngine.value = WakeWordEngineType.VOSK_OFFLINE_KWS
                _statusMessage.value = "Offline Vosk KWS active (${preferredVosk.name})"
                return@withContext
            }
        }

        _activeEngine.value = WakeWordEngineType.ON_DEVICE_HYBRID
        val sysAvailable = withContext(Dispatchers.Main) { SpeechRecognizer.isRecognitionAvailable(context) }
        _statusMessage.value = if (sysAvailable) {
            "On-Device System Wake Listener active (Download Vosk pack for 100% standalone offline KWS)"
        } else {
            "Download an offline Vosk model in Offline Speech Models to enable 'Hey Lucky'"
        }
    }

    suspend fun listenForWakeWord(
        wakeWords: Set<String>,
        sensitivity: Float,
        onWakeWordDetected: suspend (matchedPhrase: String) -> Unit,
    ) {
        if (stoppedDeliberately) return
        val normalizedTargets = wakeWords.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        if (normalizedTargets.isEmpty()) return

        // If neither Sherpa-ONNX nor Vosk model is installed, use System SpeechRecognizer wake loop
        if (sherpaSpotter == null && voskModel == null) {
            listenViaSystemSpeechFallback(normalizedTargets, onWakeWordDetected)
            return
        }

        // Build Vosk grammar restricting decoder strictly to wake phrases + [unk]
        val grammarWords = (normalizedTargets + listOf("lucky", "[unk]")).distinct()
        val grammarJson = grammarWords.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }

        val voskRecognizer: Recognizer? = voskModel?.let { model ->
            runCatching { Recognizer(model, JarvisAudioRecorder.SAMPLE_RATE_HZ.toFloat(), grammarJson) }.getOrNull()
        }

        var adaptiveNoise = 0.04f
        var activeSpeechFrames = 0

        try {
            audioRecorder.streamPcmAudio(
                shouldPauseCapture = { paused || stoppedDeliberately || ttsManager.isSpeaking.value },
            ) { buffer, readCount, rmsNorm ->
                if (stoppedDeliberately) {
                    audioRecorder.releaseActiveRecorder()
                    return@streamPcmAudio
                }
                adaptiveNoise = (adaptiveNoise * 0.97f) + (rmsNorm * 0.03f)
                _noiseFloor.value = adaptiveNoise

                val now = System.currentTimeMillis()
                if (now - lastTriggerTimeMs < WAKE_COOLDOWN_MS) return@streamPcmAudio

                val speechGate = (adaptiveNoise + (1f - sensitivity) * 0.16f).coerceIn(0.03f, 0.45f)
                if (rmsNorm < speechGate) {
                    activeSpeechFrames = (activeSpeechFrames - 1).coerceAtLeast(0)
                } else {
                    activeSpeechFrames++
                }

                // 1) Sherpa-ONNX KWS streaming path
                if (sherpaSpotter != null && sherpaStream != null) {
                    val detected = feedSherpaKws(buffer, readCount)
                    if (detected != null && matchesWakeWord(detected, normalizedTargets)) {
                        lastTriggerTimeMs = now
                        onWakeWordDetected(detected)
                        return@streamPcmAudio
                    }
                }

                // 2) Vosk Grammar-Constrained KWS path
                val rec = voskRecognizer
                if (rec != null) {
                    val isFinal = rec.acceptWaveForm(buffer, readCount)
                    val jsonText = if (isFinal) rec.result else rec.partialResult
                    val text = extractVoskText(jsonText)
                    val matched = findWakeWordMatch(text, normalizedTargets)
                    if (matched != null && activeSpeechFrames >= 2) {
                        lastTriggerTimeMs = now
                        rec.reset()
                        onWakeWordDetected(matched)
                        return@streamPcmAudio
                    }
                }
            }
        } finally {
            runCatching { voskRecognizer?.close() }
        }
    }

    private suspend fun listenViaSystemSpeechFallback(
        targets: Set<String>,
        onWakeWordDetected: suspend (matchedPhrase: String) -> Unit,
    ) {
        val available = withContext(Dispatchers.Main) { SpeechRecognizer.isRecognitionAvailable(context) }
        if (!available) {
            delay(1500)
            return
        }

        while (currentCoroutineContext().isActive && !stoppedDeliberately) {
            if (paused || ttsManager.isSpeaking.value || audioRecorder.isPhoneCallOrMicBusy()) {
                delay(350)
                continue
            }

            val now = System.currentTimeMillis()
            if (now - lastTriggerTimeMs < WAKE_COOLDOWN_MS) {
                delay(300)
                continue
            }

            val matched = captureShortWakeBurst(targets)
            if (matched != null) {
                lastTriggerTimeMs = System.currentTimeMillis()
                onWakeWordDetected(matched)
                return
            }
            delay(300)
        }
    }

    private suspend fun captureShortWakeBurst(targets: Set<String>): String? {
        val deferred = CompletableDeferred<String?>()
        var recognizer: SpeechRecognizer? = null

        withContext(Dispatchers.Main) {
            runCatching {
                val sr = SpeechRecognizer.createSpeechRecognizer(context)
                recognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}

                    override fun onError(error: Int) {
                        runCatching { sr.destroy() }
                        if (!deferred.isCompleted) deferred.complete(null)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        val match = findWakeWordMatch(partial, targets)
                        if (match != null && !deferred.isCompleted) {
                            runCatching { sr.cancel(); sr.destroy() }
                            deferred.complete(match)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val hit = matches.firstNotNullOfOrNull { findWakeWordMatch(it, targets) }
                        runCatching { sr.destroy() }
                        if (!deferred.isCompleted) deferred.complete(hit)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                sr.startListening(intent)
            }.onFailure {
                if (!deferred.isCompleted) deferred.complete(null)
            }
        }

        val result = withTimeoutOrNull(4500L) { deferred.await() }
        if (result == null) {
            withContext(Dispatchers.Main) {
                runCatching {
                    recognizer?.cancel()
                    recognizer?.destroy()
                }
            }
        }
        return result
    }

    fun generateSherpaKeywordsTxt(modelDir: File, wakeWords: Set<String>): File {
        val keywordsFile = File(modelDir, "jarvis_keywords.txt")
        val content = buildString {
            wakeWords.forEach { phrase ->
                val clean = phrase.trim().uppercase()
                if (clean.isNotEmpty()) {
                    appendLine("$clean :1.5 #0.25 @$clean")
                }
            }
        }
        keywordsFile.writeText(content)
        return keywordsFile
    }

    private fun findWakeWordMatch(recognizedText: String, targets: Set<String>): String? {
        if (recognizedText.isBlank()) return null
        val cleaned = recognizedText.lowercase().replace("[unk]", "").trim()
        if (cleaned.isBlank()) return null
        return targets.firstOrNull { target ->
            cleaned == target || cleaned.contains(target) ||
                (target.contains("lucky") && (cleaned.contains("lucky") || cleaned.contains("luck y") || cleaned.contains("loki"))) ||
                (target.contains("jarvis") && (cleaned.contains("jarvis") || cleaned.contains("jar vis")))
        }
    }

    private fun matchesWakeWord(detected: String, targets: Set<String>): Boolean {
        val lower = detected.trim().lowercase()
        return targets.any { lower.contains(it) || lower.contains("lucky") }
    }

    private fun extractVoskText(json: String): String {
        val regex = Regex("\"(?:text|partial)\"\\s*:\\s*\"([^\"]*)\"")
        return regex.find(json)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun tryInitSherpaKws(modelDir: File): Boolean {
        return runCatching {
            val clazz = Class.forName("com.k2fsa.sherpa.onnx.KeywordSpotter")
            val encoder = modelDir.listFiles()?.firstOrNull { it.name.contains("encoder") && it.name.endsWith(".onnx") }
            val decoder = modelDir.listFiles()?.firstOrNull { it.name.contains("decoder") && it.name.endsWith(".onnx") }
            val joiner = modelDir.listFiles()?.firstOrNull { it.name.contains("joiner") && it.name.endsWith(".onnx") }
            val tokens = File(modelDir, "tokens.txt")
            if (encoder == null || decoder == null || joiner == null || !tokens.exists()) return false

            val keywordsFile = File(modelDir, "jarvis_keywords.txt").takeIf { it.exists() }
                ?: generateSherpaKeywordsTxt(modelDir, setOf("hey lucky", "lucky", "hello lucky", "okay lucky"))

            val configClass = Class.forName("com.k2fsa.sherpa.onnx.KeywordSpotterConfig")
            val featConfigClass = Class.forName("com.k2fsa.sherpa.onnx.FeatureConfig")
            val modelConfigClass = Class.forName("com.k2fsa.sherpa.onnx.OnlineModelConfig")
            val transducerClass = Class.forName("com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig")

            val transducer = transducerClass.getConstructor(String::class.java, String::class.java, String::class.java)
                .newInstance(encoder.absolutePath, decoder.absolutePath, joiner.absolutePath)
            val modelConfig = modelConfigClass.getDeclaredConstructor().newInstance().apply {
                modelConfigClass.getMethod("setTransducer", transducerClass).invoke(this, transducer)
                modelConfigClass.getMethod("setTokens", String::class.java).invoke(this, tokens.absolutePath)
                modelConfigClass.getMethod("setNumThreads", Int::class.javaPrimitiveType).invoke(this, 2)
            }
            val featConfig = featConfigClass.getDeclaredConstructor().newInstance()
            val kwsConfig = configClass.getDeclaredConstructor().newInstance().apply {
                configClass.getMethod("setFeatConfig", featConfigClass).invoke(this, featConfig)
                configClass.getMethod("setModelConfig", modelConfigClass).invoke(this, modelConfig)
                configClass.getMethod("setKeywordsFile", String::class.java).invoke(this, keywordsFile.absolutePath)
            }
            val spotter = clazz.getConstructor(android.content.res.AssetManager::class.java, configClass)
                .newInstance(null, kwsConfig)
            val stream = clazz.getMethod("createStream").invoke(spotter)
            sherpaSpotter = spotter
            sherpaStream = stream
            true
        }.getOrDefault(false)
    }

    private fun feedSherpaKws(buffer: ShortArray, readCount: Int): String? {
        val spotter = sherpaSpotter ?: return null
        val stream = sherpaStream ?: return null
        return runCatching {
            val floatSamples = FloatArray(readCount) { i -> buffer[i] / 32768.0f }
            val streamClass = stream.javaClass
            val spotterClass = spotter.javaClass
            streamClass.getMethod("acceptWaveform", FloatArray::class.java, Int::class.javaPrimitiveType)
                .invoke(stream, floatSamples, JarvisAudioRecorder.SAMPLE_RATE_HZ)
            val isReadyMethod = spotterClass.getMethod("isReady", streamClass)
            val decodeMethod = spotterClass.getMethod("decode", streamClass)
            while (isReadyMethod.invoke(spotter, stream) as Boolean) {
                decodeMethod.invoke(spotter, stream)
            }
            val result = spotterClass.getMethod("getResult", streamClass).invoke(spotter, stream)
            val keyword = result?.javaClass?.getMethod("getKeyword")?.invoke(result) as? String
            if (!keyword.isNullOrBlank()) {
                spotterClass.getMethod("reset", streamClass).invoke(spotter, stream)
                keyword
            } else null
        }.getOrNull()
    }

    fun getInstalledVoskModelSync(): Model? = voskModel

    fun release() {
        runCatching { voskModel?.close() }
        voskModel = null
        voskModelPath = null
        sherpaSpotter = null
        sherpaStream = null
    }
}
