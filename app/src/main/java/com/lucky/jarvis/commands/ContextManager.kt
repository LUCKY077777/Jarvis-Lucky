package com.lucky.jarvis.commands

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ConversationContext(
    val activeApplication: String? = null,
    val previousApplication: String? = null,
    val lastTargetEntity: String? = null,
    val selectedItem: String? = null,
    val selectedIndex: Int = -1,
    val visibleList: List<String> = emptyList(),
    val lastComposedMessage: String? = null,
    val lastDictationBefore: String? = null,
    val lastDictationAfter: String? = null,
    val unfinishedTask: String? = null,
    val lastScreenSummary: String? = null,
    val isTypingMode: Boolean = false,
    val isPrivateSession: Boolean = false,
    val isScreenLocked: Boolean = false,
    val lastUpdatedMs: Long = 0L,
)

@Singleton
class ContextManager @Inject constructor() {
    private var clockMs: () -> Long = { System.currentTimeMillis() }

    private val _context = MutableStateFlow(ConversationContext())
    val context: StateFlow<ConversationContext> = _context.asStateFlow()

    fun setClockForTesting(clock: () -> Long) {
        clockMs = clock
    }

    fun updateActiveApp(app: String?) {
        val normalized = app?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return
        val current = _context.value
        val nextPrevious = if (current.activeApplication != null && current.activeApplication != normalized) {
            current.activeApplication
        } else {
            current.previousApplication
        }
        _context.value = current.copy(
            activeApplication = normalized,
            previousApplication = nextPrevious,
            lastUpdatedMs = clockMs(),
        )
    }

    fun swapToPreviousApp(): String? {
        val current = _context.value
        val prev = current.previousApplication ?: return null
        _context.value = current.copy(
            activeApplication = prev,
            previousApplication = current.activeApplication,
            lastUpdatedMs = clockMs(),
        )
        return prev
    }

    fun updateTargetEntity(entity: String?) {
        if (!entity.isNullOrBlank()) {
            _context.value = _context.value.copy(
                lastTargetEntity = entity.trim(),
                selectedItem = entity.trim(),
                lastUpdatedMs = clockMs(),
            )
        }
    }

    fun updateVisibleList(items: List<String>, selectedIdx: Int = -1) {
        _context.value = _context.value.copy(
            visibleList = items.take(25),
            selectedIndex = selectedIdx,
            selectedItem = items.getOrNull(selectedIdx) ?: _context.value.selectedItem,
            lastUpdatedMs = clockMs(),
        )
    }

    fun selectNextVisibleItem(): String? {
        val current = _context.value
        if (current.visibleList.isEmpty()) return null
        val nextIdx = (current.selectedIndex + 1).coerceIn(0, current.visibleList.lastIndex)
        val item = current.visibleList[nextIdx]
        _context.value = current.copy(
            selectedIndex = nextIdx,
            selectedItem = item,
            lastTargetEntity = item,
            lastUpdatedMs = clockMs(),
        )
        return item
    }

    fun updateComposedMessage(message: String?) {
        val current = _context.value
        _context.value = current.copy(
            lastDictationBefore = current.lastComposedMessage,
            lastDictationAfter = message,
            lastComposedMessage = message,
            lastUpdatedMs = clockMs(),
        )
    }

    fun undoLastDictation(): String? {
        val current = _context.value
        val previous = current.lastDictationBefore ?: return null
        _context.value = current.copy(
            lastComposedMessage = previous,
            lastDictationAfter = previous,
            lastDictationBefore = null,
            lastUpdatedMs = clockMs(),
        )
        return previous
    }

    fun updateUnfinishedTask(task: String?) {
        _context.value = _context.value.copy(
            unfinishedTask = task,
            lastUpdatedMs = clockMs(),
        )
    }

    fun updateLastScreenSummary(summary: String?) {
        _context.value = _context.value.copy(
            lastScreenSummary = summary,
            lastUpdatedMs = clockMs(),
        )
    }

    fun setTypingMode(enabled: Boolean) {
        _context.value = _context.value.copy(
            isTypingMode = enabled,
            lastUpdatedMs = clockMs(),
        )
    }

    fun setPrivateSession(enabled: Boolean) {
        _context.value = _context.value.copy(
            isPrivateSession = enabled,
            lastUpdatedMs = clockMs(),
        )
    }

    fun onDeviceLocked() {
        _context.value = ConversationContext(
            isPrivateSession = _context.value.isPrivateSession,
            isScreenLocked = true,
            lastUpdatedMs = 0L,
        )
    }

    fun onDeviceUnlocked() {
        _context.value = _context.value.copy(isScreenLocked = false)
    }

    fun isContextFresh(maxAgeMs: Long = 180_000L): Boolean {
        val ts = _context.value.lastUpdatedMs
        if (ts == 0L) return false
        return (clockMs() - ts) <= maxAgeMs
    }

    fun expireIfStale(maxAgeMs: Long = 180_000L) {
        if (!isContextFresh(maxAgeMs)) {
            val priv = _context.value.isPrivateSession
            _context.value = ConversationContext(isPrivateSession = priv)
        }
    }

    fun reset() {
        _context.value = ConversationContext()
    }
}
