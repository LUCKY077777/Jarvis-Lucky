package com.lucky.jarvis.commands

import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.domain.model.CommandActionType
import com.lucky.jarvis.domain.model.CommandIntentCategory
import com.lucky.jarvis.domain.model.CommandStep
import com.lucky.jarvis.domain.model.ParsedCommand
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic offline multilingual NLP & structured intent parser.
 * Supports English, Hindi (romanized + Devanagari), Hinglish, multi-step chaining,
 * username spelling normalization (dot/underscore/numbers), and context-aware follow-ups.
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

        // Replace spelled spoken digits
        val tokens = s.split(Regex("\\s+")).map { tok -> wordNumbers[tok] ?: tok }
        // If user spelled single letters ("l u c k y _ j o g i"), collapse single-char runs
        val singleLetterCount = tokens.count { it.length == 1 }
        return if (tokens.size >= 3 && singleLetterCount >= tokens.size - 1) {
            tokens.joinToString("")
        } else {
            tokens.joinToString("_").replace("__", "_").replace("._", ".").replace("_.", ".")
        }
    }

    fun normalizeCommandText(raw: String): String {
        var text = raw.trim().lowercase()
        // Strip leading wake phrases if included in full utterance
        val wakePrefixes = listOf("hey jarvis", "hello jarvis", "okay jarvis", "ok jarvis", "jarvis")
        for (prefix in wakePrefixes) {
            if (text.startsWith(prefix)) {
                text = text.removePrefix(prefix).trimStart(',', ' ', '.', ':')
                break
            }
        }

        // Map Devanagari Hindi keywords to canonical Hinglish/English equivalents
        val devanagariMap = mapOf(
            "खोलो" to "open",
            "चलाओ" to "open",
            "नीचे" to "neeche",
            "ऊपर" to "upar",
            "स्क्रॉल" to "scroll",
            "बढ़ाओ" to "badhao",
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
            "रुको" to "stop",
            "बंद" to "band",
        )
        devanagariMap.forEach { (hi, en) -> text = text.replace(hi, en) }

        // Normalize common Hinglish phrases cleanly while preserving free-text payload
        text = text.replace(Regex("\\s+"), " ").trim()
        return text
    }

    fun parse(
        rawTranscript: String,
        customCommands: List<CustomCommandEntity> = emptyList(),
    ): ParsedCommand {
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

        // 1. Emergency Stop always takes top priority
        if (normalized.contains("stop everything") ||
            normalized.contains("emergency stop") ||
            normalized == "abort" ||
            normalized.contains("sab band karo") ||
            normalized.contains("sab rok do")
        ) {
            return ParsedCommand(
                rawText = rawTranscript,
                normalizedText = normalized,
                category = CommandIntentCategory.CONVERSATION_CONTROL,
                steps = listOf(CommandStep(CommandActionType.EMERGENCY_STOP)),
                confidence = 1.0f,
            )
        }

        // 2. Typing dictation mode handling
        if (ctx.isTypingMode) {
            if (normalized == "stop typing" || normalized == "typing band karo" || normalized == "done typing") {
                return ParsedCommand(
                    rawText = rawTranscript,
                    normalizedText = normalized,
                    category = CommandIntentCategory.UNIVERSAL_ACCESSIBILITY,
                    steps = listOf(CommandStep(CommandActionType.STOP_TYPING)),
                    confidence = 0.98f,
                )
            }
            if (normalized != "select all" && normalized != "clear text" && normalized != "delete last word") {
                return ParsedCommand(
                    rawText = rawTranscript,
                    normalizedText = normalized,
                    category = CommandIntentCategory.UNIVERSAL_ACCESSIBILITY,
                    steps = listOf(CommandStep(CommandActionType.TYPE_TEXT, rawTranscript.trim())),
                    confidence = 0.95f,
                )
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
                return ParsedCommand(
                    rawText = rawTranscript,
                    normalizedText = normalized,
                    category = CommandIntentCategory.CONVERSATION_CONTROL,
                    steps = listOf(CommandStep(CommandActionType.CONFIRM_YES)),
                    confidence = 0.99f,
                )
            }
            if (isNo) {
                return ParsedCommand(
                    rawText = rawTranscript,
                    normalizedText = normalized,
                    category = CommandIntentCategory.CONVERSATION_CONTROL,
                    steps = listOf(CommandStep(CommandActionType.CONFIRM_NO)),
                    confidence = 0.99f,
                )
            }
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

        // 5. WhatsApp rich message pattern: "send a message to Rahul on WhatsApp saying I will reach in 10 minutes"
        parseWhatsAppCompound(normalized)?.let { return it.copy(rawText = rawTranscript) }

        // 6. YouTube search pattern: "YouTube par Arijit Singh search karo" / "search lo-fi on YouTube"
        parseYouTubeCompound(normalized)?.let { return it.copy(rawText = rawTranscript) }

        // 7. Browser / Google search pattern: "search on Google for ..." / "open website ..."
        parseBrowserCompound(normalized)?.let { return it.copy(rawText = rawTranscript) }

        // 8. Multi-step splitting ("open instagram, search lucky_jogi and follow him")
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
                allSteps.addAll(sub.steps)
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
        // Pattern 1: send (a) message to <name> (on whatsapp) saying <msg>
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
                    CommandStep(CommandActionType.OPEN_CHAT, recipient),
                    CommandStep(CommandActionType.SEND_MESSAGE, recipient, msg, requiresConfirmation = true),
                ),
                confidence = 0.94f,
            )
        }

        // Hinglish: "<name> ko whatsapp par <msg> bhejo" / "whatsapp par <name> ko <msg> send karo"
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
                    CommandStep(CommandActionType.OPEN_CHAT, recipient),
                    CommandStep(CommandActionType.SEND_MESSAGE, recipient, msg, requiresConfirmation = true),
                ),
                confidence = 0.90f,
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
                steps = listOf(CommandStep(CommandActionType.SEARCH, m.groupValues[1].trim())),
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
                steps = listOf(CommandStep(CommandActionType.SEARCH, m.groupValues[1].trim())),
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
                    CommandStep(CommandActionType.SEARCH, m.groupValues[1].trim()),
                    CommandStep(CommandActionType.PLAY_FIRST_RESULT),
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
                steps = listOf(CommandStep(CommandActionType.SEARCH_WEB, m.groupValues[1].trim())),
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
                steps = listOf(CommandStep(CommandActionType.SEARCH_WEB, m.groupValues[1].trim())),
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
                steps = listOf(CommandStep(CommandActionType.OPEN_WEBSITE, m.groupValues[1].trim())),
                confidence = 0.93f,
            )
        }
        return null
    }

    private fun splitMultiStepClauses(text: String): List<String> {
        // Avoid splitting inside "send a message ... saying ..."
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
        // Navigation & Universal Accessibility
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
        }

        // Tap number X
        Regex("(?:tap|click|press|number) (?:number )?(\\d+|one|two|three|four|five|six|seven|eight|nine|ten)")
            .find(clause)?.let { m ->
                val rawNum = m.groupValues[1]
                val numStr = wordNumbers[rawNum] ?: rawNum
                return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.TAP_NUMBER, numStr), 0.95f)
            }

        // Click / Tap element by text
        Regex("(?:click|tap|press|dabaao|dabao) (.+)").find(clause)?.let { m ->
            val target = m.groupValues[1].trim()
            return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.CLICK_TEXT, target), 0.89f)
        }

        // System Controls
        when {
            clause in setOf("increase volume", "volume up", "volume badhao", "awaaz badhao", "sound up") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_UP), 0.96f)

            clause in setOf("decrease volume", "volume down", "volume kam karo", "awaaz kam karo", "sound down") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_DOWN), 0.96f)

            clause in setOf("mute volume", "mute", "volume mute karo", "awaaz band karo") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.VOLUME_MUTE), 0.96f)

            clause.contains("flashlight on") || clause.contains("torch on") || clause.contains("flashlight chalu") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.FLASHLIGHT_ON), 0.96f)

            clause.contains("flashlight off") || clause.contains("torch off") || clause.contains("flashlight band") ->
                return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.FLASHLIGHT_OFF), 0.96f)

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

        Regex("(?:increase brightness|brightness up)").find(clause)?.let {
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.BRIGHTNESS_ADJUST, "up"), 0.92f)
        }
        Regex("(?:decrease brightness|brightness down)").find(clause)?.let {
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.BRIGHTNESS_ADJUST, "down"), 0.92f)
        }
        Regex("(?:set brightness to|brightness) (\\d+)").find(clause)?.let { m ->
            return single(clause, CommandIntentCategory.SYSTEM_CONTROL, CommandStep(CommandActionType.BRIGHTNESS_ADJUST, m.groupValues[1]), 0.92f)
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
                return ParsedCommand(clause, clause, "instagram", CommandIntentCategory.INSTAGRAM, listOf(CommandStep(CommandActionType.OPEN_COMMENTS)), 0.94f)

            clause in setOf("follow him", "follow her", "follow them", "follow", "follow karo", "ise follow karo") -> {
                val target = lastEntity.orEmpty()
                return ParsedCommand(
                    rawText = clause,
                    normalizedText = clause,
                    application = "instagram",
                    category = CommandIntentCategory.INSTAGRAM,
                    steps = listOf(CommandStep(CommandActionType.FOLLOW_USER, target, requiresConfirmation = true)),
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
                steps = listOf(CommandStep(CommandActionType.FOLLOW_USER, username, requiresConfirmation = true)),
                confidence = 0.90f,
            )
        }

        // WhatsApp follow-up actions
        Regex("open (.+?)(?:'s)? chat").find(clause)?.let { m ->
            val contact = m.groupValues[1].trim()
            return ParsedCommand(clause, clause, "whatsapp", CommandIntentCategory.WHATSAPP, listOf(CommandStep(CommandActionType.OPEN_CHAT, contact)), 0.93f)
        }

        if (clause in setOf("send this message", "send message", "send it", "message bhejo")) {
            val recipient = lastEntity.orEmpty()
            val msg = contextManager.context.value.lastComposedMessage.orEmpty()
            return ParsedCommand(
                rawText = clause,
                normalizedText = clause,
                application = "whatsapp",
                category = CommandIntentCategory.WHATSAPP,
                steps = listOf(CommandStep(CommandActionType.SEND_MESSAGE, recipient, msg, requiresConfirmation = true)),
                confidence = 0.90f,
            )
        }

        Regex("(?:type|likho) (.+)").find(clause)?.let { m ->
            val textToType = m.groupValues[1].trim()
            return single(clause, CommandIntentCategory.UNIVERSAL_ACCESSIBILITY, CommandStep(CommandActionType.TYPE_TEXT, textToType), 0.91f)
        }

        // Search inside contextual app ("search lucky_jogi" after "open instagram")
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
                            CommandStep(CommandActionType.SEARCH, user),
                            CommandStep(CommandActionType.OPEN_PROFILE, user),
                        ),
                        confidence = 0.91f,
                    )
                }
                "whatsapp" -> ParsedCommand(clause, clause, "whatsapp", CommandIntentCategory.WHATSAPP, listOf(CommandStep(CommandActionType.OPEN_CHAT, rawQuery)), 0.91f)
                "youtube" -> ParsedCommand(clause, clause, "youtube", CommandIntentCategory.YOUTUBE, listOf(CommandStep(CommandActionType.SEARCH, rawQuery)), 0.91f)
                "chrome" -> ParsedCommand(clause, clause, "chrome", CommandIntentCategory.BROWSER, listOf(CommandStep(CommandActionType.SEARCH_WEB, rawQuery)), 0.91f)
                else -> ParsedCommand(clause, clause, null, CommandIntentCategory.BROWSER, listOf(CommandStep(CommandActionType.SEARCH_WEB, rawQuery)), 0.80f)
            }
        }

        // Open App (English + Hinglish: "open instagram", "instagram kholo", "whatsapp open karo")
        Regex("^open (.+)$").find(clause)?.let { m ->
            val app = m.groupValues[1].trim()
            val normalizedApp = canonicalAppTag(app)
            return ParsedCommand(
                rawText = clause,
                normalizedText = clause,
                application = normalizedApp,
                category = categoryForApp(normalizedApp),
                steps = listOf(CommandStep(CommandActionType.OPEN_APP, app)),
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
                steps = listOf(CommandStep(CommandActionType.OPEN_APP, app)),
                confidence = 0.93f,
            )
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

    private fun canonicalAppTag(rawApp: String): String {
        val lower = rawApp.trim().lowercase()
        return when {
            lower.contains("instagram") || lower == "insta" || lower == "ig" -> "instagram"
            lower.contains("whatsapp") || lower == "wa" -> "whatsapp"
            lower.contains("youtube") || lower == "yt" -> "youtube"
            lower.contains("chrome") || lower == "browser" -> "chrome"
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
