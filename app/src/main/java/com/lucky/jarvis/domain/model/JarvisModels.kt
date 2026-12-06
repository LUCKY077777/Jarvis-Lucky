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
    SEARCH,
    OPEN_PROFILE,
    FOLLOW_USER,
    OPEN_REELS,
    NEXT_REEL,
    PREVIOUS_REEL,
    OPEN_COMMENTS,
    OPEN_CHAT,
    TYPE_TEXT,
    SEND_MESSAGE,
    PLAY_FIRST_RESULT,
    PAUSE_MEDIA,
    RESUME_MEDIA,
    NEXT_TRACK,
    PREVIOUS_TRACK,
    SKIP_FORWARD,
    OPEN_WEBSITE,
    SEARCH_WEB,
    CLICK_TEXT,
    LONG_CLICK_TEXT,
    SCROLL_DOWN,
    SCROLL_UP,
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
    RUN_CUSTOM_COMMAND,
    EMERGENCY_STOP,
    CONFIRM_YES,
    CONFIRM_NO,
    CLARIFY,
    UNKNOWN,
}

enum class CommandIntentCategory {
    APP_LAUNCH,
    INSTAGRAM,
    WHATSAPP,
    YOUTUBE,
    BROWSER,
    SYSTEM_CONTROL,
    UNIVERSAL_ACCESSIBILITY,
    CUSTOM_ROUTINE,
    CONVERSATION_CONTROL,
    UNKNOWN,
}

@Serializable
data class CommandStep(
    val action: CommandActionType,
    val value: String = "",
    val secondaryValue: String = "",
    val requiresConfirmation: Boolean = false,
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
    val createdAtMs: Long = System.currentTimeMillis(),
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
