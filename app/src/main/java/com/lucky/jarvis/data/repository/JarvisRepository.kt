package com.lucky.jarvis.data.repository

import android.content.Context
import com.lucky.jarvis.data.database.AppAliasDao
import com.lucky.jarvis.data.database.AppAliasEntity
import com.lucky.jarvis.data.database.CommandHistoryDao
import com.lucky.jarvis.data.database.CommandHistoryEntity
import com.lucky.jarvis.data.database.CustomCommandDao
import com.lucky.jarvis.data.database.CustomCommandEntity
import com.lucky.jarvis.data.database.OfflineModelDao
import com.lucky.jarvis.data.database.OfflineModelEntity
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
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JarvisRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val customCommandDao: CustomCommandDao,
    private val historyDao: CommandHistoryDao,
    private val aliasDao: AppAliasDao,
    private val modelDao: OfflineModelDao,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    val customCommands: Flow<List<CustomCommandEntity>> = customCommandDao.observeAll()
    val commandHistory: Flow<List<CommandHistoryEntity>> = historyDao.observeRecent()
    val appAliases: Flow<List<AppAliasEntity>> = aliasDao.observeAll()
    val offlineModels: Flow<List<OfflineModelEntity>> = modelDao.observeAll()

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
                description = "Open-vocabulary Zipformer keyword spotting model for 'Hey Jarvis' (~18 MB).",
            ),
        )
        // Preserve existing installed state when seeding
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
                rawTranscript = rawTranscript,
                normalizedCommand = normalizedCommand,
                category = category,
                targetApp = targetApp,
                status = status,
                responseText = responseText,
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

    suspend fun downloadAndExtractModel(model: OfflineModelEntity): Result<String> = withContext(Dispatchers.IO) {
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

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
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
            }

            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()

            modelDao.updateStatus(model.modelId, "DOWNLOADING", 90, null)
            if (model.archiveType == "ZIP") {
                extractZip(tempFile, targetDir)
            } else {
                extractTarBz2(tempFile, targetDir)
            }

            // If archive extracted a single nested root folder, resolve to it so Vosk/Sherpa finds files directly
            val resolvedDir = resolveModelRootDir(targetDir)
            tempFile.delete()
            modelDao.updateStatus(model.modelId, "INSTALLED", 100, resolvedDir.absolutePath)
            Result.success(resolvedDir.absolutePath)
        } catch (t: Throwable) {
            tempFile.delete()
            modelDao.updateStatus(model.modelId, "ERROR", 0, null)
            Result.failure(t)
        }
    }

    suspend fun deleteInstalledModel(model: OfflineModelEntity) = withContext(Dispatchers.IO) {
        val modelsRoot = File(context.filesDir, "jarvis_models")
        File(modelsRoot, model.modelId).deleteRecursively()
        modelDao.updateStatus(model.modelId, "NOT_INSTALLED", 0, null)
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
                    FileOutputStream(outFile).use { fos ->
                        zis.copyTo(fos)
                    }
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
                        FileOutputStream(outFile).use { fos ->
                            tarIn.copyTo(fos)
                        }
                    }
                    entry = tarIn.nextEntry
                }
            }
        }
    }
}
