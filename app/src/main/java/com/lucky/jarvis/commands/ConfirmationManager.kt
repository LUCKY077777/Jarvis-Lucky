package com.lucky.jarvis.commands

import com.lucky.jarvis.domain.model.PendingConfirmation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConfirmationManager @Inject constructor() {
    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    fun setPending(confirmation: PendingConfirmation) {
        _pendingConfirmation.value = confirmation
    }

    fun consumePending(): PendingConfirmation? {
        val current = _pendingConfirmation.value
        _pendingConfirmation.value = null
        return current
    }

    fun clear() {
        _pendingConfirmation.value = null
    }

    fun hasPending(): Boolean = _pendingConfirmation.value != null
}
