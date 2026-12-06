package com.lucky.jarvis.commands

import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.automation.AppLaunchOutcome
import com.lucky.jarvis.automation.AppLauncher
import com.lucky.jarvis.automation.BrowserAutomation
import com.lucky.jarvis.automation.InstagramAutomation
import com.lucky.jarvis.automation.SystemController
import com.lucky.jarvis.automation.WhatsAppAutomation
import com.lucky.jarvis.automation.YouTubeAutomation
import com.lucky.jarvis.core.haptics.JarvisHaptics
import com.lucky.jarvis.core.memory.CalendarAndNotificationHelper
import com.lucky.jarvis.data.preferences.JarvisPreferences
import com.lucky.jarvis.data.repository.JarvisRepository
import com.lucky.jarvis.domain.model.CommandActionType
import com.lucky.jarvis.domain.model.CommandExecutionStepUi
import com.lucky.jarvis.domain.model.CommandStep
import com.lucky.jarvis.domain.model.CustomActionType
import com.lucky.jarvis.domain.model.ExecutionResult
import com.lucky.jarvis.domain.model.ParsedCommand
import com.lucky.jarvis.domain.model.StepExecutionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CommandExecutor @Inject constructor(
    private val appLauncher: AppLauncher,
    private val systemController: SystemController,
    private val instagramAutomation: InstagramAutomation,
    private val whatsAppAutomation: WhatsAppAutomation,
    private val youTubeAutomation: YouTubeAutomation,
    private val browserAutomation: BrowserAutomation,
    private val contextManager: ContextManager,
    private val confirmationManager: ConfirmationManager,
    private val repository: JarvisRepository,
    private val calendarAndNotificationHelper: CalendarAndNotificationHelper,
    private val haptics: JarvisHaptics,
) {
    @Volatile
    private var stopRequested = false

    private val _stepProgress = MutableStateFlow<List<CommandExecutionStepUi>>(emptyList())
    val stepProgress: StateFlow<List<CommandExecutionStepUi>> = _stepProgress.asStateFlow()

    fun triggerEmergencyStop() {
        stopRequested = true
        confirmationManager.clear()
        contextManager.setTypingMode(false)
        _stepProgress.value = emptyList()
        JarvisAccessibilityService.instance?.hideAllOverlays()
    }

    suspend fun execute(parsed: ParsedCommand, prefs: JarvisPreferences): ExecutionResult {
        stopRequested = false
        val uiSteps = parsed.steps.mapIndexed { idx, s ->
            val label = buildString {
                append(s.action.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() })
                if (s.value.isNotBlank()) append(": ${s.value}")
            }
            CommandExecutionStepUi(idx, label, StepExecutionStatus.PENDING)
        }.toMutableList()
        _stepProgress.value = uiSteps.toList()

        // Privacy Shield: Block UI automation inside user-excluded sensitive packages
        val activePackage = JarvisAccessibilityService.instance?.getCurrentPackage().orEmpty()
        if (activePackage.isNotBlank() && prefs.excludedPackages.contains(activePackage)) {
            val isSafeGlobal = parsed.steps.all {
                it.action in setOf(
                    CommandActionType.EMERGENCY_STOP,
                    CommandActionType.GO_HOME,
                    CommandActionType.GO_BACK,
                    CommandActionType.VOLUME_UP,
                    CommandActionType.VOLUME_DOWN,
                    CommandActionType.VOLUME_MUTE,
                    CommandActionType.TELL_TIME,
                    CommandActionType.TELL_DATE,
                    CommandActionType.MORNING_BRIEFING,
                    CommandActionType.RECALL_MEMORIES,
                )
            }
            if (!isSafeGlobal) {
                return ExecutionResult(
                    false,
                    "Privacy Shield active: Screen automation is paused in this excluded application.",
                )
            }
        }

        var lastResult = ExecutionResult(true, "Command completed.")
        for ((index, step) in parsed.steps.withIndex()) {
            if (stopRequested) {
                return ExecutionResult(false, "Command cancelled.")
            }
            if (index in uiSteps.indices) {
                uiSteps[index] = uiSteps[index].copy(status = StepExecutionStatus.RUNNING)
                _stepProgress.value = uiSteps.toList()
            }
            haptics.pulseStep(prefs.hapticFeedbackEnabled)
            lastResult = executeStep(step, parsed.application, prefs)
            if (lastResult.requiresConfirmation != null) {
                if (index in uiSteps.indices) {
                    uiSteps[index] = uiSteps[index].copy(status = StepExecutionStatus.WAITING_CONFIRMATION)
                    _stepProgress.value = uiSteps.toList()
                }
                confirmationManager.setPending(lastResult.requiresConfirmation)
                return lastResult
            }
            if (index in uiSteps.indices) {
                uiSteps[index] = uiSteps[index].copy(
                    status = if (lastResult.success) StepExecutionStatus.DONE else StepExecutionStatus.FAILED,
                )
                _stepProgress.value = uiSteps.toList()
            }
            if (!lastResult.success) {
                return lastResult
            }
        }
        return lastResult
    }

    private suspend fun executeStep(
        step: CommandStep,
        appHint: String?,
        prefs: JarvisPreferences,
    ): ExecutionResult {
        val accessibility = JarvisAccessibilityService.instance

        // Respect Preferences -> UI Automation switch
        val isUiAction = step.action in setOf(
            CommandActionType.CLICK_TEXT,
            CommandActionType.LONG_CLICK_TEXT,
            CommandActionType.SCROLL_DOWN,
            CommandActionType.SCROLL_UP,
            CommandActionType.SWIPE_LEFT,
            CommandActionType.SWIPE_RIGHT,
            CommandActionType.TYPE_TEXT,
            CommandActionType.SHOW_NUMBERS,
            CommandActionType.SHOW_GRID,
            CommandActionType.TAP_NUMBER,
            CommandActionType.FOLLOW_USER,
            CommandActionType.OPEN_REELS,
            CommandActionType.NEXT_REEL,
            CommandActionType.PREVIOUS_REEL,
            CommandActionType.OPEN_COMMENTS,
        )
        if (isUiAction && !prefs.uiAutomationEnabled) {
            return ExecutionResult(false, "UI Automation is turned off in Settings -> Preferences.")
        }

        return when (step.action) {
            CommandActionType.EMERGENCY_STOP -> {
                triggerEmergencyStop()
                ExecutionResult(true, "Emergency stop activated. All tasks and overlays halted.")
            }

            CommandActionType.CONFIRM_YES -> {
                val pending = confirmationManager.consumePending()
                    ?: return ExecutionResult(false, "There is no pending action to confirm.")
                val targetStep = pending.pendingSteps.firstOrNull()
                    ?: return ExecutionResult(false, "Pending action expired.")
                when (targetStep.action) {
                    CommandActionType.FOLLOW_USER -> instagramAutomation.executeConfirmedFollow(targetStep.value)
                    CommandActionType.SEND_MESSAGE -> whatsAppAutomation.executeConfirmedSend(targetStep.value)
                    else -> ExecutionResult(true, "Confirmed.")
                }
            }

            CommandActionType.CONFIRM_NO -> {
                confirmationManager.clear()
                ExecutionResult(true, "Command cancelled.")
            }

            CommandActionType.CLARIFY -> ExecutionResult(false, "I'm listening. What would you like me to do?")

            CommandActionType.REMEMBER_FACT -> {
                val fact = step.value.trim()
                val isPlan = fact.contains("today") || fact.contains("tomorrow") || fact.contains("meeting") || fact.contains("call")
                repository.addMemory(
                    title = fact.replaceFirstChar { it.uppercase() },
                    content = "Saved via voice/chat command",
                    source = "USER",
                    category = if (isPlan) "PLAN" else "MEMORY",
                )
                ExecutionResult(true, "Got it. I'll remember: \"$fact\".")
            }

            CommandActionType.RECALL_MEMORIES -> {
                val items = repository.getAllMemoriesOnce()
                if (items.isEmpty()) {
                    ExecutionResult(true, "I don't have any saved memories yet. Say 'remember ...' to teach me something.")
                } else {
                    val preview = items.take(5).joinToString("; ") { it.title }
                    ExecutionResult(true, "I know ${items.size} thing${if (items.size == 1) "" else "s"}: $preview.")
                }
            }

            CommandActionType.MORNING_BRIEFING -> {
                val briefing = calendarAndNotificationHelper.buildMorningBriefing(prefs)
                ExecutionResult(true, briefing)
            }

            CommandActionType.PLAY_LOFI_MUSIC -> {
                val res = youTubeAutomation.searchVideos(step.value.ifBlank { "lo-fi beats mix" })
                if (res.success && prefs.uiAutomationEnabled && accessibility != null) {
                    delay(1400)
                    val playRes = youTubeAutomation.playFirstResult()
                    if (playRes.success) {
                        ExecutionResult(true, "Opened YouTube and started a lo-fi mix.")
                    } else {
                        res
                    }
                } else {
                    res
                }
            }

            CommandActionType.EXPLAIN_CAPABILITIES -> ExecutionResult(
                true,
                "I can open apps, search YouTube or the web, read your screen, tap numbered buttons, remember notes, run your morning briefing, do math/conversions, and control volume, flashlight, calls, or WhatsApp—all offline and hands-free.",
            )

            CommandActionType.RUN_CUSTOM_COMMAND -> executeCustomRoutine(step.value.toLongOrNull() ?: 0L)

            CommandActionType.OPEN_APP -> {
                val query = step.value.ifBlank { appHint.orEmpty() }
                when (val outcome = appLauncher.launchAppByName(query)) {
                    is AppLaunchOutcome.Launched -> {
                        contextManager.updateActiveApp(query)
                        ExecutionResult(true, "${outcome.appLabel} opened.")
                    }
                    is AppLaunchOutcome.Ambiguous -> {
                        val names = outcome.candidates.joinToString(", ") { it.label }
                        ExecutionResult(
                            success = false,
                            message = "I found multiple matching apps: $names. Which one should I open?",
                            requiresClarification = names,
                        )
                    }
                    is AppLaunchOutcome.NotInstalled -> ExecutionResult(false, "${outcome.query} is not installed on this device.")
                    is AppLaunchOutcome.Failed -> ExecutionResult(false, outcome.reason)
                }
            }

            CommandActionType.SEARCH -> {
                contextManager.updateTargetEntity(step.value)
                when (appHint) {
                    "instagram" -> instagramAutomation.searchAndOpenProfile(step.value)
                    "whatsapp" -> whatsAppAutomation.searchAndOpenChat(step.value)
                    "youtube" -> youTubeAutomation.searchVideos(step.value)
                    "chrome" -> if (prefs.webSearchEnabled) browserAutomation.searchGoogle(step.value)
                    else ExecutionResult(false, "Web search is turned off in Settings.")
                    else -> if (prefs.webSearchEnabled) browserAutomation.searchGoogle(step.value)
                    else ExecutionResult(false, "Web search is turned off in Settings.")
                }
            }

            CommandActionType.OPEN_PROFILE -> {
                contextManager.updateActiveApp("instagram")
                if (step.value == "self") {
                    instagramAutomation.openMyProfile()
                } else {
                    contextManager.updateTargetEntity(step.value)
                    val currentTextMatch = accessibility?.findNodeByText(step.value) != null
                    if (currentTextMatch) ExecutionResult(true, "Profile found for ${step.value}.")
                    else instagramAutomation.searchAndOpenProfile(step.value)
                }
            }

            CommandActionType.FOLLOW_USER -> {
                val target = step.value.ifBlank { contextManager.context.value.lastTargetEntity.orEmpty() }
                if (target.isBlank()) {
                    ExecutionResult(false, "Which profile should I follow?")
                } else if (!prefs.requireConfirmationForSocialAndMessaging) {
                    instagramAutomation.executeConfirmedFollow(target)
                } else {
                    instagramAutomation.prepareFollowUser(target)
                }
            }

            CommandActionType.OPEN_REELS -> {
                contextManager.updateActiveApp("instagram")
                instagramAutomation.openReels()
            }

            CommandActionType.NEXT_REEL -> instagramAutomation.nextReel()
            CommandActionType.PREVIOUS_REEL -> instagramAutomation.previousReel()
            CommandActionType.OPEN_COMMENTS -> instagramAutomation.openComments()

            CommandActionType.OPEN_CHAT -> {
                contextManager.updateActiveApp("whatsapp")
                contextManager.updateTargetEntity(step.value)
                whatsAppAutomation.searchAndOpenChat(step.value)
            }

            CommandActionType.SEND_MESSAGE -> {
                contextManager.updateActiveApp("whatsapp")
                contextManager.updateTargetEntity(step.value)
                contextManager.updateComposedMessage(step.secondaryValue)
                if (!prefs.requireConfirmationForSocialAndMessaging) {
                    whatsAppAutomation.executeConfirmedSend("${step.value}|${step.secondaryValue}")
                } else {
                    whatsAppAutomation.composeMessageForConfirmation(step.value, step.secondaryValue)
                }
            }

            CommandActionType.PLAY_FIRST_RESULT -> youTubeAutomation.playFirstResult()
            CommandActionType.PAUSE_MEDIA -> youTubeAutomation.pauseMedia()
            CommandActionType.RESUME_MEDIA -> youTubeAutomation.resumeMedia()
            CommandActionType.NEXT_TRACK -> youTubeAutomation.nextVideo()
            CommandActionType.PREVIOUS_TRACK -> youTubeAutomation.previousVideo()
            CommandActionType.SKIP_FORWARD -> youTubeAutomation.skipForward10Seconds()
            CommandActionType.OPEN_WEBSITE -> browserAutomation.openWebsite(step.value)
            CommandActionType.SEARCH_WEB -> if (prefs.webSearchEnabled) {
                browserAutomation.searchGoogle(step.value)
            } else {
                ExecutionResult(false, "Web search is turned off in Settings -> Preferences.")
            }

            CommandActionType.CLICK_TEXT -> {
                val svc = accessibility ?: return noAccessibilityResult()
                val node = svc.findNodeFuzzy(step.value) ?: svc.findNodeByDescription(step.value)
                    ?: return ExecutionResult(false, "I couldn't find \"${step.value}\" on the screen.")
                if (svc.clickElement(node)) ExecutionResult(true, "Tapped ${step.value}.")
                else ExecutionResult(false, "Unable to tap ${step.value}.")
            }

            CommandActionType.READ_SCREEN -> {
                val svc = accessibility ?: return noAccessibilityResult()
                ExecutionResult(true, svc.readScreenSummary())
            }

            CommandActionType.LIST_BUTTONS -> {
                val svc = accessibility ?: return noAccessibilityResult()
                val labels = svc.listInteractiveLabels()
                if (labels.isEmpty()) ExecutionResult(true, "No labeled interactive buttons detected.")
                else ExecutionResult(true, "Interactive controls: ${labels.joinToString(", ")}.")
            }

            CommandActionType.TOGGLE_FLOATING_HUD -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (step.value == "on") {
                    svc.showFloatingHud()
                    ExecutionResult(true, "Floating JARVIS HUD enabled.")
                } else {
                    svc.hideFloatingHud()
                    ExecutionResult(true, "Floating JARVIS HUD hidden.")
                }
            }

            CommandActionType.LIKE_MEDIA -> youTubeAutomation.likeCurrentVideo()
            CommandActionType.TOGGLE_FULLSCREEN -> youTubeAutomation.toggleFullscreen()
            CommandActionType.TOGGLE_CAPTIONS -> youTubeAutomation.toggleCaptions()
            CommandActionType.SUBSCRIBE_CHANNEL -> ExecutionResult(false, "Say 'Click Subscribe' to tap the subscribe button directly.")

            CommandActionType.LONG_CLICK_TEXT -> {
                val svc = accessibility ?: return noAccessibilityResult()
                val node = svc.findNodeByText(step.value)
                    ?: return ExecutionResult(false, "I couldn't find \"${step.value}\" to long press.")
                if (svc.longClickElement(node)) ExecutionResult(true, "Long-pressed ${step.value}.")
                else ExecutionResult(false, "Unable to long-press ${step.value}.")
            }

            CommandActionType.TYPE_TEXT -> {
                val svc = accessibility ?: return noAccessibilityResult()
                contextManager.updateComposedMessage(step.value)
                if (svc.typeText(null, step.value)) ExecutionResult(true, "Typed: ${step.value}")
                else ExecutionResult(false, "No active text input field found on screen.")
            }

            CommandActionType.SELECT_ALL -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.selectAllText()) ExecutionResult(true, "Selected all text.")
                else ExecutionResult(false, "No editable field found.")
            }

            CommandActionType.CLEAR_TEXT -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.clearText()) ExecutionResult(true, "Text cleared.")
                else ExecutionResult(false, "No editable field found.")
            }

            CommandActionType.DELETE_LAST_WORD -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.deleteLastWord()) ExecutionResult(true, "Deleted last word.")
                else ExecutionResult(false, "Couldn't delete last word.")
            }

            CommandActionType.START_TYPING -> {
                contextManager.setTypingMode(true)
                ExecutionResult(true, "Dictation typing mode active. Speak your text, or say 'Stop typing'.")
            }

            CommandActionType.STOP_TYPING -> {
                contextManager.setTypingMode(false)
                ExecutionResult(true, "Typing mode stopped.")
            }

            CommandActionType.SCROLL_DOWN -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.scrollDown()) ExecutionResult(true, "Scrolled down.")
                else ExecutionResult(false, "Unable to scroll down.")
            }

            CommandActionType.SCROLL_UP -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.scrollUp()) ExecutionResult(true, "Scrolled up.")
                else ExecutionResult(false, "Unable to scroll up.")
            }

            CommandActionType.SWIPE_LEFT -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.performSwipe("left")) ExecutionResult(true, "Swiped left.")
                else ExecutionResult(false, "Unable to swipe left.")
            }

            CommandActionType.SWIPE_RIGHT -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.performSwipe("right")) ExecutionResult(true, "Swiped right.")
                else ExecutionResult(false, "Unable to swipe right.")
            }

            CommandActionType.GO_BACK -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.goBack()) ExecutionResult(true, "Navigated back.")
                else ExecutionResult(false, "Could not go back.")
            }

            CommandActionType.GO_HOME -> {
                val svc = accessibility ?: return noAccessibilityResult()
                if (svc.goHome()) ExecutionResult(true, "Navigated to home screen.")
                else ExecutionResult(false, "Could not go home.")
            }

            CommandActionType.OPEN_RECENTS -> systemController.openRecents()
            CommandActionType.OPEN_NOTIFICATIONS -> systemController.openNotifications()

            CommandActionType.SHOW_NUMBERS -> {
                val svc = accessibility ?: return noAccessibilityResult()
                val count = svc.showNumbers()
                if (count > 0) ExecutionResult(true, "Showing $count numbered controls. Say 'Tap' and a number.")
                else ExecutionResult(false, "No interactive elements detected on this screen.")
            }

            CommandActionType.HIDE_NUMBERS -> {
                accessibility?.hideNumbers()
                ExecutionResult(true, "Number overlays hidden.")
            }

            CommandActionType.TAP_NUMBER -> {
                val svc = accessibility ?: return noAccessibilityResult()
                val num = step.value.toIntOrNull() ?: return ExecutionResult(false, "Invalid overlay number.")
                if (svc.tapNumber(num)) ExecutionResult(true, "Tapped number $num.")
                else ExecutionResult(false, "Overlay number $num is not available.")
            }

            CommandActionType.SHOW_GRID -> {
                val svc = accessibility ?: return noAccessibilityResult()
                svc.showGrid()
                ExecutionResult(true, "Grid overlay displayed. Say 'Tap' and a cell number from 1 to 12.")
            }

            CommandActionType.HIDE_GRID -> {
                accessibility?.hideGrid()
                ExecutionResult(true, "Grid overlay hidden.")
            }

            CommandActionType.VOLUME_UP -> systemController.increaseVolume()
            CommandActionType.VOLUME_DOWN -> systemController.decreaseVolume()
            CommandActionType.VOLUME_SET -> systemController.setVolumePercent(step.value.toIntOrNull() ?: 50)
            CommandActionType.VOLUME_MUTE -> systemController.muteVolume()
            CommandActionType.FLASHLIGHT_ON -> systemController.setFlashlight(true)
            CommandActionType.FLASHLIGHT_OFF -> systemController.setFlashlight(false)
            CommandActionType.BRIGHTNESS_ADJUST -> systemController.adjustBrightness(step.value)
            CommandActionType.OPEN_WIFI_SETTINGS -> systemController.openWifiSettings()
            CommandActionType.OPEN_BLUETOOTH_SETTINGS -> systemController.openBluetoothSettings()
            CommandActionType.OPEN_MOBILE_DATA_SETTINGS -> systemController.openMobileDataSettings()
            CommandActionType.OPEN_BATTERY_SETTINGS -> systemController.openBatterySettings()
            CommandActionType.GET_BATTERY_LEVEL -> systemController.getBatteryStatus()
            CommandActionType.TELL_TIME -> systemController.tellCurrentTime()
            CommandActionType.TELL_DATE -> systemController.tellCurrentDate()
            CommandActionType.OPEN_CAMERA -> systemController.openCamera()
            CommandActionType.SET_ALARM -> systemController.setAlarm(
                hour = step.value.toIntOrNull() ?: 7,
                minute = step.secondaryValue.toIntOrNull() ?: 0,
            )
            CommandActionType.START_TIMER -> systemController.startTimer(step.value.toIntOrNull() ?: 60)
            CommandActionType.DIAL_NUMBER -> systemController.openDialer(step.value)
            CommandActionType.SEND_SMS_DRAFT -> systemController.openSmsComposer(step.value, step.secondaryValue)
            CommandActionType.SET_RINGER_MODE -> systemController.setRingerMode(step.value)
            CommandActionType.CALCULATE_MATH -> systemController.calculateMathExpression(step.value)
            CommandActionType.READ_CLIPBOARD -> systemController.readClipboard()

            CommandActionType.UNKNOWN -> ExecutionResult(
                false,
                "I didn't recognize that command. Check Supported Commands to see all available phrases.",
            )
        }
    }

    private suspend fun executeCustomRoutine(commandId: Long): ExecutionResult {
        val entity = repository.getEnabledCustomCommands().firstOrNull { it.id == commandId }
            ?: return ExecutionResult(false, "Custom command not found.")
        val actions = repository.decodeActions(entity.actionsJson)
        if (actions.isEmpty()) return ExecutionResult(false, "This custom routine has no actions configured.")

        for (action in actions) {
            if (stopRequested) return ExecutionResult(false, "Custom routine cancelled.")
            when (action.type) {
                CustomActionType.OPEN_APP -> appLauncher.launchAppByName(action.parameter)
                CustomActionType.SET_MEDIA_VOLUME -> systemController.setVolumePercent(action.parameter.toIntOrNull() ?: 50)
                CustomActionType.ADJUST_VOLUME -> when (action.parameter.lowercase()) {
                    "up" -> systemController.increaseVolume()
                    "down" -> systemController.decreaseVolume()
                    else -> systemController.muteVolume()
                }
                CustomActionType.TOGGLE_FLASHLIGHT -> systemController.setFlashlight(action.parameter.equals("on", true))
                CustomActionType.OPEN_WEBSITE -> browserAutomation.openWebsite(action.parameter)
                CustomActionType.OPEN_SETTINGS_PANEL -> when (action.parameter.lowercase()) {
                    "wifi" -> systemController.openWifiSettings()
                    "bluetooth" -> systemController.openBluetoothSettings()
                    else -> systemController.openBatterySettings()
                }
                CustomActionType.SCROLL -> {
                    val svc = JarvisAccessibilityService.instance
                    if (action.parameter.equals("up", true)) svc?.scrollUp() else svc?.scrollDown()
                }
                CustomActionType.WAIT_SECONDS -> delay((action.parameter.toLongOrNull() ?: 1L).coerceIn(1L, 10L) * 1000L)
            }
            delay(250)
        }
        repository.markCustomCommandUsed(entity.id)
        return ExecutionResult(true, "Executed routine: ${entity.triggerPhrase}.")
    }

    private fun noAccessibilityResult() = ExecutionResult(
        false,
        "JARVIS Accessibility Service is not enabled. Open Accessibility Settings to turn it on.",
    )
}
