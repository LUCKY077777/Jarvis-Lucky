package com.lucky.jarvis.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import com.lucky.jarvis.data.preferences.JarvisPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class TranslationTurn(
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class TranslatorState(
    val isActive: Boolean = false,
    val sourceLang: String = "hi-IN",
    val targetLang: String = "en-IN",
    val turns: List<TranslationTurn> = emptyList(),
    val hindiVoiceAvailable: Boolean = false,
    val englishVoiceAvailable: Boolean = false,
)

/**
 * Offline-capable two-way spoken & phrase translator between English and Hindi/Hinglish.
 * Uses local phrase dictionary + word-by-word fallback and Android offline TextToSpeech.
 */
@Singleton
class VoiceTranslatorManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ttsManager: TextToSpeechManager,
) {
    private val _state = MutableStateFlow(TranslatorState())
    val state: StateFlow<TranslatorState> = _state.asStateFlow()

    private val enToHiPhrases = linkedMapOf(
        "hello" to "नमस्ते (Namaste)",
        "hi" to "नमस्ते (Namaste)",
        "how are you" to "आप कैसे हैं? (Aap kaise hain?)",
        "i am fine" to "मैं ठीक हूँ (Main theek hoon)",
        "thank you" to "धन्यवाद (Dhanyavaad)",
        "please wait" to "कृपया रुकिए (Kripya rukiye)",
        "what is your name" to "आपका नाम क्या है? (Aapka naam kya hai?)",
        "where are you going" to "आप कहाँ जा रहे हैं? (Aap kahaan ja rahe hain?)",
        "i need help" to "मुझे मदद चाहिए (Mujhe madad chahiye)",
        "how much does this cost" to "इसकी कीमत कितनी है? (Iski keemat kitni hai?)",
        "call me later" to "मुझे बाद में कॉल करें (Mujhe baad mein call karein)",
        "good morning" to "सुप्रभात (Suprabhat)",
        "good night" to "शुभ रात्रि (Shubh ratri)",
        "yes" to "हाँ (Haan)",
        "no" to "नहीं (Nahi)",
        "sorry" to "माफ़ कीजिए (Maaf kijiye)",
        "excuse me" to "सुनिए (Suniye)",
    )

    private val hiToEnPhrases = linkedMapOf(
        "namaste" to "Hello",
        "नमस्ते" to "Hello",
        "aap kaise hain" to "How are you?",
        "main theek hoon" to "I am fine",
        "dhanyavaad" to "Thank you",
        "shukriya" to "Thank you",
        "madad chahiye" to "I need help",
        "kitna hua" to "How much is it?",
        "kahaan ja rahe ho" to "Where are you going?",
        "baad mein baat karte hain" to "Let's talk later",
        "ruko" to "Please wait",
        "haan" to "Yes",
        "nahi" to "No",
        "maaf kijiye" to "Sorry",
    )

    private val enToHiWords = mapOf(
        "water" to "पानी (paani)",
        "food" to "खाना (khaana)",
        "home" to "घर (ghar)",
        "school" to "स्कूल",
        "hospital" to "अस्पताल",
        "train" to "ट्रेन",
        "bus" to "बस",
        "money" to "पैसे",
        "time" to "समय",
        "today" to "आज",
        "tomorrow" to "कल",
        "now" to "अभी",
        "open" to "खोलो",
        "close" to "बंद करो",
        "good" to "अच्छा",
        "bad" to "बुरा",
    )

    private val hiToEnWords = mapOf(
        "paani" to "water",
        "pani" to "water",
        "khaana" to "food",
        "khana" to "food",
        "ghar" to "home",
        "samay" to "time",
        "aaj" to "today",
        "kal" to "tomorrow",
        "abhi" to "now",
        "madad" to "help",
        "paisa" to "money",
        "paise" to "money",
        "accha" to "good",
        "acha" to "good",
        "theek" to "fine",
        "kya" to "what",
        "kab" to "when",
        "kahaan" to "where",
    )

    fun refreshVoicePacks() {
        val voices = ttsManager.availableOfflineVoices.value
        val hasHi = voices.any { it.locale.language.equals("hi", true) }
        val hasEn = voices.any { it.locale.language.equals("en", true) }
        _state.value = _state.value.copy(
            hindiVoiceAvailable = hasHi,
            englishVoiceAvailable = hasEn,
        )
    }

    fun startSession(sourceLang: String = "en-IN", targetLang: String = "hi-IN") {
        refreshVoicePacks()
        _state.value = _state.value.copy(
            isActive = true,
            sourceLang = sourceLang,
            targetLang = targetLang,
        )
    }

    fun stopSession() {
        _state.value = _state.value.copy(isActive = false)
    }

    fun swapDirections() {
        val cur = _state.value
        _state.value = cur.copy(sourceLang = cur.targetLang, targetLang = cur.sourceLang)
    }

    fun translateText(input: String, toHindi: Boolean): String {
        val clean = input.trim().lowercase()
        if (clean.isBlank()) return ""

        val phraseTable = if (toHindi) enToHiPhrases else hiToEnPhrases
        phraseTable[clean]?.let { return it }
        phraseTable.entries.firstOrNull { clean.contains(it.key) }?.let { entry ->
            if (clean.length <= entry.key.length + 10) return entry.value
        }

        val wordMap = if (toHindi) enToHiWords else hiToEnWords
        val tokens = input.trim().split(Regex("\\s+"))
        var matchedAny = false
        val mapped = tokens.map { tok ->
            val key = tok.lowercase().trim(',', '.', '?', '!')
            val sub = wordMap[key]
            if (sub != null) {
                matchedAny = true
                sub
            } else tok
        }.joinToString(" ")

        return if (matchedAny) mapped else {
            if (toHindi) "[Hinglish offline gloss]: $input" else "[English offline gloss]: $input"
        }
    }

    suspend fun translateTurnAndSpeak(input: String, prefs: JarvisPreferences): TranslationTurn {
        val cur = _state.value
        val toHindi = cur.targetLang.startsWith("hi", ignoreCase = true)
        val translated = translateText(input, toHindi)
        val turn = TranslationTurn(
            sourceText = input,
            translatedText = translated,
            sourceLang = cur.sourceLang,
            targetLang = cur.targetLang,
        )
        _state.value = cur.copy(turns = (listOf(turn) + cur.turns).take(30))

        val speakPrefs = prefs.copy(
            responseLanguage = cur.targetLang,
            silentMode = false,
        )
        ttsManager.speakAndAwait(translated.substringBefore(" (").ifBlank { translated }, speakPrefs)
        return turn
    }

    fun isHindiLocaleSupported(): Boolean =
        ttsManager.availableOfflineVoices.value.any { it.locale.language == Locale("hi").language }
}
