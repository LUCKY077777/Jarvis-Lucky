package com.lucky.jarvis.data.repository

import android.content.Context
import com.lucky.jarvis.data.database.AppAliasDao
import com.lucky.jarvis.data.database.AppAliasEntity
import com.lucky.jarvis.data.database.AutomationRuleDao
import com.lucky.jarvis.data.database.AutomationRuleEntity
import com.lucky.jarvis.data.database.ChatMessageDao
import com.lucky.jarvis.data.database.ChatMessageEntity
import com.lucky.jarvis.data.database.CommandHistoryDao
import com.lucky.jarvis.data.database.CommandHistoryEntity
import com.lucky.jarvis.data.database.CustomCommandDao
import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.data.database.MemoryDao
import com.lucky.jarvis.data.database.MemoryItemEntity
import com.lucky.jarvis.data.database.ModePresetDao
import com.lucky.jarvis.data.database.ModePresetEntity
import com.lucky.jarvis.data.database.OfflineModelDao
import com.lucky.jarvis.data.database.OfflineModelEntity
import com.lucky.jarvis.data.database.PairedPcDao
import com.lucky.jarvis.data.database.PairedPcEntity
import com.lucky.jarvis.data.database.SpeakerProfileDao
import com.lucky.jarvis.data.database.SpeakerProfileEntity
import com.lucky.jarvis.data.database.StudySessionDao
import com.lucky.jarvis.data.database.StudySessionEntity
import com.lucky.jarvis.domain.model.CustomActionType
import com.lucky.jarvis.domain.model.CustomCommandAction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

data class CapabilityMatrixEntry(
    val feature: String,
    val offlineSupport: String,
    val requirement: String,
    val statusNote: String,
)

@Singleton
class JarvisRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val customCommandDao: CustomCommandDao,
    private val historyDao: CommandHistoryDao,
    private val aliasDao: AppAliasDao,
    private val modelDao: OfflineModelDao,
    private val memoryDao: MemoryDao,
    private val chatMessageDao: ChatMessageDao,
    private val automationRuleDao: AutomationRuleDao,
    private val modePresetDao: ModePresetDao,
    private val studySessionDao: StudySessionDao,
    private val pairedPcDao: PairedPcDao,
    private val speakerProfileDao: SpeakerProfileDao,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    val customCommands: Flow<List<CustomCommandEntity>> = customCommandDao.observeAll()
    val commandHistory: Flow<List<CommandHistoryEntity>> = historyDao.observeRecent()
    val appAliases: Flow<List<AppAliasEntity>> = aliasDao.observeAll()
    val offlineModels: Flow<List<OfflineModelEntity>> = modelDao.observeAll()
    val memories: Flow<List<MemoryItemEntity>> = memoryDao.observeAll()
    val chatMessages: Flow<List<ChatMessageEntity>> = chatMessageDao.observeAll()
    val automationRules: Flow<List<AutomationRuleEntity>> = automationRuleDao.observeAll()
    val modePresets: Flow<List<ModePresetEntity>> = modePresetDao.observeAll()
    val studySessions: Flow<List<StudySessionEntity>> = studySessionDao.observeAll()
    val pairedPcs: Flow<List<PairedPcEntity>> = pairedPcDao.observeAll()
    val speakerProfiles: Flow<List<SpeakerProfileEntity>> = speakerProfileDao.observeAll()

    @Volatile
    private var downloadCancelledModelId: String? = null

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (customCommandDao.count() == 0) {
            val studyActions = listOf(
                CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.OPEN_APP, "calculator"),
                CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.SET_MEDIA_VOLUME, "20"),
            )
            val entertainmentActions = listOf(
                CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.OPEN_APP, "youtube"),
                CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.SET_MEDIA_VOLUME, "60"),
            )
            val nightActions = listOf(
                CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.ADJUST_VOLUME, "mute"),
                CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.TOGGLE_FLASHLIGHT, "off"),
            )
            customCommandDao.insert(
                CustomCommandEntity(
                    triggerPhrase = "study mode",
                    description = "Opens Calculator and lowers media volume to 20%.",
                    actionsJson = json.encodeToString(studyActions),
                )
            )
            customCommandDao.insert(
                CustomCommandEntity(
                    triggerPhrase = "entertainment mode",
                    description = "Opens YouTube and sets media volume to 60%.",
                    actionsJson = json.encodeToString(entertainmentActions),
                )
            )
            customCommandDao.insert(
                CustomCommandEntity(
                    triggerPhrase = "quiet mode",
                    description = "Mutes media volume and turns flashlight off.",
                    actionsJson = json.encodeToString(nightActions),
                )
            )
        }

        if (modePresetDao.count() == 0) {
            modePresetDao.upsertAll(defaultModePresets())
        }

        if (automationRuleDao.count() == 0) {
            automationRuleDao.insert(
                AutomationRuleEntity(
                    name = "Headphones Connected -> Quiet Reminder",
                    triggerType = "HEADPHONES_CONNECTED",
                    triggerValue = "wired_or_bt",
                    conditionJson = "quiet_hours_safe",
                    actionsJson = json.encodeToString(
                        listOf(
                            CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.SET_MEDIA_VOLUME, "35"),
                        )
                    ),
                    cooldownMinutes = 20,
                    isEnabled = false,
                )
            )
            automationRuleDao.insert(
                AutomationRuleEntity(
                    name = "Low Battery <= 15% -> Power Save Hint",
                    triggerType = "LOW_BATTERY",
                    triggerValue = "15",
                    conditionJson = "",
                    actionsJson = json.encodeToString(
                        listOf(
                            CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.TOGGLE_FLASHLIGHT, "off"),
                        )
                    ),
                    cooldownMinutes = 60,
                    isEnabled = false,
                )
            )
        }

        if (chatMessageDao.count() == 0) {
            chatMessageDao.insert(
                ChatMessageEntity(
                    isFromUser = false,
                    text = "Namaste! I'm Lucky, your offline-first Android voice assistant. Tap the mic, say \"Hey Lucky\" (or \"Hey Jarvis\"), or type a command below.",
                    actionSummary = "OFFLINE VOICE READY",
                )
            )
        }

        val models = listOf(
            OfflineModelEntity(
                modelId = "vosk-model-small-en-in-0.4",
                name = "Vosk Small English (India)",
                languageCode = "en-IN",
                engineType = "VOSK",
                sizeMb = 36,
                downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip",
                archiveType = "ZIP",
                license = "Apache-2.0",
                description = "Lightweight Indian English & Hinglish offline ASR + grammar KWS (~36 MB).",
            ),
            OfflineModelEntity(
                modelId = "vosk-model-small-en-us-0.15",
                name = "Vosk Small English (US)",
                languageCode = "en-US",
                engineType = "VOSK",
                sizeMb = 40,
                downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
                archiveType = "ZIP",
                license = "Apache-2.0",
                description = "Lightweight US English offline speech model (~40 MB).",
            ),
            OfflineModelEntity(
                modelId = "vosk-model-small-hi-0.22",
                name = "Vosk Small Hindi (हिन्दी)",
                languageCode = "hi-IN",
                engineType = "VOSK",
                sizeMb = 42,
                downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip",
                archiveType = "ZIP",
                license = "Apache-2.0",
                description = "Compact offline Hindi speech recognition model (~42 MB).",
            ),
            OfflineModelEntity(
                modelId = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M",
                name = "Sherpa-ONNX Zipformer KWS (EN)",
                languageCode = "en",
                engineType = "SHERPA_KWS",
                sizeMb = 18,
                downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/kws-models/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2",
                archiveType = "TAR_BZ2",
                license = "Apache-2.0",
                description = "Open-vocabulary Zipformer keyword spotting model (~18 MB).",
            ),
        )
        val merged = models.map { fresh ->
            val existing = modelDao.getById(fresh.modelId)
            if (existing != null && existing.status == "INSTALLED" && existing.localPath != null && File(existing.localPath).exists()) {
                fresh.copy(status = "INSTALLED", progressPercent = 100, localPath = existing.localPath)
            } else {
                fresh
            }
        }
        modelDao.upsertAll(merged)
    }

    private fun defaultModePresets(): List<ModePresetEntity> = listOf(
        ModePresetEntity(
            presetKey = "study",
            title = "Study Mode",
            description = "Media volume 20%, ringer vibrate, calm screen brightness 55%.",
            targetVolumePercent = 20,
            targetBrightnessPercent = 55,
            ringerMode = "vibrate",
            actionsJson = json.encodeToString(
                listOf(CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.SET_MEDIA_VOLUME, "20"))
            ),
        ),
        ModePresetEntity(
            presetKey = "good_night",
            title = "Good Night Mode",
            description = "Mutes media, ringer silent, flashlight off, low brightness 15%.",
            targetVolumePercent = 0,
            targetBrightnessPercent = 15,
            ringerMode = "silent",
            actionsJson = json.encodeToString(
                listOf(
                    CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.ADJUST_VOLUME, "mute"),
                    CustomCommandAction(UUID.randomUUID().toString(), CustomActionType.TOGGLE_FLASHLIGHT, "off"),
                )
            ),
        ),
        ModePresetEntity(
            presetKey = "good_morning",
            title = "Good Morning Mode",
            description = "Normal ringer, volume 55%, brightness 70%, daily briefing ready.",
            targetVolumePercent = 55,
            targetBrightnessPercent = 70,
            ringerMode = "normal",
        ),
        ModePresetEntity(
            presetKey = "gaming",
            title = "Gaming Mode",
            description = "Media volume 75%, brightness 85%, vibrate alerts.",
            targetVolumePercent = 75,
            targetBrightnessPercent = 85,
            ringerMode = "vibrate",
        ),
        ModePresetEntity(
            presetKey = "travel",
            title = "Travel Mode",
            description = "Volume 65%, brightness 80%, outdoor visibility boost.",
            targetVolumePercent = 65,
            targetBrightnessPercent = 80,
            ringerMode = "normal",
        ),
    )

    // --- Memories ---

    suspend fun addMemory(
        title: String,
        content: String,
        source: String = "USER",
        category: String = "MEMORY",
        isPinned: Boolean = false,
        dueTimeLabel: String = "",
    ): Long = memoryDao.insert(
        MemoryItemEntity(
            title = title.trim(),
            content = content.trim(),
            source = source,
            category = category,
            isPinned = isPinned,
            dueTimeLabel = dueTimeLabel,
        )
    )

    suspend fun toggleMemoryPinned(item: MemoryItemEntity) {
        memoryDao.update(item.copy(isPinned = !item.isPinned))
    }

    suspend fun deleteMemory(id: Long) = memoryDao.deleteById(id)

    suspend fun clearAllMemories() = memoryDao.clearAll()

    suspend fun forgetMemoriesMatching(topic: String): Int {
        val needle = topic.trim().lowercase()
        if (needle.isBlank()) return 0
        val all = memoryDao.getAllOnce()
        val matches = all.filter {
            it.title.lowercase().contains(needle) ||
                it.content.lowercase().contains(needle) ||
                it.category.lowercase().contains(needle)
        }
        matches.forEach { memoryDao.deleteById(it.id) }
        return matches.size
    }

    suspend fun getAllMemoriesOnce(): List<MemoryItemEntity> = memoryDao.getAllOnce()

    suspend fun replaceMemoriesBySource(source: String, fresh: List<MemoryItemEntity>) {
        memoryDao.deleteBySource(source)
        fresh.forEach { memoryDao.insert(it) }
    }

    // --- Chat ---

    suspend fun appendChatMessage(
        isFromUser: Boolean,
        text: String,
        actionSummary: String? = null,
        status: String = "DONE",
    ): Long = chatMessageDao.insert(
        ChatMessageEntity(
            isFromUser = isFromUser,
            text = text,
            actionSummary = actionSummary,
            status = status,
        )
    )

    suspend fun clearChatHistory() {
        chatMessageDao.clearAll()
        chatMessageDao.insert(
            ChatMessageEntity(
                isFromUser = false,
                text = "New session started. Main aapki kya madad kar sakta hoon?",
                actionSummary = "NEW SESSION",
            )
        )
    }

    // --- Custom Commands & Teach Me Once ---

    fun decodeActions(actionsJson: String): List<CustomCommandAction> =
        runCatching { json.decodeFromString<List<CustomCommandAction>>(actionsJson) }
            .getOrDefault(emptyList())

    fun encodeActions(actions: List<CustomCommandAction>): String =
        json.encodeToString(actions)

    suspend fun saveCustomCommand(
        id: Long = 0,
        triggerPhrase: String,
        description: String,
        actions: List<CustomCommandAction>,
        isEnabled: Boolean = true,
    ) {
        val now = System.currentTimeMillis()
        val entity = CustomCommandEntity(
            id = id,
            triggerPhrase = triggerPhrase.trim().lowercase(),
            description = description.trim(),
            actionsJson = encodeActions(actions),
            isEnabled = isEnabled,
            updatedAt = now,
            createdAt = now,
        )
        if (id == 0L) customCommandDao.insert(entity) else customCommandDao.update(entity)
    }

    suspend fun toggleCustomCommand(entity: CustomCommandEntity) {
        customCommandDao.update(entity.copy(isEnabled = !entity.isEnabled, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteCustomCommand(id: Long) = customCommandDao.deleteById(id)
    suspend fun getEnabledCustomCommands(): List<CustomCommandEntity> = customCommandDao.getEnabledOnce()
    suspend fun markCustomCommandUsed(id: Long) = customCommandDao.incrementUsage(id)

    // --- Automation Rules ---

    suspend fun saveAutomationRule(rule: AutomationRuleEntity): Long = automationRuleDao.insert(rule)
    suspend fun updateAutomationRule(rule: AutomationRuleEntity) = automationRuleDao.update(rule)
    suspend fun toggleAutomationRule(rule: AutomationRuleEntity) {
        automationRuleDao.update(rule.copy(isEnabled = !rule.isEnabled))
    }
    suspend fun markRuleTriggered(ruleId: Long, nowMs: Long = System.currentTimeMillis()) =
        automationRuleDao.markTriggered(ruleId, nowMs)
    suspend fun getEnabledRulesOnce(): List<AutomationRuleEntity> = automationRuleDao.getEnabledOnce()
    suspend fun deleteAutomationRule(id: Long) = automationRuleDao.deleteById(id)

    // --- Editable Presets ---

    suspend fun getPreset(key: String): ModePresetEntity? = modePresetDao.getByKey(key)
    suspend fun getAllPresetsOnce(): List<ModePresetEntity> = modePresetDao.getAllOnce()
    suspend fun upsertPreset(preset: ModePresetEntity) = modePresetDao.upsert(preset)

    // --- Study Sessions ---

    suspend fun saveStudySession(session: StudySessionEntity): Long = studySessionDao.insert(session)
    suspend fun deleteStudySession(id: Long) = studySessionDao.deleteById(id)

    // --- Paired PCs ---

    suspend fun getActivePairedPc(): PairedPcEntity? = pairedPcDao.getActivePc()
    suspend fun savePairedPc(pc: PairedPcEntity) = pairedPcDao.upsert(pc)
    suspend fun deletePairedPc(pcId: String) = pairedPcDao.deleteById(pcId)

    // --- History & Aliases ---

    suspend fun logCommandHistory(
        rawTranscript: String,
        normalizedCommand: String,
        category: String,
        targetApp: String?,
        status: String,
        responseText: String,
        executionTimeMs: Long = 0L,
    ) {
        historyDao.insert(
            CommandHistoryEntity(
                rawTranscript = redactSensitiveTokens(rawTranscript),
                normalizedCommand = redactSensitiveTokens(normalizedCommand),
                category = category,
                targetApp = targetApp,
                status = status,
                responseText = redactSensitiveTokens(responseText),
                executionTimeMs = executionTimeMs,
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)
    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun addAppAlias(alias: String, packageName: String, appLabel: String) {
        aliasDao.insert(
            AppAliasEntity(
                alias = alias.trim().lowercase(),
                packageName = packageName,
                appLabel = appLabel,
                isCustom = true,
            )
        )
    }

    suspend fun deleteAppAlias(id: Long) = aliasDao.deleteById(id)
    suspend fun getAllAliasesOnce(): List<AppAliasEntity> = aliasDao.getAllOnce()
    suspend fun getInstalledModelsOnce(): List<OfflineModelEntity> = modelDao.getInstalledOnce()

    // --- Offline Models with Integrity & Cancel ---

    fun cancelModelDownload(modelId: String) {
        downloadCancelledModelId = modelId
    }

    suspend fun downloadAndExtractModel(
        model: OfflineModelEntity,
        expectedSha256: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        downloadCancelledModelId = null
        val modelsRoot = File(context.filesDir, "jarvis_models").apply { mkdirs() }
        val targetDir = File(modelsRoot, model.modelId)
        val tempFile = File(context.cacheDir, "${model.modelId}.download")

        try {
            modelDao.updateStatus(model.modelId, "DOWNLOADING", 1, null)

            val request = Request.Builder().url(model.downloadUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    modelDao.updateStatus(model.modelId, "ERROR", 0, null)
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val body = response.body ?: run {
                    modelDao.updateStatus(model.modelId, "ERROR", 0, null)
                    return@withContext Result.failure(IllegalStateException("Empty response body"))
                }
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastReportedProgress = 0
                val digest = MessageDigest.getInstance("SHA-256")

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (downloadCancelledModelId == model.modelId) {
                                tempFile.delete()
                                modelDao.updateStatus(model.modelId, "NOT_INSTALLED", 0, null)
                                return@withContext Result.failure(IllegalStateException("Download cancelled by user"))
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 85) / totalBytes).toInt().coerceIn(1, 85)
                                if (pct >= lastReportedProgress + 5) {
                                    lastReportedProgress = pct
                                    modelDao.updateStatus(model.modelId, "DOWNLOADING", pct, null)
                                }
                            }
                        }
                    }
                }

                if (!expectedSha256.isNullOrBlank()) {
                    val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualHex.equals(expectedSha256.trim(), ignoreCase = true)) {
                        tempFile.delete()
                        modelDao.updateStatus(model.modelId, "ERROR", 0, null)
                        return@withContext Result.failure(SecurityException("Model SHA-256 mismatch"))
                    }
                }
            }

            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()

            modelDao.updateStatus(model.modelId, "DOWNLOADING", 90, null)
            if (model.archiveType == "ZIP") {
                extractZip(tempFile, targetDir)
            } else {
                extractTarBz2(tempFile, targetDir)
            }

            val resolvedDir = resolveModelRootDir(targetDir)
            tempFile.delete()
            modelDao.updateStatus(model.modelId, "INSTALLED", 100, resolvedDir.absolutePath)
            Result.success(resolvedDir.absolutePath)
        } catch (t: Throwable) {
            tempFile.delete()
            val status = if (downloadCancelledModelId == model.modelId) "NOT_INSTALLED" else "ERROR"
            modelDao.updateStatus(model.modelId, status, 0, null)
            Result.failure(t)
        }
    }

    suspend fun deleteInstalledModel(model: OfflineModelEntity) = withContext(Dispatchers.IO) {
        val modelsRoot = File(context.filesDir, "jarvis_models")
        File(modelsRoot, model.modelId).deleteRecursively()
        modelDao.updateStatus(model.modelId, "NOT_INSTALLED", 0, null)
    }

    fun getCapabilityMatrix(): List<CapabilityMatrixEntry> = listOf(
        CapabilityMatrixEntry("Voice Commands & App Control", "100% Offline", "Mic + Accessibility", "Works without internet"),
        CapabilityMatrixEntry("Wake Word ('Hey Lucky' / 'Hey Jarvis')", "100% Offline", "Vosk/Sherpa pack or Android Speech", "Zero cloud account"),
        CapabilityMatrixEntry("Screen Numbers, Grid & Auto-Scroll", "100% Offline", "Accessibility Service", "Works across apps"),
        CapabilityMatrixEntry("Two-Way EN <-> HI Translator", "100% Offline", "Mic + TTS", "Built-in phrase & word engine"),
        CapabilityMatrixEntry("Teach Me Once, Rules & Presets", "100% Offline", "Accessibility Service", "Stored locally in Room"),
        CapabilityMatrixEntry("PDF Study Notes, Viva & Quiz", "100% Offline", "SAF file pick", "Local PdfRenderer + parser"),
        CapabilityMatrixEntry("SAF File Finder & Duplicate Check", "100% Offline", "SAF folder grant", "Zero storage permission"),
        CapabilityMatrixEntry("Camera Vision, Gestures & Gaze", "100% Offline (Opt-in)", "Camera permission", "Foreground only; no frames saved"),
        CapabilityMatrixEntry("Offline Speech Model Download", "One-time Internet", "Network only during download", "SHA-256 + cancel supported"),
        CapabilityMatrixEntry("Windows PC Companion", "Local Wi-Fi / LAN", "Paired PC Server", "HMAC signed; pre-approved ops"),
    )

    fun redactSensitiveTokens(input: String): String {
        return input
            .replace(Regex("\\b\\d{4,8}\\b(?=\\s*(?:otp|pin|code|cvv))", RegexOption.IGNORE_CASE), "[REDACTED_CODE]")
            .replace(Regex("(?<=otp[:\\s])\\d{4,8}", RegexOption.IGNORE_CASE), "[REDACTED_OTP]")
            .replace(Regex("(?<=secret=|token=|hmac=)[A-Za-z0-9_\\-]{8,}", RegexOption.IGNORE_CASE), "[REDACTED_SECRET]")
    }

    suspend fun buildRedactedDiagnosticSummary(): String {
        val models = modelDao.getInstalledOnce().map { "${it.modelId}:${it.status}" }
        val ruleCount = automationRuleDao.getEnabledOnce().size
        val historyCount = historyDao.observeRecent()
        return buildString {
            appendLine("Lucky Diagnostic Summary (Privacy Redacted)")
            appendLine("Installed Offline Models: ${models.ifEmpty { listOf("None") }.joinToString(", ")}")
            appendLine("Enabled Automation Rules: $ruleCount")
            appendLine("Raw Audio Saved: NO | Camera Frames Saved: NO | Notification OTPs Logged: NO")
        }
    }

    private fun resolveModelRootDir(baseDir: File): File {
        val children = baseDir.listFiles()?.filter { !it.name.startsWith(".") } ?: return baseDir
        if (children.size == 1 && children.first().isDirectory) {
            return children.first()
        }
        return baseDir
    }

    private fun extractZip(zipFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalPath
        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalDest + File.separator)) {
                    throw SecurityException("Zip path traversal blocked: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun extractTarBz2(archiveFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalPath
        BZip2CompressorInputStream(BufferedInputStream(archiveFile.inputStream())).use { bzIn ->
            TarArchiveInputStream(bzIn).use { tarIn ->
                var entry = tarIn.nextEntry
                while (entry != null) {
                    val outFile = File(destDir, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalDest + File.separator)) {
                        throw SecurityException("Tar path traversal blocked: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos -> tarIn.copyTo(fos) }
                    }
                    entry = tarIn.nextEntry
                }
            }
        }
    }
}
