package com.lucky.jarvis.commands

import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.domain.model.CommandActionType
import com.lucky.jarvis.domain.model.CommandIntentCategory
import com.lucky.jarvis.domain.model.CommandStep
import com.lucky.jarvis.domain.model.PendingConfirmation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CommandParserTest {

    private lateinit var contextManager: ContextManager
    private lateinit var confirmationManager: ConfirmationManager
    private lateinit var parser: CommandParser

    @Before
    fun setup() {
        contextManager = ContextManager()
        confirmationManager = ConfirmationManager()
        parser = CommandParser(contextManager, confirmationManager)
    }

    @Test
    fun `parses multi-step instagram follow command`() {
        val parsed = parser.parse("Hey Jarvis, open Instagram, search lucky_jogi and follow him")
        assertEquals("instagram", parsed.application)
        assertEquals(CommandIntentCategory.INSTAGRAM, parsed.category)
        assertEquals(4, parsed.steps.size)
        assertEquals(CommandActionType.OPEN_APP, parsed.steps[0].action)
        assertEquals(CommandActionType.SEARCH, parsed.steps[1].action)
        assertEquals("lucky_jogi", parsed.steps[1].value)
        assertEquals(CommandActionType.OPEN_PROFILE, parsed.steps[2].action)
        assertEquals(CommandActionType.FOLLOW_USER, parsed.steps[3].action)
        assertEquals("lucky_jogi", parsed.steps[3].value)
    }

    @Test
    fun `parses hindi and hinglish commands accurately`() {
        val openInsta = parser.parse("Instagram kholo")
        assertEquals(CommandActionType.OPEN_APP, openInsta.steps.first().action)
        assertEquals("instagram", openInsta.application)

        val openWa = parser.parse("WhatsApp open karo")
        assertEquals(CommandActionType.OPEN_APP, openWa.steps.first().action)
        assertEquals("whatsapp", openWa.application)

        val scrollDown = parser.parse("Neeche scroll karo")
        assertEquals(CommandActionType.SCROLL_DOWN, scrollDown.steps.first().action)

        val volUp = parser.parse("Volume badhao")
        assertEquals(CommandActionType.VOLUME_UP, volUp.steps.first().action)

        val home = parser.parse("Home screen pe jao")
        assertEquals(CommandActionType.GO_HOME, home.steps.first().action)

        val ytSearch = parser.parse("YouTube par Arijit Singh search karo")
        assertEquals("youtube", ytSearch.application)
        assertEquals(CommandActionType.SEARCH, ytSearch.steps.first().action)
        assertEquals("arijit singh", ytSearch.steps.first().value)
    }

    @Test
    fun `parses whatsapp message with confirmation flag`() {
        val parsed = parser.parse("Hey Jarvis, send a message to Rahul on WhatsApp saying I will reach in 10 minutes")
        assertEquals("whatsapp", parsed.application)
        assertEquals(CommandIntentCategory.WHATSAPP, parsed.category)
        assertEquals(CommandActionType.OPEN_CHAT, parsed.steps[0].action)
        assertEquals("rahul", parsed.steps[0].value)
        assertEquals(CommandActionType.SEND_MESSAGE, parsed.steps[1].action)
        assertEquals("i will reach in 10 minutes", parsed.steps[1].secondaryValue)
        assertTrue(parsed.steps[1].requiresConfirmation)
    }

    @Test
    fun `normalizes spelled username with underscores and dots`() {
        val normalized = parser.normalizeUsernameOrHandle("lucky underscore jogi")
        assertEquals("lucky_jogi", normalized)

        val spelled = parser.normalizeUsernameOrHandle("l u c k y underscore j o g i")
        assertEquals("lucky_jogi", spelled)

        val dotted = parser.normalizeUsernameOrHandle("john dot doe")
        assertEquals("john.doe", dotted)
    }

    @Test
    fun `resolves contextual follow-up commands`() {
        contextManager.updateActiveApp("instagram")
        contextManager.updateTargetEntity("lucky_jogi")

        val follow = parser.parse("Follow him")
        assertEquals(CommandActionType.FOLLOW_USER, follow.steps.first().action)
        assertEquals("lucky_jogi", follow.steps.first().value)
    }

    @Test
    fun `handles confirmation yes and emergency stop`() {
        confirmationManager.setPending(
            PendingConfirmation(
                id = "1",
                prompt = "Follow lucky_jogi?",
                summary = "Follow",
                targetApp = "instagram",
                pendingSteps = listOf(CommandStep(CommandActionType.FOLLOW_USER, "lucky_jogi")),
            )
        )
        val yes = parser.parse("Haan")
        assertEquals(CommandActionType.CONFIRM_YES, yes.steps.first().action)

        val stop = parser.parse("Jarvis stop everything")
        assertEquals(CommandActionType.EMERGENCY_STOP, stop.steps.first().action)
    }

    @Test
    fun `matches user-defined custom routines`() {
        val custom = listOf(
            CustomCommandEntity(
                id = 7,
                triggerPhrase = "study mode",
                description = "Focus setup",
                actionsJson = "[]",
            )
        )
        val parsed = parser.parse("Hey Jarvis, study mode", custom)
        assertEquals(CommandIntentCategory.CUSTOM_ROUTINE, parsed.category)
        assertEquals(CommandActionType.RUN_CUSTOM_COMMAND, parsed.steps.first().action)
        assertEquals("7", parsed.steps.first().value)
    }

    @Test
    fun `parses number overlay and tap commands`() {
        val show = parser.parse("Show numbers")
        assertEquals(CommandActionType.SHOW_NUMBERS, show.steps.first().action)

        val tap = parser.parse("Tap number 5")
        assertEquals(CommandActionType.TAP_NUMBER, tap.steps.first().action)
        assertEquals("5", tap.steps.first().value)
    }

    @Test
    fun `parses math conversions, screen reader, floating hud, sms, and fuzzy errors`() {
        val math = parser.parse("What is 15 percent of 2400")
        assertEquals(CommandActionType.CALCULATE_MATH, math.steps.first().action)

        val convert = parser.parse("Convert 10 km to miles")
        assertEquals(CommandActionType.CALCULATE_MATH, convert.steps.first().action)

        val read = parser.parse("Screen padho")
        assertEquals(CommandActionType.READ_SCREEN, read.steps.first().action)

        val hud = parser.parse("Show floating HUD")
        assertEquals(CommandActionType.TOGGLE_FLOATING_HUD, hud.steps.first().action)
        assertEquals("on", hud.steps.first().value)

        val sms = parser.parse("Send SMS to 9876543210 saying Running late")
        assertEquals(CommandActionType.SEND_SMS_DRAFT, sms.steps.first().action)
        assertEquals("9876543210", sms.steps.first().value)

        val fuzzy = parser.parse("scrol dawn")
        assertEquals(CommandActionType.SCROLL_DOWN, fuzzy.steps.first().action)
    }

    @Test
    fun `parses memory, briefing, lofi music, and capabilities commands`() {
        val rem = parser.parse("Hey Jarvis, remember my bike is parked at Gate 2")
        assertEquals(CommandActionType.REMEMBER_FACT, rem.steps.first().action)
        assertEquals("my bike is parked at gate 2", rem.steps.first().value)

        val recall = parser.parse("What do you know about me")
        assertEquals(CommandActionType.RECALL_MEMORIES, recall.steps.first().action)

        val brief = parser.parse("Catch me up on today")
        assertEquals(CommandActionType.MORNING_BRIEFING, brief.steps.first().action)

        val lofi = parser.parse("Play lo-fi music")
        assertEquals(CommandActionType.PLAY_LOFI_MUSIC, lofi.steps.first().action)

        val caps = parser.parse("What can you do")
        assertEquals(CommandActionType.EXPLAIN_CAPABILITIES, caps.steps.first().action)
    }

    @Test
    fun `strips Hey Lucky and Lucky wake prefixes cleanly`() {
        val openWa = parser.parse("Hey Lucky, open WhatsApp")
        assertEquals("whatsapp", openWa.application)
        assertEquals(CommandActionType.OPEN_APP, openWa.steps.first().action)

        val lofi = parser.parse("Lucky play lo-fi music")
        assertEquals(CommandActionType.PLAY_LOFI_MUSIC, lofi.steps.first().action)
    }
}
