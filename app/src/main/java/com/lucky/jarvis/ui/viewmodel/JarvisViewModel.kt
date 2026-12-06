package com.lucky.jarvis.ui.viewmodel

import android.content.Context
import android.speech.tts.Voice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.automation.AppLauncher
import com.lucky.jarvis.commands.CommandParser
import com.lucky.jarvis.core.memory.CalendarAndNotificationHelper
import com.lucky.jarvis.core.memory.CapturedNotificationSummary
import com.lucky.jarvis.core.permissions.JarvisPermissionManager
import com.lucky.jarvis.data.database.AppAliasEntity
import com.lucky.jarvis.data.database.ChatMessageEntity
import com.lucky.jarvis.data.database.CommandHistoryEntity
import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.data.database.MemoryItemEntity
import com.lucky.jarvis.data.database.OfflineModelEntity
import com.lucky.jarvis.data.preferences.JarvisPreferences
import com.lucky.jarvis.data.preferences.JarvisPreferencesRepository
import com.lucky.jarvis.data.repository.JarvisRepository
import com.lucky.jarvis.domain.model.AssistantOrbState
import com.lucky.jarvis.domain.model.CommandExecutionStepUi
import com.lucky.jarvis.domain.model.CustomCommandAction
import com.lucky.jarvis.domain.model.InstalledAppInfo
import com.lucky.jarvis.domain.model.ParsedCommand
import com.lucky.jarvis.domain.model.PendingConfirmation
import com.lucky.jarvis.domain.model.PermissionStatusItem
import com.lucky.jarvis.domain.model.RecognitionLanguageMode
import com.lucky.jarvis.domain.model.WakeWordEngineType
import com.lucky.jarvis.services.VoiceForegroundService
import com.lucky.jarvis.voice.JarvisAudioRecorder
import com.lucky.jarvis.voice.TextToSpeechManager
import com.lucky.jarvis.voice.VoiceSessionManager
import com.lucky.jarvis.voice.WakeWordDetector
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class JarvisViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: JarvisPreferencesRepository,
    private val repository: JarvisRepository,
    val permissionManager: JarvisPermissionManager,
    private val appLauncher: AppLauncher,
    private val voiceSessionManager: VoiceSessionManager,
    private val audioRecorder: JarvisAudioRecorder,
    private val wakeWordDetector: WakeWordDetector,
    private val ttsManager: TextToSpeechManager,
    private val commandParser: CommandParser,
    private val calendarAndNotificationHelper: CalendarAndNotificationHelper,
) : ViewModel() {

    val preferences: StateFlow<JarvisPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JarvisPreferences())

    val customCommands: StateFlow<List<CustomCommandEntity>> = repository.customCommands
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val commandHistory: StateFlow<List<CommandHistoryEntity>> = repository.commandHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appAliases: StateFlow<List<AppAliasEntity>> = repository.appAliases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineModels: StateFlow<List<OfflineModelEntity>> = repository.offlineModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryItemEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = repository.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentNotifications: StateFlow<List<CapturedNotificationSummary>> =
        calendarAndNotificationHelper.recentNotifications

    val orbState: StateFlow<AssistantOrbState> = voiceSessionManager.orbState
    val statusHeadline: StateFlow<String> = voiceSessionManager.statusHeadline
    val liveTranscript: StateFlow<String> = voiceSessionManager.liveTranscript
    val lastCommandText: StateFlow<String> = voiceSessionManager.lastCommandText
    val assistantResponse: StateFlow<String> = voiceSessionManager.assistantResponse
    val isWakeLoopRunning: StateFlow<Boolean> = voiceSessionManager.isWakeLoopRunning
    val isPaused: StateFlow<Boolean> = voiceSessionManager.isPaused
    val pendingConfirmation: StateFlow<PendingConfirmation?> = voiceSessionManager.pendingConfirmation
    val stepProgress: StateFlow<List<CommandExecutionStepUi>> = voiceSessionManager.stepProgress

    val audioLevel: StateFlow<Float> = audioRecorder.audioLevel
    val waveformBars: StateFlow<List<Float>> = audioRecorder.waveformBars
    val activeWakeEngine: StateFlow<WakeWordEngineType> = wakeWordDetector.activeEngine
    val wakeEngineMessage: StateFlow<String> = wakeWordDetector.statusMessage
    val noiseFloor: StateFlow<Float> = wakeWordDetector.noiseFloor
    val availableOfflineVoices: StateFlow<List<Voice>> = ttsManager.availableOfflineVoices

    val accessibilityConnected: StateFlow<Boolean> = JarvisAccessibilityService.isConnected
    val currentActivePackage: StateFlow<String> = JarvisAccessibilityService.currentPackage
    val numbersOverlayVisible: StateFlow<Boolean> = JarvisAccessibilityService.numbersVisible
    val gridOverlayVisible: StateFlow<Boolean> = JarvisAccessibilityService.gridVisible
    val floatingHudVisible: StateFlow<Boolean> = JarvisAccessibilityService.floatingHudVisible

    private val _permissions = MutableStateFlow(permissionManager.getPermissionDashboardItems())
    val permissions: StateFlow<List<PermissionStatusItem>> = _permissions.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _modelActionMessage = MutableStateFlow<String?>(null)
    val modelActionMessage: StateFlow<String?> = _modelActionMessage.asStateFlow()

    private val _briefingText = MutableStateFlow<String?>(null)
    val briefingText: StateFlow<String?> = _briefingText.asStateFlow()

    init {
        refreshInstalledApps()
        refreshPermissions()
    }

    fun refreshPermissions() {
        _permissions.value = permissionManager.getPermissionDashboardItems()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = appLauncher.getInstalledLauncherApps()
        }
    }

    fun refreshOfflineVoices() {
        ttsManager.refreshAvailableVoices()
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun toggleWakeListeningService(enable: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setWakeWordEnabled(enable)
            if (enable) {
                VoiceForegroundService.start(context)
            } else {
                VoiceForegroundService.stop(context)
            }
        }
    }

    fun togglePauseResume() {
        if (isPaused.value) {
            voiceSessionManager.resumeListening()
        } else {
            voiceSessionManager.pauseListening()
        }
    }

    fun triggerManualMic() {
        voiceSessionManager.triggerManualListening(showOverlay = false)
    }

    fun submitCommand(text: String) {
        voiceSessionManager.submitTypedOrVoiceCommand(text)
    }

    fun previewParsedCommand(text: String): ParsedCommand =
        commandParser.parse(text, customCommands.value)

    fun respondToConfirmation(confirm: Boolean) {
        voiceSessionManager.respondToPendingConfirmation(confirm)
    }

    fun emergencyStop() {
        voiceSessionManager.emergencyStop()
    }

    // Memory & Briefing Actions
    fun addMemoryItem(title: String, content: String, isPlan: Boolean, timeLabel: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addMemory(
                title = title,
                content = content.ifBlank { if (isPlan) "Planned for today" else "Saved note" },
                source = if (isPlan) "REMINDER" else "USER",
                category = if (isPlan) "PLAN" else "MEMORY",
                dueTimeLabel = timeLabel,
            )
        }
    }

    fun toggleMemoryPinned(item: MemoryItemEntity) {
        viewModelScope.launch { repository.toggleMemoryPinned(item) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun refreshMemorySources() {
        viewModelScope.launch {
            if (preferences.value.memoryCalendarEnabled && permissionManager.hasReadCalendar()) {
                calendarAndNotificationHelper.syncTodayCalendarToMemory()
            }
        }
    }

    fun setMemorySourceEnabled(source: String, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setMemorySourceEnabled(source, enabled)
            if (source.equals("CALENDAR", true) && enabled && permissionManager.hasReadCalendar()) {
                calendarAndNotificationHelper.syncTodayCalendarToMemory()
            }
        }
    }

    fun generateAndSpeakBriefing(speakAloud: Boolean = true) {
        viewModelScope.launch {
            val text = calendarAndNotificationHelper.buildMorningBriefing(preferences.value)
            _briefingText.value = text
            if (speakAloud) {
                ttsManager.speakAsync(text, preferences.value)
            }
        }
    }

    fun dismissBriefingDialog() {
        _briefingText.value = null
    }

    fun clearChatMessages() {
        viewModelScope.launch { repository.clearChatHistory() }
    }

    fun downloadModel(model: OfflineModelEntity) {
        viewModelScope.launch {
            _modelActionMessage.value = "Downloading ${model.name}..."
            val result = repository.downloadAndExtractModel(model)
            result.onSuccess {
                _modelActionMessage.value = "${model.name} installed offline."
                if (model.engineType == "VOSK") {
                    preferencesRepository.setActiveVoskModelId(model.modelId)
                }
                wakeWordDetector.prepareEngine(model.modelId)
            }.onFailure { err ->
                _modelActionMessage.value = "Download failed: ${err.message ?: "Check connection"}"
            }
        }
    }

    fun deleteModel(model: OfflineModelEntity) {
        viewModelScope.launch {
            repository.deleteInstalledModel(model)
            _modelActionMessage.value = "Removed ${model.name}."
        }
    }

    fun setActiveModel(modelId: String) {
        viewModelScope.launch {
            preferencesRepository.setActiveVoskModelId(modelId)
            wakeWordDetector.prepareEngine(modelId)
            _modelActionMessage.value = "Switched active offline model."
        }
    }

    fun saveCustomCommand(
        id: Long = 0,
        triggerPhrase: String,
        description: String,
        actions: List<CustomCommandAction>,
    ) {
        viewModelScope.launch {
            repository.saveCustomCommand(id, triggerPhrase, description, actions)
        }
    }

    fun decodeCustomActions(actionsJson: String): List<CustomCommandAction> =
        repository.decodeActions(actionsJson)

    fun toggleCustomCommand(entity: CustomCommandEntity) {
        viewModelScope.launch { repository.toggleCustomCommand(entity) }
    }

    fun deleteCustomCommand(id: Long) {
        viewModelScope.launch { repository.deleteCustomCommand(id) }
    }

    fun addAppAlias(alias: String, app: InstalledAppInfo) {
        viewModelScope.launch {
            repository.addAppAlias(alias, app.packageName, app.label)
        }
    }

    fun deleteAppAlias(id: Long) {
        viewModelScope.launch { repository.deleteAppAlias(id) }
    }

    fun launchInstalledApp(app: InstalledAppInfo) {
        appLauncher.launchPackage(app.packageName, app.label)
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun updateUserProfile(userName: String, assistantName: String) {
        viewModelScope.launch { preferencesRepository.updateUserProfile(userName, assistantName) }
    }

    fun updateVoiceSettings(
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
        viewModelScope.launch {
            preferencesRepository.updateVoiceSettings(
                assistantName,
                userName,
                speechSpeed,
                voicePitch,
                selectedVoiceName,
                responseLanguage,
                recognitionMode,
                soundEffectsEnabled,
                silentMode,
            )
        }
    }

    fun testVoiceOutput() {
        val prefs = preferences.value
        ttsManager.speakAsync(
            "Systems online. Hello ${prefs.userName}, I am ${prefs.assistantName}, ready for your command.",
            prefs,
        )
    }

    fun toggleWakeWordPhrase(phrase: String) {
        viewModelScope.launch {
            val current = preferences.value.activeWakeWords.toMutableSet()
            if (current.contains(phrase)) {
                if (current.size > 1) current.remove(phrase)
            } else {
                current.add(phrase)
            }
            preferencesRepository.setActiveWakeWords(current)
        }
    }

    fun setWakeWordSensitivity(value: Float) {
        viewModelScope.launch { preferencesRepository.setWakeWordSensitivity(value) }
    }

    fun setListeningTimeout(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setListeningTimeoutSec(seconds) }
    }

    fun setContinuousMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setContinuousConversationMode(enabled) }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkThemeEnabled(enabled) }
    }

    fun setUiAutomationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUiAutomationEnabled(enabled) }
    }

    fun setWebSearchEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWebSearchEnabled(enabled) }
    }

    fun setAutoMemoriesEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoMemoriesEnabled(enabled) }
    }

    fun setReplySuggestionsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setReplySuggestionsEnabled(enabled) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticFeedbackEnabled(enabled) }
    }

    fun setMorningWeatherEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMorningWeatherEnabled(enabled) }
    }

    fun setMorningDropEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMorningDropEnabled(enabled) }
    }

    fun setLockScreenPopupEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setLockScreenPopupEnabled(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setReducedMotion(enabled) }
    }

    fun setSaveHistory(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSaveHistory(enabled) }
    }

    fun setRequireConfirmation(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setRequireConfirmation(enabled) }
    }

    fun toggleExcludedPackage(packageName: String) {
        viewModelScope.launch { preferencesRepository.toggleExcludedPackage(packageName) }
    }

    fun toggleNumberOverlay(show: Boolean) {
        val svc = JarvisAccessibilityService.instance ?: return
        if (show) svc.showNumbers() else svc.hideNumbers()
    }

    fun toggleGridOverlay(show: Boolean) {
        val svc = JarvisAccessibilityService.instance ?: return
        if (show) svc.showGrid() else svc.hideGrid()
    }

    fun toggleFloatingHud(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setFloatingHudEnabled(show) }
        val svc = JarvisAccessibilityService.instance ?: return
        if (show) svc.showFloatingHud() else svc.hideFloatingHud()
    }
}
