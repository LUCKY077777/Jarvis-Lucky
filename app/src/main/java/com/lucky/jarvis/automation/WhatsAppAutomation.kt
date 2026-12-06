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
class WhatsAppAutomation @Inject constructor(
    private val appLauncher: AppLauncher,
) {
    companion object {
        const val WHATSAPP_PACKAGE = "com.whatsapp"
    }

    fun isInstalled(): Boolean = appLauncher.isPackageInstalled(WHATSAPP_PACKAGE)

    suspend fun openWhatsApp(): ExecutionResult {
        if (!isInstalled()) return ExecutionResult(false, "WhatsApp is not installed on this device.")
        return when (val res = appLauncher.launchPackage(WHATSAPP_PACKAGE, "WhatsApp")) {
            is AppLaunchOutcome.Launched -> {
                waitForWhatsAppForeground()
                ExecutionResult(true, "WhatsApp opened.")
            }
            else -> ExecutionResult(false, "Unable to open WhatsApp.")
        }
    }

    suspend fun searchAndOpenChat(contactName: String): ExecutionResult {
        val contact = contactName.trim()
        if (contact.isBlank()) return ExecutionResult(false, "Please specify a contact name.")
        if (!isInstalled()) return ExecutionResult(false, "WhatsApp is not installed.")

        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to search WhatsApp chats.")

        if (service.getCurrentPackage() != WHATSAPP_PACKAGE) {
            appLauncher.launchPackage(WHATSAPP_PACKAGE, "WhatsApp")
            if (!waitForWhatsAppForeground()) {
                return ExecutionResult(false, "WhatsApp did not open in time.")
            }
        }

        val searchBtn = service.waitForElement(2500L) {
            service.findNodeByDescription("Search")
                ?: service.findNodeByText("Search")
        }
        if (searchBtn != null) {
            service.clickElement(searchBtn)
            delay(400)
        }

        val editField = service.waitForElement(2500L) { service.findEditableField() }
            ?: return ExecutionResult(false, "Couldn't locate WhatsApp search input.")

        if (!service.typeText(editField, contact)) {
            return ExecutionResult(false, "Could not type contact name.")
        }

        delay(1000)
        val matches = AccessibilityNodeFinder.findAllNodesByText(service.rootInActiveWindow, contact)
            .filter {
                val text = it.text?.toString()?.trim().orEmpty()
                text.isNotBlank() && !it.isEditable
            }

        if (matches.isEmpty()) {
            return ExecutionResult(false, "No WhatsApp contact found matching $contact.")
        }

        // Check for duplicate distinct contact names
        val distinctNames = matches.mapNotNull { it.text?.toString()?.trim() }.distinct()
        if (distinctNames.size > 1 && distinctNames.none { it.equals(contact, ignoreCase = true) }) {
            return ExecutionResult(
                success = false,
                message = "Multiple contacts match $contact: ${distinctNames.take(3).joinToString(", ")}. Please say the full name.",
                requiresClarification = "Which contact should I open?",
            )
        }

        val targetNode = matches.firstOrNull { it.text?.toString()?.equals(contact, ignoreCase = true) == true }
            ?: matches.first()

        val opened = service.clickElement(targetNode)
        delay(700)
        return if (opened) ExecutionResult(true, "Opened $contact's chat.")
        else ExecutionResult(false, "Found $contact, but couldn't open the chat.")
    }

    suspend fun composeMessageForConfirmation(recipient: String, message: String): ExecutionResult {
        if (message.isBlank()) return ExecutionResult(false, "What message would you like me to type?")
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable JARVIS Accessibility Service to compose WhatsApp messages.")

        if (recipient.isNotBlank() && service.getCurrentPackage() != WHATSAPP_PACKAGE) {
            val chatRes = searchAndOpenChat(recipient)
            if (!chatRes.success) return chatRes
        } else if (recipient.isNotBlank()) {
            // If we are on WhatsApp main list, search and open chat
            val msgBoxAlreadyVisible = service.findEditableField("message")
            if (msgBoxAlreadyVisible == null) {
                val chatRes = searchAndOpenChat(recipient)
                if (!chatRes.success) return chatRes
            }
        }

        val inputBox = service.waitForElement(2500L) {
            service.findEditableField("message") ?: service.findEditableField()
        } ?: return ExecutionResult(false, "Could not find the WhatsApp message box.")

        if (!service.typeText(inputBox, message)) {
            return ExecutionResult(false, "Failed to enter message text.")
        }

        val displayRecipient = recipient.ifBlank { "this contact" }
        val prompt = "Message to $displayRecipient: \"$message\". Should I send it?"
        return ExecutionResult(
            success = true,
            message = prompt,
            requiresConfirmation = PendingConfirmation(
                id = UUID.randomUUID().toString(),
                prompt = prompt,
                summary = "Send WhatsApp message to $displayRecipient",
                targetApp = "whatsapp",
                pendingSteps = listOf(CommandStep(CommandActionType.SEND_MESSAGE, displayRecipient, message)),
            ),
        )
    }

    suspend fun executeConfirmedSend(recipient: String): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Accessibility Service disconnected.")

        val sendBtn = service.waitForElement(2000L) {
            service.findNodeByDescription("Send") ?: service.findNodeByText("Send", exact = true)
        } ?: return ExecutionResult(false, "Send button not visible on screen.")

        val clicked = service.clickElement(sendBtn)
        if (!clicked) return ExecutionResult(false, "Could not tap the Send button.")

        delay(500)
        val remainingText = service.findEditableField()?.text?.toString().orEmpty()
        return if (remainingText.isBlank() || remainingText.equals("Message", ignoreCase = true)) {
            ExecutionResult(true, "Message sent to $recipient.")
        } else {
            ExecutionResult(false, "Tapped Send, please verify if the message was delivered.")
        }
    }

    private suspend fun waitForWhatsAppForeground(): Boolean {
        val service = JarvisAccessibilityService.instance ?: return false
        val deadline = System.currentTimeMillis() + 4000L
        while (System.currentTimeMillis() < deadline) {
            if (service.getCurrentPackage() == WHATSAPP_PACKAGE) {
                delay(350)
                return true
            }
            delay(200)
        }
        return false
    }
}
