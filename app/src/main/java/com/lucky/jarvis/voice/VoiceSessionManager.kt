package com.lucky.jarvis.voice

import com.lucky.jarvis.commands.CommandExecutor
import com.lucky.jarvis.commands.CommandParser
import com.lucky.jarvis.commands.ConfirmationManager
import com.lucky.jarvis.core.audio.ActivationSoundPlayer
import com.lucky.jarvis.core.permissions.JarvisPermissionManager
import com.lucky.jarvis.data.preferences.JarvisPreferences
import com.lucky.jarvis.data.preferences.JarvisPreferencesRepository
import com.lucky.jarvis.data.repository.JarvisRepository
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.domain.model.PendingConfirmation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VoiceSessionManager @Inject constructor(
    private val appScope: CoroutineScope,
    private val preferencesRepository: JarvisPreferencesRepository,
    private val repository: JarvisRepository,
    private val permissionManager: JarvisPermissionManager,
    private val wakeWordDetector: WakeWordDetector,
    private val speechRecognitionManager: SpeechRecognitionManager,
    private val ttsManager: TextToSpeechManager,
    private val soundPlayer: ActivationSoundPlayer,
    private val commandParser: CommandParser,
    private val commandExecutor: CommandExecutor,
    private val confirmationManager: ConfirmationManager,
) {
    private val _orbState = MutableStateFlow(AssistantOrbState.IDLE)
    val orbState: StateFlow<AssistantOrbState> = _orbState.asStateFlow()

    private val _statusHeadline = MutableStateFlow("STANDBY • READY")
    val statusHeadline: StateFlow<String> = _statusHeadline.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _lastCommandText = MutableStateFlow("")
    val lastCommandText: StateFlow<String> = _lastCommandText.asStateFlow()

    private val _assistantResponse = MutableStateFlow("Tap the core orb or say \"Hey Jarvis\" when listening is enabled.")
    val assistantResponse: StateFlow<String> = _assistantResponse.asStateFlow()

    private val _isWakeLoopRunning = MutableStateFlow(false)
    val isWakeLoopRunning: StateFlow<Boolean> = _isWakeLoopRunning.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    val pendingConfirmation: StateFlow<PendingConfirmation?> = confirmationManager.pendingConfirmation

    private var wakeLoopJob: Job? = null
    private var activeSessionJob: Job? = null

    fun startWakeWordLoop() {
        if (!permissionManager.hasRecordAudio()) {
            _orbState.value = AssistantOrbState.ERROR
            _statusHeadline.value = "MICROPHONE PERMISSION NEEDED"
            _assistantResponse.value = "Please grant microphone permission so JARVIS can listen."
            return
        }
        if (wakeLoopJob?.isActive == true) return

        _isPaused.value = false
        wakeWordDetector.setPaused(false)
        _isWakeLoopRunning.value = true

        wakeLoopJob = appScope.launch {
            val prefs = preferencesRepository.preferences.first()
            wakeWordDetector.prepareEngine(prefs.activeVoskModelId)
            _orbState.value = AssistantOrbState.IDLE
            _statusHeadline.value = "WAKE WORD ARMED • \"HEY JARVIS\""

            while (true) {
                val latestPrefs = preferencesRepository.preferences.first()
                if (_isPaused.value) {
                    _orbState.value = AssistantOrbState.PAUSED
                    _statusHeadline.value = "LISTENING PAUSED"
                    delay(400)
                    continue
                }
                if (activeSessionJob?.isActive == true) {
                    delay(200)
                    continue
                }

                _orbState.value = AssistantOrbState.IDLE
                _statusHeadline.value = "WAKE WORD ARMED • \"HEY JARVIS\""

                wakeWordDetector.listenForWakeWord(
                    wakeWords = latestPrefs.activeWakeWords,
                    sensitivity = latestPrefs.wakeWordSensitivity,
                ) { matchedPhrase ->
                    runInteractiveVoiceSession(triggeredByWakeWord = true, wakePhrase = matchedPhrase)
                }
                delay(250)
            }
        }
    }

    fun stopWakeWordLoop() {
        wakeLoopJob?.cancel()
        wakeLoopJob = null
        activeSessionJob?.cancel()
        activeSessionJob = null
        speechRecognitionManager.cancelCapture()
        _isWakeLoopRunning.value = false
        _isPaused.value = false
        _orbState.value = AssistantOrbState.IDLE
        _statusHeadline.value = "STANDBY • LISTENING OFF"
    }

    fun pauseListening() {
        _isPaused.value = true
        wakeWordDetector.setPaused(true)
        speechRecognitionManager.cancelCapture()
        _orbState.value = AssistantOrbState.PAUSED
        _statusHeadline.value = "LISTENING PAUSED"
        appScope.launch {
            val prefs = preferencesRepository.preferences.first()
            _assistantResponse.value = "Listening paused."
            ttsManager.speakAsync("Listening paused.", prefs)
        }
    }

    fun resumeListening() {
        _isPaused.value = false
        wakeWordDetector.setPaused(false)
        _orbState.value = AssistantOrbState.IDLE
        _statusHeadline.value = "WAKE WORD ARMED • \"HEY JARVIS\""
    }

    fun triggerManualListening() {
        if (!permissionManager.hasRecordAudio()) {
            _orbState.value = AssistantOrbState.ERROR
            _statusHeadline.value = "MICROPHONE REQUIRED"
            _assistantResponse.value = "Grant Microphone access or type your command below."
            return
        }
        if (activeSessionJob?.isActive == true) return
        activeSessionJob = appScope.launch {
            runInteractiveVoiceSession(triggeredByWakeWord = false, wakePhrase = null)
        }
    }

    fun submitTypedOrVoiceCommand(commandText: String) {
        if (commandText.isBlank()) return
        activeSessionJob?.cancel()
        activeSessionJob = appScope.launch {
            val prefs = preferencesRepository.preferences.first()
            processRecognizedCommand(commandText, prefs)
        }
    }

    fun respondToPendingConfirmation(confirmed: Boolean) {
        submitTypedOrVoiceCommand(if (confirmed) "yes" else "cancel")
    }

    fun emergencyStop() {
        commandExecutor.triggerEmergencyStop()
        speechRecognitionManager.cancelCapture()
        ttsManager.stopSpeaking()
        activeSessionJob?.cancel()
        _orbState.value = AssistantOrbState.IDLE
        _statusHeadline.value = "EMERGENCY STOP EXECUTED"
        _assistantResponse.value = "All active tasks stopped."
    }

    private suspend fun runInteractiveVoiceSession(
        triggeredByWakeWord: Boolean,
        wakePhrase: String?,
    ) {
        val prefs = preferencesRepository.preferences.first()

        if (triggeredByWakeWord) {
            if (prefs.soundEffectsEnabled && !prefs.silentMode) {
                soundPlayer.playWakeChime()
            }
            val greeting = "Yes, ${prefs.userName}? How can I help you?"
            _assistantResponse.value = greeting
            _statusHeadline.value = "ACTIVATED (${wakePhrase?.uppercase() ?: "HEY JARVIS"})"
            ttsManager.speakAndAwait("Yes, how can I help you?", prefs)
        } else if (prefs.soundEffectsEnabled && !prefs.silentMode) {
            soundPlayer.playWakeChime()
        }

        var keepConversing = true
        while (keepConversing) {
            _orbState.value = AssistantOrbState.LISTENING
            _statusHeadline.value = "LISTENING FOR COMMAND..."
            _liveTranscript.value = ""

            val mirrorJob = appScope.launch {
                speechRecognitionManager.partialTranscript.collect { partial ->
                    if (partial.isNotBlank()) _liveTranscript.value = partial
                }
            }

            val speechResult = speechRecognitionManager.captureSingleCommand(prefs)
            mirrorJob.cancel()

            if (speechResult.text.isBlank()) {
                _orbState.value = AssistantOrbState.ERROR
                val msg = speechResult.errorMessage ?: "I didn't catch that."
                _statusHeadline.value = "NO INPUT DETECTED"
                _assistantResponse.value = msg
                if (prefs.soundEffectsEnabled && !prefs.silentMode) soundPlayer.playErrorChime()
                delay(1400)
                break
            }

            _liveTranscript.value = speechResult.text
            processRecognizedCommand(speechResult.text, prefs)

            // Automatically stay in listening turn if confirmation is awaiting user's Yes/No OR continuous mode is enabled
            keepConversing = confirmationManager.hasPending() || prefs.continuousConversationMode
            if (keepConversing && !_isPaused.value) {
                delay(250)
            } else {
                keepConversing = false
            }
        }

        _orbState.value = if (_isPaused.value) AssistantOrbState.PAUSED else AssistantOrbState.IDLE
        _statusHeadline.value = if (_isWakeLoopRunning.value) "WAKE WORD ARMED • \"HEY JARVIS\"" else "STANDBY • READY"
    }

    private suspend fun processRecognizedCommand(rawText: String, prefs: JarvisPreferences) {
        val startTime = System.currentTimeMillis()
        _orbState.value = AssistantOrbState.PROCESSING
        _statusHeadline.value = "PARSING INTENT..."
        _lastCommandText.value = rawText

        val customCommands = repository.getEnabledCustomCommands()
        val parsed = commandParser.parse(rawText, customCommands)

        _orbState.value = AssistantOrbState.EXECUTING
        _statusHeadline.value = "EXECUTING • ${parsed.category.name}"

        val outcome = commandExecutor.execute(parsed, prefs)
        val elapsedMs = System.currentTimeMillis() - startTime

        _assistantResponse.value = outcome.message
        if (outcome.success) {
            _orbState.value = AssistantOrbState.SUCCESS
            _statusHeadline.value = if (outcome.requiresConfirmation != null) "AWAITING CONFIRMATION" else "COMMAND COMPLETED"
            if (prefs.soundEffectsEnabled && !prefs.silentMode && outcome.requiresConfirmation == null) {
                soundPlayer.playSuccessChime()
            }
        } else {
            _orbState.value = AssistantOrbState.ERROR
            _statusHeadline.value = "ACTION FAILED"
            if (prefs.soundEffectsEnabled && !prefs.silentMode) soundPlayer.playErrorChime()
        }

        if (prefs.saveCommandHistory) {
            repository.logCommandHistory(
                rawTranscript = rawText,
                normalizedCommand = parsed.normalizedText,
                category = parsed.category.name,
                targetApp = parsed.application,
                status = when {
                    outcome.requiresConfirmation != null -> "PENDING_CONFIRMATION"
                    outcome.success -> "SUCCESS"
                    else -> "FAILED"
                },
                responseText = outcome.message,
                executionTimeMs = elapsedMs,
            )
        }

        ttsManager.speakAndAwait(outcome.message, prefs)
        delay(900)
        if (_orbState.value == AssistantOrbState.SUCCESS || _orbState.value == AssistantOrbState.ERROR) {
            _orbState.value = if (_isPaused.value) AssistantOrbState.PAUSED else AssistantOrbState.IDLE
        }
    }
}
