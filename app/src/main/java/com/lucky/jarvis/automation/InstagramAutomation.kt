package com.lucky.jarvis.automation

import com.lucky.jarvis.accessibility.AccessibilityNodeFinder
import com.lucky.jarvis.accessibility.JarvisAccessibilityService
import com.lucky.jarvis.domain.model.CommandActionType
import com.lucky.jarvis.domain.model.CommandStep
import com.lucky.jarvis.domain.model.ExecutionResult
import com.lucky.jarvis.domain.model.PendingConfirmation
import kotlinx.coroutines.delay
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstagramAutomation @Inject constructor(
    private val appLauncher: AppLauncher,
) {
    companion object {
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
    }

    fun isInstalled(): Boolean = appLauncher.isPackageInstalled(INSTAGRAM_PACKAGE)

    suspend fun openInstagram(): ExecutionResult {
        if (!isInstalled()) {
            return ExecutionResult(false, "Instagram is not installed on this device.")
        }
        return when (val res = appLauncher.launchPackage(INSTAGRAM_PACKAGE, "Instagram")) {
            is AppLaunchOutcome.Launched -> {
                waitForInstagramForeground()
                ExecutionResult(true, "Instagram opened.")
            }
            is AppLaunchOutcome.NotInstalled -> ExecutionResult(false, "Instagram is not installed.")
            is AppLaunchOutcome.Failed -> ExecutionResult(false, res.reason)
            is AppLaunchOutcome.Ambiguous -> ExecutionResult(false, "Multiple Instagram apps found.")
        }
    }

    suspend fun openMyProfile(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to navigate inside Instagram.")
        if (!isInstalled()) return ExecutionResult(false, "Instagram is not installed.")
        if (service.getCurrentPackage() != INSTAGRAM_PACKAGE) {
            appLauncher.launchPackage(INSTAGRAM_PACKAGE, "Instagram")
            waitForInstagramForeground()
        }
        val profileTab = service.waitForElement(2500L) {
            service.findNodeByDescription("Profile") ?: service.findNodeByText("Profile", exact = true)
        } ?: return ExecutionResult(false, "I couldn't locate the Profile tab on Instagram.")

        val clicked = service.clickElement(profileTab)
        return if (clicked) ExecutionResult(true, "Opened your Instagram profile.")
        else ExecutionResult(false, "Could not tap the Profile tab.")
    }

    suspend fun searchAndOpenProfile(rawUsername: String): ExecutionResult {
        val username = rawUsername.trim().removePrefix("@").lowercase()
        if (username.isBlank()) {
            return ExecutionResult(false, "Please specify a username to search.")
        }
        if (!isInstalled()) return ExecutionResult(false, "Instagram is not installed.")

        val service = JarvisAccessibilityService.instance
        if (service == null) {
            // Supported deep link fallback when AccessibilityService isn't enabled yet
            val opened = appLauncher.openDeepLink("https://www.instagram.com/$username/", INSTAGRAM_PACKAGE)
            return if (opened) {
                ExecutionResult(
                    true,
                    "Opened Instagram profile link for $username. Enable Accessibility Service for automated search and confirmation.",
                )
            } else {
                ExecutionResult(false, "Enable JARVIS Accessibility Service to search Instagram.")
            }
        }

        if (service.getCurrentPackage() != INSTAGRAM_PACKAGE) {
            appLauncher.launchPackage(INSTAGRAM_PACKAGE, "Instagram")
            if (!waitForInstagramForeground()) {
                return ExecutionResult(false, "Instagram did not come to foreground in time.")
            }
        }

        // Locate Search tab / Search and explore button via accessible descriptors
        val searchTab = service.waitForElement(3000L) {
            service.findNodeByDescription("Search and explore")
                ?: service.findNodeByDescription("Search")
                ?: service.findNodeByText("Search", exact = true)
        }
        if (searchTab != null) {
            service.clickElement(searchTab)
            delay(450)
        }

        // Tap search input if needed and enter username
        val editField = service.waitForElement(2500L) {
            service.findEditableField("search") ?: service.findEditableField()
        } ?: run {
            // Sometimes Search bar is a clickable TextView before becoming EditText
            service.findNodeByText("Search")?.let { service.clickElement(it) }
            delay(350)
            service.findEditableField()
        }

        if (editField == null) {
            // Deep link fallback if Instagram layout changed
            val deepLinked = appLauncher.openDeepLink("https://www.instagram.com/$username/", INSTAGRAM_PACKAGE)
            return if (deepLinked) {
                delay(1200)
                verifyProfileVisible(service, username)
            } else {
                ExecutionResult(false, "I couldn't locate Instagram's search field.")
            }
        }

        val typed = service.typeText(editField, username)
        if (!typed) {
            return ExecutionResult(false, "Could not enter $username into Instagram search.")
        }

        delay(1400)
        val root = service.rootInActiveWindow
        val exactNodes = AccessibilityNodeFinder.findAllNodesByText(root, username)
            .filter {
                val t = it.text?.toString()?.trim()?.lowercase()
                t == username || t == "@$username"
            }

        if (exactNodes.isEmpty()) {
            // Check partial matches for multiple accounts clarification
            val partialMatches = AccessibilityNodeFinder.findAllNodesByText(root, username)
                .mapNotNull { it.text?.toString()?.trim() }
                .distinct()
            return if (partialMatches.size > 1) {
                ExecutionResult(
                    success = false,
                    message = "I found multiple matching accounts: ${partialMatches.take(3).joinToString(", ")}. Which one should I open?",
                    requiresClarification = "Which Instagram account should I open?",
                )
            } else {
                ExecutionResult(false, "I couldn't find an exact Instagram profile for $username.")
            }
        }

        val opened = service.clickElement(exactNodes.first())
        if (!opened) {
            return ExecutionResult(false, "Found $username but could not open the profile.")
        }

        delay(1200)
        return verifyProfileVisible(service, username)
    }

    suspend fun prepareFollowUser(username: String): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to inspect profile follow status.")

        if (service.getCurrentPackage() != INSTAGRAM_PACKAGE) {
            val searchOutcome = searchAndOpenProfile(username)
            if (!searchOutcome.success) return searchOutcome
        }

        // Check current follow status first
        val alreadyFollowing = service.findNodeByText("Following", exact = true)
        if (alreadyFollowing != null) {
            return ExecutionResult(true, "You are already following $username.")
        }
        val alreadyRequested = service.findNodeByText("Requested", exact = true)
        if (alreadyRequested != null) {
            return ExecutionResult(true, "A follow request has already been sent to $username.")
        }

        val followButton = service.findNodeByText("Follow", exact = true)
            ?: service.findNodeByText("Follow Back", exact = true)
            ?: return ExecutionResult(false, "I couldn't find a Follow button on this profile.")

        val targetName = username.ifBlank { "this account" }
        val prompt = "Do you want me to follow $targetName?"
        return ExecutionResult(
            success = true,
            message = prompt,
            requiresConfirmation = PendingConfirmation(
                id = UUID.randomUUID().toString(),
                prompt = prompt,
                summary = "Follow @$targetName on Instagram",
                targetApp = "instagram",
                pendingSteps = listOf(CommandStep(CommandActionType.FOLLOW_USER, targetName)),
            ),
        )
    }

    suspend fun executeConfirmedFollow(username: String): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Accessibility Service disconnected.")

        val followBtn = service.findNodeByText("Follow", exact = true)
            ?: service.findNodeByText("Follow Back", exact = true)
            ?: return ExecutionResult(false, "Follow button is no longer visible.")

        val clicked = service.clickElement(followBtn)
        if (!clicked) return ExecutionResult(false, "Failed to tap Follow.")

        delay(900)
        val nowFollowing = service.findNodeByText("Following", exact = true)
        val nowRequested = service.findNodeByText("Requested", exact = true)
        return when {
            nowFollowing != null -> ExecutionResult(true, "Now following $username.")
            nowRequested != null -> ExecutionResult(true, "Follow request sent to private account $username.")
            else -> ExecutionResult(false, "Tapped Follow, but could not verify status change on screen.")
        }
    }

    suspend fun openReels(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to open Reels.")
        if (service.getCurrentPackage() != INSTAGRAM_PACKAGE) {
            appLauncher.launchPackage(INSTAGRAM_PACKAGE, "Instagram")
            waitForInstagramForeground()
        }
        val reelsTab = service.waitForElement(2500L) {
            service.findNodeByDescription("Reels") ?: service.findNodeByText("Reels", exact = true)
        } ?: return ExecutionResult(false, "Couldn't find the Reels tab.")

        return if (service.clickElement(reelsTab)) ExecutionResult(true, "Instagram Reels opened.")
        else ExecutionResult(false, "Could not open Reels.")
    }

    suspend fun nextReel(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Accessibility Service not enabled.")
        return if (service.performSwipe("up")) ExecutionResult(true, "Next reel.")
        else ExecutionResult(false, "Could not swipe to next reel.")
    }

    suspend fun previousReel(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Accessibility Service not enabled.")
        return if (service.performSwipe("down")) ExecutionResult(true, "Previous reel.")
        else ExecutionResult(false, "Could not swipe to previous reel.")
    }

    suspend fun openComments(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Accessibility Service not enabled.")
        val commentsBtn = service.findNodeByDescription("Comment")
            ?: service.findNodeByDescription("Comments")
            ?: service.findNodeByText("Comments")
            ?: return ExecutionResult(false, "Comments button not found on screen.")
        return if (service.clickElement(commentsBtn)) ExecutionResult(true, "Comments opened.")
        else ExecutionResult(false, "Could not open comments.")
    }

    private suspend fun waitForInstagramForeground(): Boolean {
        val service = JarvisAccessibilityService.instance ?: return false
        val deadline = System.currentTimeMillis() + 4500L
        while (System.currentTimeMillis() < deadline) {
            if (service.getCurrentPackage() == INSTAGRAM_PACKAGE) {
                delay(400)
                return true
            }
            delay(200)
        }
        return false
    }

    private fun verifyProfileVisible(service: JarvisAccessibilityService, username: String): ExecutionResult {
        val texts = service.getVisibleScreenTexts().map { it.lowercase() }
        val userMatch = texts.any { it.contains(username) }
        val hasProfileIndicators = texts.any {
            it == "follow" || it == "following" || it == "requested" || it == "message" || it.contains("posts")
        }
        return if (userMatch && hasProfileIndicators) {
            ExecutionResult(true, "Profile found and verified for $username.")
        } else if (userMatch) {
            ExecutionResult(true, "Opened search result for $username.")
        } else {
            ExecutionResult(false, "Could not verify $username on the opened screen.")
        }
    }
}
