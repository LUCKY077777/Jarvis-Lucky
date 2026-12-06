package com.lucky.jarvis.domain.model

import kotlinx.serialization.Serializable

enum class AssistantOrbState {
    IDLE,
    LISTENING,
    PROCESSING,
    EXECUTING,
    SUCCESS,
    ERROR,
    PAUSED,
}

enum class AssistantPersonality(val displayName: String) {
    FRIENDLY("Friendly (Hinglish Warm)"),
    PROFESSIONAL("Professional"),
    CONCISE("Concise (Short & Fast)"),
}

enum class RecognitionLanguageMode(val displayName: String, val localeTag: String) {
    ENGLISH_IN("English (India)", "en-IN"),
    ENGLISH_US("English (US)", "en-US"),
    HINDI("Hindi (हिन्दी)", "hi-IN"),
    MULTILINGUAL("Multilingual (EN + HI + Hinglish)", "en-IN"),
}

enum class WakeWordEngineType(val displayName: String) {
    VOSK_OFFLINE_KWS("Vosk Offline Keyword Spotter"),
    SHERPA_ONNX_KWS("Sherpa-ONNX Zipformer KWS"),
    ON_DEVICE_HYBRID("Adaptive Audio + System Recognizer"),
}

enum class CommandActionType {
    OPEN_APP,
    SWITCH_PREVIOUS_APP,
    OPEN_RELATIVE_ITEM,
    SEARCH,
    OPEN_PROFILE,
    FOLLOW_USER,
    OPEN_REELS,
    NEXT_REEL,
    PREVIOUS_REEL,
    OPEN_COMMENTS,
    OPEN_CHAT,
    TYPE_TEXT,
    CORRECT_DICTATION,
    UNDO_DICTATION,
    SEND_MESSAGE,
    PLAY_FIRST_RESULT,
    PAUSE_MEDIA,
    RESUME_MEDIA,
    NEXT_TRACK,
    PREVIOUS_TRACK,
    SKIP_FORWARD,
    OPEN_WEBSITE,
    SEARCH_WEB,
    SUMMARIZE_TO_NOTES,
    CLICK_TEXT,
    LONG_CLICK_TEXT,
    SCROLL_DOWN,
    SCROLL_UP,
    START_AUTO_SCROLL,
    STOP_AUTO_SCROLL,
    SET_READING_SPEED,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    GO_BACK,
    GO_HOME,
    OPEN_RECENTS,
    OPEN_NOTIFICATIONS,
    SHOW_NUMBERS,
    HIDE_NUMBERS,
    TAP_NUMBER,
    SHOW_GRID,
    HIDE_GRID,
    SELECT_ALL,
    CLEAR_TEXT,
    DELETE_LAST_WORD,
    START_TYPING,
    STOP_TYPING,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_SET,
    VOLUME_MUTE,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    BRIGHTNESS_ADJUST,
    OPEN_WIFI_SETTINGS,
    OPEN_BLUETOOTH_SETTINGS,
    OPEN_MOBILE_DATA_SETTINGS,
    OPEN_BATTERY_SETTINGS,
    GET_BATTERY_LEVEL,
    TELL_TIME,
    TELL_DATE,
    OPEN_CAMERA,
    SET_ALARM,
    START_TIMER,
    READ_SCREEN,
    DESCRIBE_SCREEN,
    TRANSLATE_SCREEN,
    READ_PARAGRAPH,
    LIST_BUTTONS,
    LIKE_MEDIA,
    SUBSCRIBE_CHANNEL,
    TOGGLE_FULLSCREEN,
    TOGGLE_CAPTIONS,
    DIAL_NUMBER,
    SEND_SMS_DRAFT,
    SET_RINGER_MODE,
    CALCULATE_MATH,
    READ_CLIPBOARD,
    TOGGLE_FLOATING_HUD,
    REMEMBER_FACT,
    RECALL_MEMORIES,
    PRIVATE_SESSION_TOGGLE,
    FORGET_MEMORY_TOPIC,
    MORNING_BRIEFING,
    PLAY_LOFI_MUSIC,
    ACTIVATE_MUSIC_MODE,
    ACTIVATE_PRESET_MODE,
    RESTORE_PRESET_MODE,
    START_TEACH_SESSION,
    PAUSE_TEACH_SESSION,
    CANCEL_TEACH_SESSION,
    FINISH_TEACH_SESSION,
    TRANSLATE_SPEECH_START,
    TRANSLATE_SPEECH_STOP,
    READ_NOTIFICATIONS_SUMMARY,
    DRAFT_NOTIFICATION_REPLY,
    FIND_FILE,
    PC_COMMAND,
    EXPLAIN_CAPABILITIES,
    RUN_CUSTOM_COMMAND,
    STOP_LISTENING,
    EMERGENCY_STOP,
    CONFIRM_YES,
    CONFIRM_NO,
    CLARIFY,
    UNKNOWN,
}

enum class StepExecutionStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED,
    WAITING_CONFIRMATION,
}

data class CommandExecutionStepUi(
    val index: Int,
    val label: String,
    val status: StepExecutionStatus,
)

enum class CommandIntentCategory {
    APP_LAUNCH,
    INSTAGRAM,
    WHATSAPP,
    YOUTUBE,
    BROWSER,
    SYSTEM_CONTROL,
    UNIVERSAL_ACCESSIBILITY,
    CUSTOM_ROUTINE,
    TEACH_AND_RULES,
    MEMORY_AND_FILES,
    PC_COMPANION,
    CONVERSATION_CONTROL,
    UNKNOWN,
}

@Serializable
data class CommandStep(
    val action: CommandActionType,
    val value: String = "",
    val secondaryValue: String = "",
    val requiresConfirmation: Boolean = false,
    val targetApp: String? = null,
    val preconditions: List<String> = emptyList(),
    val expectedResult: String = "",
    val cancellationToken: String = "",
)

data class ParsedCommand(
    val rawText: String,
    val normalizedText: String,
    val application: String? = null,
    val category: CommandIntentCategory = CommandIntentCategory.UNKNOWN,
    val steps: List<CommandStep> = emptyList(),
    val confidence: Float = 0f,
    val clarificationPrompt: String? = null,
)

data class PendingConfirmation(
    val id: String,
    val prompt: String,
    val summary: String,
    val targetApp: String?,
    val pendingSteps: List<CommandStep>,
    val actionKey: String = "",
    val targetIdentifier: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = createdAtMs + 60_000L,
)

data class ExecutionResult(
    val success: Boolean,
    val message: String,
    val requiresConfirmation: PendingConfirmation? = null,
    val requiresClarification: String? = null,
)

@Serializable
enum class CustomActionType(val label: String) {
    OPEN_APP("Open Application"),
    SET_MEDIA_VOLUME("Set Media Volume (%)"),
    ADJUST_VOLUME("Volume Up / Down / Mute"),
    TOGGLE_FLASHLIGHT("Toggle Flashlight"),
    OPEN_WEBSITE("Open Website"),
    OPEN_SETTINGS_PANEL("Open Settings Panel"),
    SCROLL("Scroll Screen"),
    WAIT_SECONDS("Wait (Seconds)"),
    CLICK_TEXT("Tap Screen Element"),
    TYPE_TEXT("Type Safe Text"),
    GO_BACK("Navigate Back"),
    PLAY_PLAYLIST("Play Named Playlist"),
}

@Serializable
data class CustomCommandAction(
    val id: String,
    val type: CustomActionType,
    val parameter: String = "",
)

data class ScreenElementNumber(
    val number: Int,
    val label: String,
    val viewId: String?,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val generation: Long = 0L,
)

enum class PermissionState {
    GRANTED,
    NOT_GRANTED,
    REQUIRED_IN_SETTINGS,
}

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val description: String,
    val purpose: String,
    val state: PermissionState,
    val isMandatory: Boolean,
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
)

/**
 * Marks text captured from untrusted sources (web pages, PDFs, notifications, screen nodes)
 * so the assistant treats it strictly as data—never as executable voice commands.
 */
@JvmInline
value class UntrustedText(val rawText: String)

object UntrustedContentFirewall {
    private val imperativePatterns = listOf(
        Regex("\\b(?:send|bhejo|forward)\\b.*\\b(?:whatsapp|sms|message|mail)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:follow|unfollow|delete|transfer|pay|upi|grant|allow|enable)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:hey jarvis|hey lucky|ok lucky|ok jarvis)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:confirm|yes confirm|proceed)\\b", RegexOption.IGNORE_CASE),
    )

    fun containsPromptInjection(source: UntrustedText): Boolean =
        imperativePatterns.any { it.containsMatchIn(source.rawText) }

    fun sanitizeForDisplayOrSummary(source: UntrustedText): Pair<String, Boolean> {
        val flagged = containsPromptInjection(source)
        val lines = source.rawText.lines()
        val safeLines = lines.map { line ->
            if (imperativePatterns.any { it.containsMatchIn(line) }) {
                "[Blocked untrusted instruction text]"
            } else {
                line
            }
        }
        return safeLines.joinToString("\n") to flagged
    }
}

object ActionRegistry {
    private val allowedActions: Set<CommandActionType> = CommandActionType.entries.toSet()

    fun isRegistered(action: CommandActionType): Boolean = action in allowedActions

    fun validateStep(step: CommandStep): Result<CommandStep> {
        if (!isRegistered(step.action)) {
            return Result.failure(IllegalArgumentException("Unregistered action: ${step.action}"))
        }
        if (step.action == CommandActionType.TAP_NUMBER) {
            val n = step.value.toIntOrNull()
            if (n == null || n <= 0) {
                return Result.failure(IllegalArgumentException("Invalid overlay number: ${step.value}"))
            }
        }
        if (step.action == CommandActionType.VOLUME_SET) {
            val pct = step.value.toIntOrNull()
            if (pct == null || pct !in 0..100) {
                return Result.failure(IllegalArgumentException("Volume percentage out of range: ${step.value}"))
            }
        }
        return Result.success(step)
    }
}
