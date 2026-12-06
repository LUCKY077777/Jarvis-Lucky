package com.lucky.jarvis.ui.navigation

import kotlinx.serialization.Serializable

sealed interface JarvisRoute {
    @Serializable data object Splash : JarvisRoute
    @Serializable data object Welcome : JarvisRoute
    @Serializable data object Onboarding : JarvisRoute
    @Serializable data class PermissionSetup(val fromSetup: Boolean = false) : JarvisRoute
    @Serializable data class OfflineModelSetup(val fromSetup: Boolean = false) : JarvisRoute
    @Serializable data object Dashboard : JarvisRoute
    @Serializable data object VoiceCommand : JarvisRoute
    @Serializable data object SupportedCommands : JarvisRoute
    @Serializable data object CustomCommands : JarvisRoute
    @Serializable data object AppShortcuts : JarvisRoute
    @Serializable data object VoiceSettings : JarvisRoute
    @Serializable data object WakeWordSettings : JarvisRoute
    @Serializable data object AccessibilitySettings : JarvisRoute
    @Serializable data object CommandHistory : JarvisRoute
    @Serializable data object PrivacySecurity : JarvisRoute
    @Serializable data object About : JarvisRoute
}
