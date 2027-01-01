package com.example.voicecraft.asr

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.vosk.Model
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

data class AsrLanguage(
    val code: String,
    val displayName: String,
    val modelDirName: String,
    val downloadUrl: String
)

object VoskModelManager {

    val supportedLanguages = listOf(
        AsrLanguage(
            code = "en-US",
            displayName = "English (US) ~40MB",
            modelDirName = "vosk-model-small-en-us-0.15",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
        ),
        AsrLanguage(
            code = "es",
            displayName = "Spanish ~39MB",
            modelDirName = "vosk-model-small-es-0.42",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip"
        ),
        AsrLanguage(
            code = "fr",
            displayName = "French ~41MB",
            modelDirName = "vosk-model-small-fr-0.22",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-fr-0.22.zip"
        ),
        AsrLanguage(
            code = "de",
            displayName = "German ~45MB",
            modelDirName = "vosk-model-small-de-0.15",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-de-0.15.zip"
        ),
        AsrLanguage(
            code = "hi",
            displayName = "Hindi ~42MB",
            modelDirName = "vosk-model-small-hi-0.22",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip"
        ),
        AsrLanguage(
            code = "pt",
            displayName = "Portuguese ~31MB",
            modelDirName = "vosk-model-small-pt-0.3",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip"
        ),
        AsrLanguage(
            code = "ru",
            displayName = "Russian ~45MB",
            modelDirName = "vosk-model-small-ru-0.22",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip"
        ),
        AsrLanguage(
            code = "zh",
            displayName = "Chinese ~42MB",
            modelDirName = "vosk-model-small-cn-0.22",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-cn-0.22.zip"
        )
    )

    private var cachedLangCode: String? = null
    private var cachedModel: Model? = null

    fun isModelDownloaded(context: Context, lang: AsrLanguage): Boolean {
        val dir = File(File(context.filesDir, "vosk_models"), lang.modelDirName)
        return dir.exists() && dir.isDirectory && (dir.listFiles()?.isNotEmpty() == true)
    }

    suspend fun getOrDownloadModel(
        context: Context,
        lang: AsrLanguage,
        onStatus: (String) -> Unit
    ): Model = withContext(Dispatchers.IO) {
        if (cachedLangCode == lang.code && cachedModel != null) {
            return@withContext cachedModel!!
        }

        val modelsRoot = File(context.filesDir, "vosk_models").apply { mkdirs() }
        val modelDir = File(modelsRoot, lang.modelDirName)

        if (!isModelDownloaded(context, lang)) {
            val zipFile = File(context.cacheDir, "${lang.modelDirName}.zip")
            onStatus("Downloading ${lang.displayName} model...")
            downloadFile(lang.downloadUrl, zipFile) { pct ->
                onStatus("Downloading ${lang.displayName}: $pct%")
            }

            onStatus("Extracting ${lang.displayName} model...")
            unzip(zipFile, modelsRoot)
            zipFile.delete()
        }

        if (!modelDir.exists()) {
            throw IllegalStateException("Model folder not found after extraction: ${modelDir.absolutePath}")
        }

        onStatus("Loading ASR model into memory...")
        cachedModel?.close()
        val loaded = Model(modelDir.absolutePath)
        cachedModel = loaded
        cachedLangCode = lang.code
        loaded
    }

    private fun downloadFile(urlStr: String, dest: File, onProgress: (Int) -> Unit) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
        }
        conn.connect()
        if (conn.responseCode !in 200..299) {
            throw RuntimeException("Failed to download model (HTTP ${conn.responseCode})")
        }
        val total = conn.contentLength.toLong()
        var downloaded = 0L
        var lastPct = -1

        BufferedInputStream(conn.inputStream).use { input ->
            FileOutputStream(dest).use { output ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    output.write(buf, 0, read)
                    downloaded += read
                    if (total > 0) {
                        val pct = ((downloaded * 100) / total).toInt()
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                }
            }
        }
        conn.disconnect()
    }

    private fun unzip(zipFile: File, targetDir: File) {
        val canonicalTarget = targetDir.canonicalPath
        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val entry = zis.nextEntry ?: break
                val outFile = File(targetDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
                    throw SecurityException("Invalid zip entry path: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val count = zis.read(buf)
                            if (count == -1) break
                            fos.write(buf, 0, count)
                        }
                    }
                }
                zis.closeEntry()
            }
        }
    }
}