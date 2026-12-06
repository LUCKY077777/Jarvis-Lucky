package com.lucky.jarvis.commands

import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.domain.model.ActionRegistry
import com.lucky.jarvis.domain.model.CommandActionType
import com.lucky.jarvis.domain.model.CommandIntentCategory
import com.lucky.jarvis.domain.model.CommandStep
import com.lucky.jarvis.domain.model.ParsedCommand
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic offline multilingual NLP & structured intent parser.
 * Supports English, Hindi (romanized + Devanagari), Hinglish, multi-step chaining,
 * username spelling normalization, context-aware relative references, Music Mode,
 * Teach Me Once, Presets, Study/Files, Notifications, and PC Companion commands.
 */
@Singleton
class CommandParser @Inject constructor(
    private val contextManager: ContextManager,
    private val confirmationManager: ConfirmationManager,
) {
    private val wordNumbers = mapOf(
        "zero" to "0", "one" to "1", "two" to "2", "three" to "3", "four" to "4",
        "five" to "5", "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9",
        "ten" to "10", "ek" to "1", "do" to "2", "teen" to "3", "char" to "4", "paanch" to "5",
    )

    fun normalizeUsernameOrHandle(raw: String): String {
        var s = raw.trim().lowercase()
        s = s.replace(" underscore ", "_")
            .replace(" under score ", "_")
            .replace("underscore", "_")
            .replace(" dot ", ".")
            .replace(" at the rate ", "@")
            .replace(" dash ", "-")
            .replace(" hyphen ", "-")

        val tokens = s.split(Regex("\\s+")).map { tok -> wordNumbers[tok] ?: tok }
        val singleLetterCount = tokens.count { it.length == 1 }
        return if (tokens.size >= 3 && singleLetterCount >= tokens.size - 1) {
            tokens.joinToString("")
        } else {
            tokens.joinToString("_").replace("__", "_").replace("._", ".").replace("_.", ".")
        }
    }

    fun normalizeCommandText(raw: String): String {
        var text = raw.trim().lowercase()
        val wakePrefixes = listOf(
            "hey lucky", "hello lucky", "okay lucky", "ok lucky", "lucky",
            "hey jarvis", "hello jarvis", "okay jarvis", "ok jarvis", "jarvis",
        )
        for (prefix in wakePrefixes) {
            if (text.startsWith(prefix)) {
                val remainder = text.removePrefix(prefix)
                if (remainder.isEmpty() || remainder.first() in setOf(',', ' ', '.', ':', ';')) {
                    text = remainder.trimStart(',', ' ', '.', ':', ';')
                    break
                }
            }
        }

        val devanagariMap = mapOf(
            "खोलो" to "open",
            "चलाओ" to "open",
            "नीचे" to "neeche",
            "ऊपर" to "upar",
            "स्क्रॉल" to "scroll",
            "बढ़ाओ" to "badhao",
            "बढ़ाओ" to "badhao",
            "कम करो" to "kam karo",
            "वॉल्यूम" to "volume",
            "वापस" to "back",
            "होम" to "home",
            "सर्च" to "search",
            "खोजो" to "search",
            "भेजो" to "send",
            "हाँ" to "yes",
            "हां" to "yes",
            "नहीं" to "no",
            "रुको" to "ruk jao",
            "बंद" to "band",
            "पढ़ो" to "padho",
            "याद रखो" to "yaad rakho",
        )
        devanagariMap.forEach { (hi, en) -> text = text.replace(hi, en) }

        text = text.replace(Regex("\\s+"), " ").trim()
        return text
    }

    fun parse(
        rawTranscript: String,
        customCommands: List<CustomCommandEntity> = emptyList(),
    ): ParsedCommand {
        val rawTrim = rawTranscript.trim()
        val hadExplicitWakePrefix = rawTrim.lowercase().startsWith("jarvis") ||
            rawTrim.lowercase().startsWith("hey jarvis") ||
            rawTrim.lowercase().startsWith("lucky") ||
            rawTrim.lowercase().startsWith("hey lucky")

        val normalized = normalizeCommandText(rawTranscript)
        val ctx = contextManager.context.value
        val activeAppContext = if (contextManager.isContextFresh()) ctx.activeApplication else null

        if (normalized.isBlank()) {
            return ParsedCommand(
                rawText = rawTranscript,
                normalizedText = normalized,
                steps = listOf(CommandStep(CommandActionType.CLARIFY)),
                clarificationPrompt = "I'm listening. What would you like me to do?",
            )
        }

        // 0. Deliberate Stop Listening (must NEVER auto-restart wake word!)
        if (normalized in setOf("stop listening", "listening band karo", "turn off mic", "mic band karo", "sleep lucky", "sleep jarvis")) {
            return single(
                normalized,
                CommandIntentCategory.CONVERSATION_CONTROL,
                CommandStep(CommandActionType.STOP_LISTENING, expectedResult = "Microphone released and wake loop stopped"),
                1.0f,
            ).copy(rawText = rawTranscript)
        }

        // 1. Emergency Stop always takes top priority
        if (normalized.contains("stop everything") ||
            normalized.contains("emergency stop") ||
            normalized == "abort" ||
            normalized.contains("sab band karo") ||
            normalized.contains("sab rok do") ||
            normalized == "ruk jao" ||
            (hadExplicitWakePrefix && (normalized == "stop" || normalized == "cancel"))
        ) {
            return single(
                normalized,
                CommandIntentCategory.CONVERSATION_CONTROL,
                CommandStep(CommandActionType.EMERGENCY_STOP, expectedResult = "All speech, scroll, and actions halted"),
                1.0f,
            ).copy(rawText = rawTranscript)
        }

        // 2. Typing dictation mode + inline correction/undo
        if (ctx.isTypingMode) {
            if (normalized in setOf("stop typing", "typing band karo", "done typing")) {
                return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.STOP_TYPING), 0.98f)
                    .copy(rawText = rawTranscript)
            }
            if (normalized in setOf("undo", "undo dictation", "wapas karo")) {
                return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.UNDO_DICTATION), 0.96f)
                    .copy(rawText = rawTranscript)
            }
            Regex("^change (.+?) to (.+)$").find(normalized)?.let { m ->
                return single(
                    normalized,
                    CommandIntentCategory.UNIVERSAL_ACCESSIBILITY,
                    CommandStep(CommandActionType.CORRECT_DICTATION, m.groupValues[1].trim(), m.groupValues[2].trim()),
                    0.95f,
                ).copy(rawText = rawTranscript)
            }
            if (normalized !in setOf("select all", "clear text", "delete last word")) {
                return single(
                    normalized,
                    CommandIntentCategory.UNIVERSAL_ACCESSIBILITY,
                    CommandStep(CommandActionType.TYPE_TEXT, rawTranscript.trim()),
                    0.95f,
                ).copy(rawText = rawTranscript)
            }
        }

        // 3. Pending Confirmation Yes / No
        if (confirmationManager.hasPending()) {
            val isYes = normalized in setOf(
                "yes", "yeah", "yep", "sure", "confirm", "do it", "proceed", "ok", "okay",
                "haan", "ha", "han", "theek hai", "kar do", "bhej do", "follow karo", "send it", "send",
            )
            val isNo = normalized in setOf(
                "no", "nope", "cancel", "stop", "don't", "do not", "abort", "nahi", "mat karo", "ruk jao",
            )
            if (isYes) {
                return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.CONFIRM_YES), 0.99f)
                    .copy(rawText = rawTranscript)
            }
            if (isNo) {
                return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.CONFIRM_NO), 0.99f)
                    .copy(rawText = rawTranscript)
            }
        }

        // 3b. Dictation correction/undo even outside continuous typing mode
        if (normalized in setOf("undo dictation", "undo last text")) {
            return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.UNDO_DICTATION), 0.94f)
                .copy(rawText = rawTranscript)
        }
        Regex("^change (.+?) to (.+)$").find(normalized)?.let { m ->
            return single(
                normalized,
                CommandIntentCategory.UNIVERSAL_ACCESSIBILITY,
                CommandStep(CommandActionType.CORRECT_DICTATION, m.groupValues[1].trim(), m.groupValues[2].trim()),
                0.93f,
            ).copy(rawText = rawTranscript)
        }

        // 3c. Teach Me Once & Mode Presets & Music Mode
        if (normalized in setOf("ye kaam seekho", "learn this task", "teach mode", "start teaching", "record routine")) {
            return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.START_TEACH_SESSION), 0.97f)
                .copy(rawText = rawTranscript)
        }
        if (normalized in setOf("pause teaching", "teaching roko")) {
            return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.PAUSE_TEACH_SESSION), 0.96f)
                .copy(rawText = rawTranscript)
        }
        if (normalized in setOf("cancel teaching", "teaching cancel karo")) {
            return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.CANCEL_TEACH_SESSION), 0.96f)
                .copy(rawText = rawTranscript)
        }
        if (normalized in setOf("finish teaching", "save routine", "teaching complete")) {
            return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.FINISH_TEACH_SESSION), 0.96f)
                .copy(rawText = rawTranscript)
        }

        Regex("^(?:music mode|start music mode)(?: (.+))?$").find(normalized)?.let { m ->
            val playlist = m.groupValues[1].trim()
            return ParsedCommand(
                rawText = rawTranscript,
                normalizedText = normalized,
                application = "music",
                category = CommandIntentCategory.TEACH_AND_RULES,
                steps = listOf(
                    CommandStep(
                        action = CommandActionType.ACTIVATE_MUSIC_MODE,
                        value = playlist,
                        targetApp = "music",
                        preconditions = listOf("music_app_available"),
                        expectedResult = "Play named playlist and set media volume to 50%",
                    )
                ),
                confidence = 0.97f,
            )
        }

        when {
            normalized in setOf("restore previous settings", "restore settings", "mode off", "exit mode", "preset band karo") ->
                return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.RESTORE_PRESET_MODE), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("good night mode", "goodnight mode", "night mode") ->
                return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.ACTIVATE_PRESET_MODE, "good_night"), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("good morning mode", "morning mode") ->
                return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.ACTIVATE_PRESET_MODE, "good_morning"), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("gaming mode", "game mode") ->
                return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.ACTIVATE_PRESET_MODE, "gaming"), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("travel mode") ->
                return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.ACTIVATE_PRESET_MODE, "travel"), 0.96f)
                    .copy(rawText = rawTranscript)
        }

        // 4. Custom user routines (Room DB)
        val matchedCustom = customCommands.firstOrNull { cmd ->
            val trig = cmd.triggerPhrase.trim().lowercase()
            normalized == trig || normalized.contains(trig)
        }
        if (matchedCustom != null) {
            return ParsedCommand(
                rawText = rawTranscript,
                normalizedText = normalized,
                category = CommandIntentCategory.CUSTOM_ROUTINE,
                steps = listOf(CommandStep(CommandActionType.RUN_CUSTOM_COMMAND, matchedCustom.id.toString(), matchedCustom.triggerPhrase)),
                confidence = 0.96f,
            )
        }

        if (normalized in setOf("study mode", "padhai mode")) {
            return single(normalized, CommandIntentCategory.TEACH_AND_RULES, CommandStep(CommandActionType.ACTIVATE_PRESET_MODE, "study"), 0.96f)
                .copy(rawText = rawTranscript)
        }

        // 4b. Contextual navigation & relative item commands ("pehle wali app mein jao", "iske neeche wala kholo")
        if (normalized in setOf(
                "pehle wali app mein jao", "pehle wali app me jao", "previous app",
                "go to previous app", "switch to previous app", "last app",
            )
        ) {
            return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SWITCH_PREVIOUS_APP), 0.97f)
                .copy(rawText = rawTranscript)
        }

        if (normalized in setOf(
                "iske neeche wala kholo", "is ke neeche wala kholo", "neeche wala kholo",
                "open the one below this", "open next item", "open below item",
            )
        ) {
            return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.OPEN_RELATIVE_ITEM, "next"), 0.96f)
                .copy(rawText = rawTranscript)
        }

        // 4c. Auto-scroll, Screen Vision, Translation, Notifications, Files, PC Companion
        when {
            normalized in setOf("auto scroll start", "start auto scroll", "auto scroll chalu karo", "reading scroll on") ->
                return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.START_AUTO_SCROLL), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("stop auto scroll", "auto scroll band karo", "scroll roko") ->
                return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.STOP_AUTO_SCROLL), 0.97f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("screen par kya hai", "screen pe kya hai", "describe screen", "summarize screen") ->
                return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.DESCRIBE_SCREEN), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("translate screen", "screen translate karo") ->
                return single(normalized, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.TRANSLATE_SCREEN), 0.95f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("start translator", "two way translate", "translator mode", "hindi english translate") ->
                return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.TRANSLATE_SPEECH_START), 0.95f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("stop translator", "translator band karo") ->
                return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.TRANSLATE_SPEECH_STOP), 0.95f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("private session on", "private mode on") ->
                return single(normalized, CommandIntentCategory.MEMORY_AND_FILES, CommandStep(CommandActionType.PRIVATE_SESSION_TOGGLE, "on"), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("private session off", "private mode off") ->
                return single(normalized, CommandIntentCategory.MEMORY_AND_FILES, CommandStep(CommandActionType.PRIVATE_SESSION_TOGGLE, "off"), 0.96f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("read notifications", "notification summary", "notifications padho", "unread messages") ->
                return single(normalized, CommandIntentCategory.MEMORY_AND_FILES, CommandStep(CommandActionType.READ_NOTIFICATIONS_SUMMARY), 0.95f)
                    .copy(rawText = rawTranscript)
        }

        // Cross-app chaining: "Open an article about Kotlin, summarize it in Hindi, and save the notes..."
        if ((normalized.contains("kotlin") || normalized.contains("article")) &&
            (normalized.contains("summarize") || normalized.contains("summary") || normalized.contains("notes"))
        ) {
            val topic = if (normalized.contains("kotlin")) "Kotlin programming" else normalized.substringAfter("about ").substringBefore(",")
            return ParsedCommand(
                rawText = rawTranscript,
                normalizedText = normalized,
                application = "notes",
                category = CommandIntentCategory.BROWSER,
                steps = listOf(
                    CommandStep(CommandActionType.SEARCH_WEB, "$topic article", targetApp = "chrome", expectedResult = "Open article"),
                    CommandStep(CommandActionType.SUMMARIZE_TO_NOTES, topic, targetApp = "notes", expectedResult = "Hinglish summary drafted to Notes/Share"),
                ),
                confidence = 0.93f,
            )
        }

        // Memory, forget, briefing, lo-fi, capabilities
        Regex("^(?:remember(?: that)?|yaad rakho(?: ki)?) (.+)$").find(normalized)?.let { m ->
            val fact = m.groupValues[1].trim()
            return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.REMEMBER_FACT, fact), 0.96f)
                .copy(rawText = rawTranscript)
        }
        Regex("^(?:forget|bhool jao|delete memory) (.+)$").find(normalized)?.let { m ->
            return single(normalized, CommandIntentCategory.MEMORY_AND_FILES, CommandStep(CommandActionType.FORGET_MEMORY_TOPIC, m.groupValues[1].trim()), 0.95f)
                .copy(rawText = rawTranscript)
        }

        if (normalized.contains("what do you remember") ||
            normalized.contains("what do you know") ||
            normalized in setOf("show memories", "my memories", "kya yaad hai") ||
            normalized.contains("show my memories")
        ) {
            return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.RECALL_MEMORIES), 0.96f)
                .copy(rawText = rawTranscript)
        }

        if (normalized in setOf("try briefing", "briefing", "morning briefing", "today's plan", "todays plan", "morning drop") ||
            normalized.startsWith("catch me up")
        ) {
            return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.MORNING_BRIEFING), 0.96f)
                .copy(rawText = rawTranscript)
        }

        if (normalized.contains("lo-fi") || normalized.contains("lofi") || normalized == "play lo fi music") {
            return ParsedCommand(
                rawText = rawTranscript,
                normalizedText = normalized,
                application = "youtube",
                category = CommandIntentCategory.YOUTUBE,
                steps = listOf(CommandStep(CommandActionType.PLAY_LOFI_MUSIC, "lo-fi beats mix", targetApp = "youtube")),
                confidence = 0.96f,
            )
        }

        if (normalized.contains("what can you do") ||
            normalized in setOf("help", "how do i use you", "try a task")
        ) {
            return single(normalized, CommandIntentCategory.CONVERSATION_CONTROL, CommandStep(CommandActionType.EXPLAIN_CAPABILITIES), 0.96f)
                .copy(rawText = rawTranscript)
        }

        // File finder ("kal wali PDF kholo", "find resume pdf")
        Regex("(?:kal wali|today's|recent|find|open file|file kholo) (.+?)(?: kholo| open)?$").find(normalized)?.let { m ->
            val target = m.groupValues[1].trim()
            if (target.contains("pdf") || target.contains("note") || target.contains("file") || target.contains("screenshot") || normalized.contains("kal wali")) {
                val query = if (normalized.contains("kal wali")) "yesterday ${target.removePrefix("kal wali")}".trim() else target
                return single(normalized, CommandIntentCategory.MEMORY_AND_FILES, CommandStep(CommandActionType.FIND_FILE, query), 0.91f)
                    .copy(rawText = rawTranscript)
            }
        }

        // Windows PC Companion commands
        when {
            normalized.contains("vs code") || normalized.contains("vscode") ->
                return single(normalized, CommandIntentCategory.PC_COMPANION, CommandStep(CommandActionType.PC_COMMAND, "open_vscode"), 0.94f)
                    .copy(rawText = rawTranscript)
            normalized.contains("velora") ->
                return single(normalized, CommandIntentCategory.PC_COMPANION, CommandStep(CommandActionType.PC_COMMAND, "open_velora"), 0.94f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("lock pc", "pc lock karo", "lock computer") ->
                return single(normalized, CommandIntentCategory.PC_COMPANION, CommandStep(CommandActionType.PC_COMMAND, "lock_pc"), 0.95f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("next slide", "agla slide") ->
                return single(normalized, CommandIntentCategory.PC_COMPANION, CommandStep(CommandActionType.PC_COMMAND, "slide_next"), 0.94f)
                    .copy(rawText = rawTranscript)
            normalized in setOf("previous slide", "pichla slide") ->
                return single(normalized, CommandIntentCategory.PC_COMPANION, CommandStep(CommandActionType.PC_COMMAND, "slide_prev"), 0.94f)
                    .copy(rawText = rawTranscript)
        }

        // Notification reply draft: "reply to Rahul saying ..."
        Regex("^reply to (.+?) saying (.+)$").find(normalized)?.let { m ->
            return single(
                normalized,
                CommandIntentCategory.MEMORY_AND_FILES,
                CommandStep(CommandActionType.DRAFT_NOTIFICATION_REPLY, m.groupValues[1].trim(), m.groupValues[2].trim(), requiresConfirmation = true),
                0.93f,
            ).copy(rawText = rawTranscript)
        }

        // 5. WhatsApp rich message pattern
        parseWhatsAppCompound(normalized)?.let { return it.copy(rawText = rawTranscript) }

        // 5b. SMS draft pattern
        parseSmsCompound(normalized)?.let { return it.copy(rawText = rawTranscript) }

        // 6. YouTube search pattern
        parseYouTubeCompound(normalized)?.let { return it.copy(rawText = rawTranscript) }

        // 7. Browser / Google search pattern
        parseBrowserCompound(normalized)?.let { return it.copy(rawText = rawTranscript) }

        // 7b. Offline Math & Unit Conversions
        if (normalized.startsWith("calculate ") ||
            (normalized.startsWith("what is ") && (normalized.contains("percent") || normalized.contains("+") || normalized.contains("-") || normalized.contains("times") || normalized.contains("divided"))) ||
            normalized.startsWith("convert ")
        ) {
            return single(normalized, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.CALCULATE_MATH, normalized), 0.94f)
                .copy(rawText = rawTranscript)
        }

        // 8. Multi-step splitting
        val clauses = splitMultiStepClauses(normalized)
        if (clauses.size > 1) {
            val allSteps = mutableListOf<CommandStep>()
            var inferredApp = activeAppContext
            var inferredEntity = ctx.lastTargetEntity

            for (clause in clauses) {
                val sub = parseSingleClause(clause, inferredApp, inferredEntity)
                if (sub.application != null) inferredApp = sub.application
                sub.steps.firstOrNull { it.action == CommandActionType.SEARCH || it.action == CommandActionType.OPEN_PROFILE }
                    ?.value?.takeIf { it.isNotBlank() }?.let { inferredEntity = it }
                allSteps.addAll(sub.steps.map { step ->
                    ActionRegistry.validateStep(step.copy(targetApp = step.targetApp ?: inferredApp)).getOrDefault(step)
                })
            }

            if (allSteps.isNotEmpty() && allSteps.none { it.action == CommandActionType.UNKNOWN }) {
                val category = when (inferredApp) {
                    "instagram" -> CommandIntentCategory.INSTAGRAM
                    "whatsapp" -> CommandIntentCategory.WHATSAPP
                    "youtube" -> CommandIntentCategory.YOUTUBE
                    "chrome" -> CommandIntentCategory.BROWSER
                    else -> CommandIntentCategory.APP_LAUNCH
                }
                return ParsedCommand(
                    rawText = rawTranscript,
                    normalizedText = normalized,
                    application = inferredApp,
                    category = category,
                    steps = allSteps,
                    confidence = 0.90f,
                )
            }
        }

        // 9. Single clause parsing
        return parseSingleClause(normalized, activeAppContext, ctx.lastTargetEntity)
            .copy(rawText = rawTranscript)
    }

    private fun parseWhatsAppCompound(text: String): ParsedCommand? {
        val p1 = Regex("(?:send(?: a)? message to|message) (.+?) (?:on whatsapp )?(?:saying|that|:) (.+)")
        p1.find(text)?.let { m ->
            val recipient = m.groupValues[1].replace("on whatsapp", "").trim()
            val msg = m.groupValues[2].trim()
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "whatsapp",
                category = CommandIntentCategory.WHATSAPP,
                steps = listOf(
                    CommandStep(CommandActionType.OPEN_CHAT, recipient, targetApp = "whatsapp"),
                    CommandStep(CommandActionType.SEND_MESSAGE, recipient, msg, requiresConfirmation = true, targetApp = "whatsapp", expectedResult = "Confirmation prompt before sending"),
                ),
                confidence = 0.94f,
            )
        }

        val p2 = Regex("(?:whatsapp (?:par|pe) )?([a-z0-9 ]+?) ko (?:whatsapp (?:par|pe) )?(?:message )?(.+?) (?:bhejo|send karo)")
        p2.find(text)?.let { m ->
            val recipient = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "whatsapp",
                category = CommandIntentCategory.WHATSAPP,
                steps = listOf(
                    CommandStep(CommandActionType.OPEN_CHAT, recipient, targetApp = "whatsapp"),
                    CommandStep(CommandActionType.SEND_MESSAGE, recipient, msg, requiresConfirmation = true, targetApp = "whatsapp"),
                ),
                confidence = 0.90f,
            )
        }
        return null
    }

    private fun parseSmsCompound(text: String): ParsedCommand? {
        val p = Regex("(?:send(?: an)? sms to|text message to|sms) (.+?) (?:saying|that|:) (.+)")
        p.find(text)?.let { m ->
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                category = CommandIntentCategory.SYSTEM_CONTROL,
                steps = listOf(CommandStep(CommandActionType.SEND_SMS_DRAFT, m.groupValues[1].trim(), m.groupValues[2].trim())),
                confidence = 0.92f,
            )
        }
        return null
    }

    private fun parseYouTubeCompound(text: String): ParsedCommand? {
        val hinglishYt = Regex("youtube (?:par|pe|on) (.+?) search(?: karo)?")
        hinglishYt.find(text)?.let { m ->
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "youtube",
                category = CommandIntentCategory.YOUTUBE,
                steps = listOf(CommandStep(CommandActionType.SEARCH, m.groupValues[1].trim(), targetApp = "youtube")),
                confidence = 0.93f,
            )
        }

        val engYt = Regex("search (.+?) on youtube")
        engYt.find(text)?.let { m ->
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "youtube",
                category = CommandIntentCategory.YOUTUBE,
                steps = listOf(CommandStep(CommandActionType.SEARCH, m.groupValues[1].trim(), targetApp = "youtube")),
                confidence = 0.93f,
            )
        }

        val playYt = Regex("play (.+?) on youtube")
        playYt.find(text)?.let { m ->
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "youtube",
                category = CommandIntentCategory.YOUTUBE,
                steps = listOf(
                    CommandStep(CommandActionType.SEARCH, m.groupValues[1].trim(), targetApp = "youtube"),
                    CommandStep(CommandActionType.PLAY_FIRST_RESULT, targetApp = "youtube"),
                ),
                confidence = 0.91f,
            )
        }
        return null
    }

    private fun parseBrowserCompound(text: String): ParsedCommand? {
        val google1 = Regex("(?:search|google) (.+?) on (?:google|chrome)")
        google1.find(text)?.let { m ->
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "chrome",
                category = CommandIntentCategory.BROWSER,
                steps = listOf(CommandStep(CommandActionType.SEARCH_WEB, m.groupValues[1].trim(), targetApp = "chrome")),
                confidence = 0.92f,
            )
        }
        val google2 = Regex("search (?:on )?google(?: for)? (.+)")
        google2.find(text)?.let { m ->
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "chrome",
                category = CommandIntentCategory.BROWSER,
                steps = listOf(CommandStep(CommandActionType.SEARCH_WEB, m.groupValues[1].trim(), targetApp = "chrome")),
                confidence = 0.92f,
            )
        }
        val web1 = Regex("(?:open website|open site|go to) ([a-z0-9.-]+\\.[a-z]{2,}.*)")
        web1.find(text)?.let { m ->
            return ParsedCommand(
                rawText = text,
                normalizedText = text,
                application = "chrome",
                category = CommandIntentCategory.BROWSER,
                steps = listOf(CommandStep(CommandActionType.OPEN_WEBSITE, m.groupValues[1].trim(), targetApp = "chrome")),
                confidence = 0.93f,
            )
        }
        return null
    }

    private fun splitMultiStepClauses(text: String): List<String> {
        if (text.contains(" saying ")) return listOf(text)
        return text.split(Regex("(?:,|\\bthen\\b|\\band\\b|\\baur\\b|\\bphir\\b)"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun parseSingleClause(
        clause: String,
        activeApp: String?,
        lastEntity: String?,
    ): ParsedCommand {
        when {
            clause in setOf("go back", "back", "peeche jao", "piche jao", "wapas jao", "back karo") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.GO_BACK), 0.97f)

            clause in setOf("go home", "home", "home screen", "home screen pe jao", "home screen par jao", "home pe jao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.GO_HOME), 0.97f)

            clause in setOf("recent apps", "open recents", "show recents", "show recent applications", "recent apps dikhao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.OPEN_RECENTS), 0.95f)

            clause in setOf("open notifications", "open notification panel", "show notifications", "notifications dikhao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.OPEN_NOTIFICATIONS), 0.95f)

            clause in setOf("scroll down", "neeche scroll karo", "niche scroll karo", "scroll neeche", "neeche jao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SCROLL_DOWN), 0.96f)

            clause in setOf("scroll up", "upar scroll karo", "oopar scroll karo", "scroll upar", "upar jao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SCROLL_UP), 0.96f)

            clause in setOf("swipe left", "left swipe karo") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SWIPE_LEFT), 0.95f)

            clause in setOf("swipe right", "right swipe karo") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SWIPE_RIGHT), 0.95f)

            clause in setOf("show numbers", "numbers dikhao", "show number overlay") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SHOW_NUMBERS), 0.98f)

            clause in setOf("hide numbers", "numbers hatao", "numbers band karo") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.HIDE_NUMBERS), 0.98f)

            clause in setOf("show grid", "grid dikhao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SHOW_GRID), 0.97f)

            clause in setOf("hide grid", "grid hatao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.HIDE_GRID), 0.97f)

            clause in setOf("select all", "sab select karo") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.SELECT_ALL), 0.96f)

            clause in setOf("clear text", "delete all", "sab mitao") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.CLEAR_TEXT), 0.96f)

            clause in setOf("delete last word", "last word delete karo") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.DELETE_LAST_WORD), 0.96f)

            clause in setOf("start typing", "typing shuru karo", "dictate") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.START_TYPING), 0.96f)

            clause in setOf("stop typing", "typing band karo") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.STOP_TYPING), 0.96f)

            clause in setOf("read screen", "what's on my screen", "whats on my screen", "screen padho", "read this screen") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.READ_SCREEN), 0.95f)

            clause in setOf("list buttons", "buttons dikhao", "what can i tap", "show clickable") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.LIST_BUTTONS), 0.94f)

            clause in setOf("show floating hud", "floating hud on", "floating button on") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.TOGGLE_FLOATING_HUD, "on"), 0.96f)

            clause in setOf("hide floating hud", "floating hud off", "floating button off") ->
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.TOGGLE_FLOATING_HUD, "off"), 0.96f)
        }

        Regex("(?:tap|click|press|number|dabao|dabaao) (?:number )?(\\d+|one|two|three|four|five|six|seven|eight|nine|ten)")
            .find(clause)?.let { m ->
                val rawNum = m.groupValues[1]
                val numStr = wordNumbers[rawNum] ?: rawNum
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.TAP_NUMBER, numStr), 0.95f)
            }

        Regex("(?:click|tap|press|dabaao|dabao) (.+)").find(clause)?.let { m ->
            val target = m.groupValues[1].trim()
            return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.CLICK_TEXT, target), 0.89f)
        }

        // System Controls including natural Hinglish modifiers ("thoda volume badha" / "thoda kam karo")
        when {
            clause in setOf("thoda volume badha", "thoda volume badhao", "volume thoda badha", "volume thoda badhao") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_UP, "small"), 0.97f)

            clause in setOf("thoda volume kam kar", "thoda volume kam karo", "volume thoda kam karo") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_DOWN, "small"), 0.97f)

            clause in setOf("increase volume", "volume up", "volume badhao", "volume badha", "awaaz badhao", "sound up") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_UP), 0.96f)

            clause in setOf("decrease volume", "volume down", "volume kam karo", "awaaz kam karo", "sound down") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_DOWN), 0.96f)

            clause in setOf("mute volume", "mute", "volume mute karo", "awaaz band karo") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_MUTE), 0.96f)

            clause.contains("flashlight on") || clause.contains("torch on") || clause.contains("flashlight chalu") || clause.contains("flashlight jala") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.FLASHLIGHT_ON), 0.96f)

            clause.contains("flashlight off") || clause.contains("torch off") || clause.contains("flashlight band") || clause.contains("torch band") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.FLASHLIGHT_OFF), 0.96f)

            clause.contains("silent mode") || clause.contains("phone silent") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.SET_RINGER_MODE, "silent"), 0.94f)

            clause.contains("vibrate mode") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.SET_RINGER_MODE, "vibrate"), 0.94f)

            clause.contains("ring mode") || clause.contains("normal mode") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.SET_RINGER_MODE, "normal"), 0.94f)

            clause.contains("read clipboard") || clause.contains("what is copied") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.READ_CLIPBOARD), 0.94f)

            clause.contains("wifi") || clause.contains("wi-fi") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.OPEN_WIFI_SETTINGS), 0.94f)

            clause.contains("bluetooth") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.OPEN_BLUETOOTH_SETTINGS), 0.94f)

            clause.contains("mobile data") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.OPEN_MOBILE_DATA_SETTINGS), 0.94f)

            clause.contains("battery settings") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.OPEN_BATTERY_SETTINGS), 0.94f)

            clause.contains("battery") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.GET_BATTERY_LEVEL), 0.93f)

            clause.contains("time") || clause.contains("samay") || clause.contains("kitne baje") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.TELL_TIME), 0.93f)

            clause.contains("date") || clause.contains("tarikh") || clause.contains("aaj kya din") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.TELL_DATE), 0.93f)

            clause in setOf("open camera", "camera kholo", "camera open karo") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.OPEN_CAMERA), 0.95f)
        }

        Regex("(?:set volume to|volume) (\\d+) ?(?:percent|%)?").find(clause)?.let { m ->
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_SET, m.groupValues[1]), 0.95f)
        }

        Regex("(?:increase brightness|brightness up|brightness badhao)").find(clause)?.let {
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.BRIGHTNESS_ADJUST, "up"), 0.92f)
        }
        Regex("(?:decrease brightness|brightness down|brightness kam karo)").find(clause)?.let {
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.BRIGHTNESS_ADJUST, "down"), 0.92f)
        }
        Regex("(?:set brightness to|brightness) (\\d+)").find(clause)?.let { m ->
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.BRIGHTNESS_ADJUST, m.groupValues[1]), 0.92f)
        }

        Regex("(?:call|dial) (.+)").find(clause)?.let { m ->
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.DIAL_NUMBER, m.groupValues[1].trim()), 0.90f)
        }

        Regex("(?:set (?:an )?alarm for|alarm for) (\\d{1,2})(?::(\\d{2}))? ?(am|pm)?").find(clause)?.let { m ->
            var hour = m.groupValues[1].toIntOrNull() ?: 7
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val amPm = m.groupValues[3]
            if (amPm == "pm" && hour < 12) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.SET_ALARM, hour.toString(), min.toString()), 0.91f)
        }

        Regex("(?:start (?:a )?timer for|timer for) (\\d+) ?(minute|minutes|min|second|seconds|sec)?").find(clause)?.let { m ->
            val count = m.groupValues[1].toIntOrNull() ?: 60
            val unit = m.groupValues[2]
            val seconds = if (unit.startsWith("min")) count * 60 else count
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.START_TIMER, seconds.toString()), 0.91f)
        }

        // Media & YouTube playback commands
        when {
            clause in setOf("play first result", "play the first result", "first video play karo") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.PLAY_FIRST_RESULT)), 0.94f)

            clause in setOf("pause video", "pause", "video pause karo", "rok do") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.PAUSE_MEDIA)), 0.94f)

            clause in setOf("resume video", "resume", "play", "video chalao") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.RESUME_MEDIA)), 0.94f)

            clause in setOf("next video", "next track", "agla video") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.NEXT_TRACK)), 0.94f)

            clause in setOf("previous video", "previous track", "pichla video") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.PREVIOUS_TRACK)), 0.94f)

            clause.contains("skip forward") || clause.contains("forward 10") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.SKIP_FORWARD)), 0.94f)

            clause in setOf("like video", "like this video", "like reel", "like post") ->
                return ParsedCommand(clause, clause, activeApp ?: "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.LIKE_MEDIA)), 0.92f)

            clause in setOf("fullscreen", "full screen", "exit fullscreen") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.TOGGLE_FULLSCREEN)), 0.92f)

            clause.contains("captions") || clause.contains("subtitles") ->
                return ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.TOGGLE_CAPTIONS)), 0.92f)
        }

        // Instagram specific actions
        when {
            clause in setOf("open my instagram profile", "my instagram profile", "open my profile", "mera profile kholo") ->
                return ParsedCommand(clause, clause, "instagram", CommandIntentCategory.INSTAGRAM, listOf(CommandStep(CommandActionType.OPEN_PROFILE, "self")), 0.95f)

            clause in setOf("open reels", "reels kholo", "instagram reels") ->
                return ParsedCommand(clause, clause, "instagram", CommandIntentCategory.INSTAGRAM, listOf(CommandStep(CommandActionType.OPEN_REELS)), 0.95f)

            clause in setOf("next reel", "agla reel") ->
                return ParsedCommand(clause, clause, "instagram", CommandIntentCategory.INSTAGRAM, listOf(CommandStep(CommandActionType.NEXT_REEL)), 0.95f)

            clause in setOf("previous reel", "pichla reel") ->
                return ParsedCommand(clause, clause, "instagram", CommandIntentCategory.INSTAGRAM, listOf(CommandStep(CommandActionType.PREVIOUS_REEL)), 0.95f)

            clause in setOf("open comments", "comments kholo") ->
                return ParsedCommand(clause, clause, "instagram", CommandIntentCategory.INSTAGRAM, listOf(CommandActionType.OPEN_COMMENTS)), 0.94f)

            clause in setOf("follow him", "follow her", "follow them", "follow", "follow karo", "ise follow karo") -> {
                val target = lastEntity.orEmpty()
                return ParsedCommand(
                    rawText = clause,
                    normalizedText = clause,
                    application = "instagram",
                    category = CommandIntentCategory.INSTAGRAM,
                    steps = listOf(CommandStep(CommandActionType.FOLLOW_USER, target, requiresConfirmation = true, targetApp = "instagram")),
                    confidence = 0.92f,
                )
            }
        }

        Regex("follow (.+)").find(clause)?.let { m ->
            val username = normalizeUsernameOrHandle(m.groupValues[1])
            return ParsedCommand(
                rawText = clause,
                normalizedText = clause,
                application = "instagram",
                category = CommandIntentCategory.INSTAGRAM,
                steps = listOf(CommandStep(CommandActionType.FOLLOW_USER, username, requiresConfirmation = true, targetApp = "instagram")),
                confidence = 0.90f,
            )
        }

        Regex("open (.+?)(?:'s)? chat").find(clause)?.let { m ->
            val contact = m.groupValues[1].trim()
            return ParsedCommand(clause, clause, "whatsapp", CommandIntentCategory.WHATSAPP, listOf(CommandStep(CommandActionType.OPEN_CHAT, contact, targetApp = "whatsapp")), 0.93f)
        }

        if (clause in setOf("send this message", "send message", "send it", "message bhejo")) {
            val recipient = lastEntity.orEmpty()
            val msg = contextManager.context.value.lastComposedMessage.orEmpty()
            return ParsedCommand(
                rawText = clause,
                normalizedText = clause,
                application = "whatsapp",
                category = CommandIntentCategory.WHATSAPP,
                steps = listOf(CommandStep(CommandActionType.SEND_MESSAGE, recipient, msg, requiresConfirmation = true, targetApp = "whatsapp")),
                confidence = 0.90f,
            )
        }

        Regex("(?:type|likho) (.+)").find(clause)?.let { m ->
            val textToType = m.groupValues[1].trim()
            return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.TYPE_TEXT, textToType), 0.91f)
        }

        Regex("(?:search|find|khojo) (.+)").find(clause)?.let { m ->
            val rawQuery = m.groupValues[1].replace(Regex("\\bkaro\\b"), "").trim()
            return when (activeApp) {
                "instagram" -> {
                    val user = normalizeUsernameOrHandle(rawQuery)
                    ParsedCommand(
                        rawText = clause,
                        normalizedText = clause,
                        application = "instagram",
                        category = CommandIntentCategory.INSTAGRAM,
                        steps = listOf(
                            CommandStep(CommandActionType.SEARCH, user, targetApp = "instagram"),
                            CommandStep(CommandActionType.OPEN_PROFILE, user, targetApp = "instagram"),
                        ),
                        confidence = 0.91f,
                    )
                }
                "whatsapp" -> ParsedCommand(clause, clause, "whatsapp", CommandIntentCategory.WHATSAPP, listOf(CommandStep(CommandActionType.OPEN_CHAT, rawQuery, targetApp = "whatsapp")), 0.91f)
                "youtube" -> ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.SEARCH, rawQuery, targetApp = "youtube")), 0.91f)
                "chrome" -> ParsedCommand(clause, clause, "chrome", CommandIntentCategory.BROWSER, listOf(CommandStep(CommandActionType.SEARCH_WEB, rawQuery, targetApp = "chrome")), 0.91f)
                else -> ParsedCommand(clause, clause, null, CommandIntentCategory.BROWSER, listOf(CommandStep(CommandActionType.SEARCH_WEB, rawQuery)), 0.80f)
            }
        }

        Regex("^open (.+)$").find(clause)?.let { m ->
            val app = m.groupValues[1].trim()
            val normalizedApp = canonicalAppTag(app)
            return ParsedCommand(
                rawText = clause,
                normalizedText = clause,
                application = normalizedApp,
                category = categoryForApp(normalizedApp),
                steps = listOf(CommandStep(CommandActionType.OPEN_APP, app, targetApp = normalizedApp)),
                confidence = 0.94f,
            )
        }

        Regex("^(.+?) (?:kholo|open karo|chalu karo|launch karo)$").find(clause)?.let { m ->
            val app = m.groupValues[1].trim()
            val normalizedApp = canonicalAppTag(app)
            return ParsedCommand(
                rawText = clause,
                normalizedText = clause,
                application = normalizedApp,
                category = categoryForApp(normalizedApp),
                steps = listOf(CommandStep(CommandActionType.OPEN_APP, app, targetApp = normalizedApp)),
                confidence = 0.93f,
            )
        }

        val fuzzyTemplates = listOf(
            "scroll down" to CommandStep(CommandActionType.SCROLL_DOWN),
            "scroll up" to CommandStep(CommandActionType.SCROLL_UP),
            "show numbers" to CommandStep(CommandActionType.SHOW_NUMBERS),
            "hide numbers" to CommandStep(CommandActionType.HIDE_NUMBERS),
            "go back" to CommandStep(CommandActionType.GO_BACK),
            "go home" to CommandStep(CommandActionType.GO_HOME),
            "flashlight on" to CommandStep(CommandActionType.FLASHLIGHT_ON),
            "flashlight off" to CommandIntentCategory.SYSTEM_CONTROL.let { CommandStep(CommandActionType.FLASHLIGHT_OFF) },
            "volume up" to CommandStep(CommandActionType.VOLUME_UP),
            "volume down" to CommandStep(CommandActionType.VOLUME_DOWN),
            "read screen" to CommandStep(CommandActionType.READ_SCREEN),
        )
        val fuzzyHit = fuzzyTemplates.firstOrNull { (template, _) ->
            similarity(clause, template) >= 0.78f
        }
        if (fuzzyHit != null) {
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, fuzzyHit.second, 0.78f)
        }

        return ParsedCommand(
            rawText = clause,
            normalizedText = clause,
            category = CommandIntentCategory.UNKNOWN,
            steps = listOf(CommandStep(CommandActionType.UNKNOWN, clause)),
            confidence = 0.25f,
            clarificationPrompt = "I heard \"$clause\", but I'm not sure which action to run. Say \"Show supported commands\" or rephrase.",
        )
    }

    private fun similarity(a: String, b: String): Float {
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 1f
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev
                else 1 + kotlin.math.min(kotlin.math.min(dp[j - 1], dp[j]), prev)
                prev = temp
            }
        }
        return 1f - (dp[b.length].toFloat() / maxLen.toFloat())
    }

    private fun canonicalAppTag(rawApp: String): String {
        val lower = rawApp.trim().lowercase()
        return when {
            lower.contains("instagram") || lower == "insta" || lower == "ig" -> "instagram"
            lower.contains("whatsapp") || lower == "wa" -> "whatsapp"
            lower.contains("youtube") || lower == "yt" -> "youtube"
            lower.contains("chrome") || lower == "browser" -> "chrome"
            lower.contains("spotify") -> "spotify"
            else -> lower
        }
    }

    private fun categoryForApp(appTag: String): CommandIntentCategory = when (appTag) {
        "instagram" -> CommandIntentCategory.INSTAGRAM
        "whatsapp" -> CommandIntentCategory.WHATSAPP
        "youtube" -> CommandIntentCategory.YOUTUBE
        "chrome" -> CommandIntentCategory.BROWSER
        else -> CommandIntentCategory.APP_LAUNCH
    }

    private fun single(
        clause: String,
        category: CommandIntentCategory,
        step: CommandStep,
        confidence: Float,
    ) = ParsedCommand(
        rawText = clause,
        normalizedText = clause,
        category = category,
        steps = listOf(step),
        confidence = confidence,
    )
}
