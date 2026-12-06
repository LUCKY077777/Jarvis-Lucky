package com.lucky.jarvis.voice

import com.lucky.jarvis.commands.CommandExecutor
import com.lucky.jarvis.commands.CommandParser
import com.lucky.jarvis.commands.ConfirmationManager
import com.lucky.jarvis.commands.ContextManager
import com.lucky.jarvis.core.audio.ActivationSoundPlayer
import com.lucky.jarvis.core.haptics.JarvisHaptics
import com.lucky.jarvis.core.permissions.JarvisPermissionManager
import com.lucky.jarvis.data.preferences.JarvisPreferences
import com.lucky.jarvis.data.preferences.JarvisPreferencesRepository
import com.lucky.jarvis.data.repository.JarvisRepository
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.domain.model.CommandActionType
import com.lucky.jarvis.domain.model.CommandExecutionStepUi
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
    private val audioRecorder: JarvisAudioRecorder,
    private val wakeWordDetector: WakeWordDetector,
    private val speechRecognitionManager: SpeechRecognitionManager,
    private val ttsManager: TextToSpeechManager,
    private val voiceTranslatorManager: VoiceTranslatorManager,
    private val voiceProfileManager: VoiceProfileManager,
    private val soundPlayer: ActivationSoundPlayer,
    private val commandParser: CommandParser,
    private val commandExecutor: CommandExecutor,
    private val confirmationManager: ConfirmationManager,
    private val contextManager: ContextManager,
    private val haptics: JarvisHaptics,
) {
    private val _orbState = MutableStateFlow(AssistantOrbState.IDLE)
    val orbState: StateFlow<AssistantOrbState> = _orbState.asStateFlow()

    private val _statusHeadline = MutableStateFlow("STANDBY • READY")
    val statusHeadline: StateFlow<String> = _statusHeadline.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _lastCommandText = MutableStateFlow("")
    val lastCommandText: StateFlow<String> = _lastCommandText.asStateFlow()

    private val _assistantResponse = MutableStateFlow("Tap Wake up Lucky or say \"Hey Lucky\" when listening is enabled.")
    val assistantResponse: StateFlow<String> = _assistantResponse.asStateFlow()

    private val _isWakeLoopRunning = MutableStateFlow(false)
    val isWakeLoopRunning: StateFlow<Boolean> = _isWakeLoopRunning.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _userStoppedDeliberately = MutableStateFlow(false)
    val userStoppedDeliberately: StateFlow<Boolean> = _userStoppedDeliberately.asStateFlow()

    private val _isOverlayPopupVisible = MutableStateFlow(false)
    val isOverlayPopupVisible: StateFlow<Boolean> = _isOverlayPopupVisible.asStateFlow()

    val pendingConfirmation: StateFlow<PendingConfirmation?> = confirmationManager.pendingConfirmation
    val stepProgress: StateFlow<List<CommandExecutionStepUi>> = commandExecutor.stepProgress

    private var wakeLoopJob: Job? = null
    private var activeSessionJob: Job? = null

    fun wasStoppedDeliberately(): Boolean = _userStoppedDeliberately.value

    fun showOverlayPopup() {
        _isOverlayPopupVisible.value = true
    }

    fun dismissOverlayPopup() {
        _isOverlayPopupVisible.value = false
    }

    fun startWakeWordLoop() {
        if (!permissionManager.hasRecordAudio()) {
            _orbState.value = AssistantOrbState.ERROR
            _statusHeadline.value = "MICROPHONE PERMISSION NEEDED"
            _assistantResponse.value = "Please grant microphone permission so Lucky can listen."
            return
        }
        if (wakeLoopJob?.isActive == true && !_userStoppedDeliberately.value) return

        _userStoppedDeliberately.value = false
        wakeWordDetector.setStoppedDeliberately(false)
        _isPaused.value = false
        wakeWordDetector.setPaused(false)
        _isWakeLoopRunning.value = true

        wakeLoopJob?.cancel()
        wakeLoopJob = appScope.launch {
            val prefs = preferencesRepository.preferences.first()
            wakeWordDetector.prepareEngine(prefs.activeVoskModelId)
            _orbState.value = AssistantOrbState.IDLE
            _statusHeadline.value = "WAKE WORD ARMED • \"HEY LUCKY\""

            while (!_userStoppedDeliberately.value) {
                val latestPrefs = preferencesRepository.preferences.first()
                if (!latestPrefs.wakeWordEnabled && _userStoppedDeliberately.value) break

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
                _statusHeadline.value = "WAKE WORD ARMED • \"HEY LUCKY\""

                wakeWordDetector.listenForWakeWord(
                    wakeWords = latestPrefs.activeWakeWords,
                    sensitivity = latestPrefs.wakeWordSensitivity,
                ) { matchedPhrase ->
                    if (!_userStoppedDeliberately.value) {
                        runInteractiveVoiceSession(triggeredByWakeWord = true, wakePhrase = matchedPhrase)
                    }
                }
                if (_userStoppedDeliberately.value) break
                delay(250)
            }
            _isWakeLoopRunning.value = false
        }
    }

    fun stopWakeWordLoop() {
        _userStoppedDeliberately.value = true
        wakeWordDetector.setStoppedDeliberately(true)
        wakeLoopJob?.cancel()
        wakeLoopJob = null
        activeSessionJob?.cancel()
        activeSessionJob = null
        speechRecognitionManager.cancelCapture()
        audioRecorder.releaseActiveRecorder()
        audioRecorder.abandonVoiceFocus()
        _isWakeLoopRunning.value = false
        _isPaused.value = false
        _isOverlayPopupVisible.value = false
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
        _userStoppedDeliberately.value = false
        wakeWordDetector.setStoppedDeliberately(false)
        _isPaused.value = false
        wakeWordDetector.setPaused(false)
        _orbState.value = AssistantOrbState.IDLE
        _statusHeadline.value = "WAKE WORD ARMED • \"HEY LUCKY\""
    }

    fun onDeviceLocked() {
        contextManager.onDeviceLocked()
        if (_isOverlayPopupVisible.value) {
            _isOverlayPopupVisible.value = false
        }
    }

    fun onDeviceUnlocked() {
        contextManager.onDeviceUnlocked()
    }

    fun onAudioRouteChanged() {
        audioRecorder.refreshAudioRouteStatus()
    }

    fun triggerManualListening(showOverlay: Boolean = true) {
        if (!permissionManager.hasRecordAudio()) {
            _orbState.value = AssistantOrbState.ERROR
            _statusHeadline.value = "MICROPHONE REQUIRED"
            _assistantResponse.value = "Grant Microphone access or type your command below."
            if (showOverlay) _isOverlayPopupVisible.value = true
            return
        }
        if (activeSessionJob?.isActive == true) return
        _userStoppedDeliberately.value = false
        wakeWordDetector.setStoppedDeliberately(false)
        activeSessionJob = appScope.launch {
            runInteractiveVoiceSession(triggeredByWakeWord = false, wakePhrase = null, showOverlay = showOverlay)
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

    suspend fun enrollAdvisoryVoiceSample() {
        val (samples, count) = audioRecorder.getLastCapturedSpeechChunk()
        if (count <= 0) return
        val prefs = preferencesRepository.preferences.first()
        val features = voiceProfileManager.extractFeatures(samples, count)
        voiceProfileManager.enrollSample(prefs.userName, features)
    }

    fun emergencyStop() {
        commandExecutor.triggerEmergencyStop()
        speechRecognitionManager.cancelCapture()
        ttsManager.stopSpeaking()
        audioRecorder.releaseActiveRecorder()
        audioRecorder.abandonVoiceFocus()
        activeSessionJob?.cancel()
        activeSessionJob = null
        confirmationManager.clear()
        _isOverlayPopupVisible.value = false
        _orbState.value = AssistantOrbState.IDLE
        _statusHeadline.value = "EMERGENCY STOP EXECUTED"
        _assistantResponse.value = "All active tasks stopped immediately."
    }

    private suspend fun runInteractiveVoiceSession(
        triggeredByWakeWord: Boolean,
        wakePhrase: String?,
        showOverlay: Boolean = true,
    ) {
        val prefs = preferencesRepository.preferences.first()
        if (showOverlay) {
            _isOverlayPopupVisible.value = true
        }
        audioRecorder.requestTransientVoiceFocus()
        haptics.pulseWakeWord(prefs.hapticFeedbackEnabled)

        if (triggeredByWakeWord) {
            if (prefs.soundEffectsEnabled && !prefs.silentMode) {
                soundPlayer.playWakeChime()
            }
            val greeting = TextToSpeechManager.formatForPersonality(
                "Yes, ${prefs.userName}? How can I help?",
                prefs.assistantPersonality,
            )
            _assistantResponse.value = greeting
            _statusHeadline.value = "ACTIVATED (${wakePhrase?.uppercase() ?: "HEY LUCKY"})"
            ttsManager.speakAndAwait("Yes, how can I help?", prefs)
        } else if (prefs.soundEffectsEnabled && !prefs.silentMode) {
            soundPlayer.playWakeChime()
        }

        try {
            var keepConversing = true
            while (keepConversing && !_userStoppedDeliberately.value) {
                _orbState.value = AssistantOrbState.LISTENING
                _statusHeadline.value = if (voiceTranslatorManager.state.value.isActive) {
                    "TRANSLATOR LISTENING..."
                } else {
                    "LISTENING FOR COMMAND..."
                }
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
                    delay(1200)
                    break
                }

                _liveTranscript.value = speechResult.text
                processRecognizedCommand(speechResult.text, prefs)

                if (_userStoppedDeliberately.value) break

                keepConversing = confirmationManager.hasPending() ||
                    voiceTranslatorManager.state.value.isActive ||
                    prefs.continuousConversationMode
                if (keepConversing && !_isPaused.value) {
                    delay(250)
                } else {
                    keepConversing = false
                }
            }
        } finally {
            audioRecorder.abandonVoiceFocus()
        }

        _orbState.value = if (_isPaused.value) AssistantOrbState.PAUSED else AssistantOrbState.IDLE
        _statusHeadline.value = when {
            _userStoppedDeliberately.value -> "STANDBY • LISTENING OFF"
            _isWakeLoopRunning.value -> "WAKE WORD ARMED • \"HEY LUCKY\""
            else -> "STANDBY • READY"
        }
    }

    private suspend fun processRecognizedCommand(rawText: String, prefs: JarvisPreferences) {
        val startTime = System.currentTimeMillis()
        _orbState.value = AssistantOrbState.PROCESSING
        _statusHeadline.value = "PARSING INTENT..."
        _lastCommandText.value = rawText

        val isPrivate = prefs.privateSessionMode || contextManager.context.value.isPrivateSession
        if (!isPrivate) {
            repository.appendChatMessage(isFromUser = true, text = rawText)
            if (prefs.autoMemoriesEnabled) {
                extractAutoMemoryIfHelpful(rawText)
            }
        }

        val customCommands = repository.getEnabledCustomCommands()
        val parsed = commandParser.parse(rawText, customCommands)

        // Two-way live translator intercept unless user is stopping or calling emergency stop
        val isStopOrEmergency = parsed.steps.any {
            it.action == CommandActionType.TRANSLATE_SPEECH_STOP ||
                it.action == CommandActionType.STOP_LISTENING ||
                it.action == CommandActionType.EMERGENCY_STOP
        }
        if (voiceTranslatorManager.state.value.isActive && !isStopOrEmergency) {
            _orbState.value = AssistantOrbState.EXECUTING
            _statusHeadline.value = "TRANSLATING..."
            val turn = voiceTranslatorManager.translateTurnAndSpeak(rawText, prefs)
            _assistantResponse.value = "${turn.sourceLang} -> ${turn.targetLang}: ${turn.translatedText}"
            _orbState.value = AssistantOrbState.SUCCESS
            if (!isPrivate) {
                repository.appendChatMessage(
                    isFromUser = false,
                    text = "${turn.translatedText}",
                    actionSummary = "TRANSLATE ${turn.sourceLang} -> ${turn.targetLang}",
                    status = "SUCCESS",
                )
            }
            return
        }

        _orbState.value = AssistantOrbState.EXECUTING
        _statusHeadline.value = "EXECUTING • ${parsed.category.name}"

        val outcome = commandExecutor.execute(parsed, prefs)
        val elapsedMs = System.currentTimeMillis() - startTime

        val formattedResponse = TextToSpeechManager.formatForPersonality(
            outcome.message,
            prefs.assistantPersonality,
        )
        _assistantResponse.value = formattedResponse

        if (outcome.success) {
            _orbState.value = AssistantOrbState.SUCCESS
            _statusHeadline.value = if (outcome.requiresConfirmation != null) "AWAITING CONFIRMATION" else "COMMAND COMPLETED"
            haptics.pulseSuccess(prefs.hapticFeedbackEnabled)
            if (prefs.soundEffectsEnabled && !prefs.silentMode && outcome.requiresConfirmation == null) {
                soundPlayer.playSuccessChime()
            }
        } else {
            _orbState.value = AssistantOrbState.ERROR
            _statusHeadline.value = "ACTION FAILED"
            if (prefs.soundEffectsEnabled && !prefs.silentMode) soundPlayer.playErrorChime()
        }

        val statusTag = when {
            outcome.requiresConfirmation != null -> "PENDING_CONFIRMATION"
            outcome.success -> "SUCCESS"
            else -> "FAILED"
        }

        if (!isPrivate) {
            repository.appendChatMessage(
                isFromUser = false,
                text = formattedResponse,
                actionSummary = parsed.category.name.replace('_', ' '),
                status = statusTag,
            )

            if (prefs.saveCommandHistory) {
                repository.logCommandHistory(
                    rawTranscript = rawText,
                    normalizedCommand = parsed.normalizedText,
                    category = parsed.category.name,
                    targetApp = parsed.application,
                    status = statusTag,
                    responseText = formattedResponse,
                    executionTimeMs = elapsedMs,
                )
            }
        }

        ttsManager.speakAndAwait(formattedResponse, prefs)

        if (parsed.steps.any { it.action == CommandActionType.STOP_LISTENING }) {
            preferencesRepository.setWakeWordEnabled(false)
            stopWakeWordLoop()
            return
        }

        delay(700)
        if (_orbState.value == AssistantOrbState.SUCCESS || _orbState.value == AssistantOrbState.ERROR) {
            _orbState.value = if (_isPaused.value) AssistantOrbState.PAUSED else AssistantOrbState.IDLE
        }
    }

    private suspend fun extractAutoMemoryIfHelpful(raw: String) {
        val lower = raw.trim().lowercase()
        val match = Regex("^(?:my favorite|my favourite|i like|i prefer|my meeting is|i have a meeting|remind me that) (.+)").find(lower)
        if (match != null && !lower.contains("remember")) {
            val isPlan = lower.contains("meeting") || lower.contains("remind")
            repository.addMemory(
                title = raw.trim().replaceFirstChar { it.uppercase() },
                content = "Auto-saved from conversation",
                source = "AUTO",
                category = if (isPlan) "PLAN" else "MEMORY",
            )
        }
    }
}
