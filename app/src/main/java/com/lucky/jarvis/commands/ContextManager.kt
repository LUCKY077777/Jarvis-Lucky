package com.lucky.jarvis.commands

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ConversationContext(
    val activeApplication: String? = null,
    val lastTargetEntity: String? = null,
    val lastComposedMessage: String? = null,
    val isTypingMode: Boolean = false,
    val lastUpdatedMs: Long = 0L,
)

@Singleton
class ContextManager @Inject constructor() {
    private val _context = MutableStateFlow(ConversationContext())
    val context: StateFlow<ConversationContext> = _context.asStateFlow()

    fun updateActiveApp(app: String?) {
        _context.value = _context.value.copy(
            activeApplication = app?.lowercase(),
            lastUpdatedMs = System.currentTimeMillis(),
        )
    }

    fun updateTargetEntity(entity: String?) {
        if (!entity.isNullOrBlank()) {
            _context.value = _context.value.copy(
                lastTargetEntity = entity.trim(),
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
    }

    fun updateComposedMessage(message: String?) {
        _context.value = _context.value.copy(
            lastComposedMessage = message,
            lastUpdatedMs = System.currentTimeMillis(),
        )
    }

    fun setTypingMode(enabled: Boolean) {
        _context.value = _context.value.copy(
            isTypingMode = enabled,
            lastUpdatedMs = System.currentTimeMillis(),
        )
    }

    fun isContextFresh(maxAgeMs: Long = 180_000L): Boolean =
        System.currentTimeMillis() - _context.value.lastUpdatedMs <= maxAgeMs

    fun reset() {
        _context.value = ConversationContext()
    }
}
