package com.lucky.jarvis.commands

import com.lucky.jarvis.domain.model.PendingConfirmation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed class ConfirmationValidationResult {
    data class Valid(val confirmation: PendingConfirmation) : ConfirmationValidationResult()
    data object Missing : ConfirmationValidationResult()
    data object Expired : ConfirmationValidationResult()
    data class TargetMismatch(val expected: String, val actual: String) : ConfirmationValidationResult()
}

@Singleton
class ConfirmationManager @Inject constructor() {
    private var clockMs: () -> Long = { System.currentTimeMillis() }

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    fun setClockForTesting(clock: () -> Long) {
        clockMs = clock
    }

    fun setPending(confirmation: PendingConfirmation) {
        val now = clockMs()
        val bounded = if (confirmation.expiresAtMs <= confirmation.createdAtMs) {
            confirmation.copy(expiresAtMs = now + 60_000L)
        } else {
            confirmation
        }
        _pendingConfirmation.value = bounded
    }

    fun consumePendingIfValid(
        expectedActionKey: String? = null,
        currentTargetIdentifier: String? = null,
    ): ConfirmationValidationResult {
        val current = _pendingConfirmation.value ?: return ConfirmationValidationResult.Missing
        _pendingConfirmation.value = null

        if (clockMs() > current.expiresAtMs) {
            return ConfirmationValidationResult.Expired
        }
        if (!expectedActionKey.isNullOrBlank() &&
            current.actionKey.isNotBlank() &&
            !current.actionKey.equals(expectedActionKey, ignoreCase = true)
        ) {
            return ConfirmationValidationResult.TargetMismatch(current.actionKey, expectedActionKey)
        }
        if (!currentTargetIdentifier.isNullOrBlank() &&
            current.targetIdentifier.isNotBlank() &&
            !current.targetIdentifier.equals(currentTargetIdentifier.trim(), ignoreCase = true)
        ) {
            return ConfirmationValidationResult.TargetMismatch(current.targetIdentifier, currentTargetIdentifier)
        }
        return ConfirmationValidationResult.Valid(current)
    }

    fun consumePending(): PendingConfirmation? {
        return when (val res = consumePendingIfValid()) {
            is ConfirmationValidationResult.Valid -> res.confirmation
            else -> null
        }
    }

    fun clear() {
        _pendingConfirmation.value = null
    }

    fun hasPending(): Boolean {
        val current = _pendingConfirmation.value ?: return false
        if (clockMs() > current.expiresAtMs) {
            _pendingConfirmation.value = null
            return false
        }
        return true
    }
}
