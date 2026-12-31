package com.tinyflow.app.models

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import kotlin.coroutines.coroutineContext

sealed interface PackDownloadState {
    data object Idle : PackDownloadState
    data class Downloading(val progress: Float, val bytesRead: Long, val totalBytes: Long) : PackDownloadState
    data object Extracting : PackDownloadState
    data class Error(val message: String) : PackDownloadState
}

/**
 * Manages bundled TinyASR assets (extracted once on first launch) and
 * on-demand downloads of any TinyASR language pack from Hugging Face.
 */
class ModelManager(private val context: Context) {
    val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }

    private val _installedPacks = MutableStateFlow<Set<String>>(emptySet())
    val installedPacks: StateFlow<Set<String>> = _installedPacks.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, PackDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, PackDownloadState>> = _downloadStates.asStateFlow()

    private val activeJobs = mutableMapOf<String, Job>()

    init {
        refreshInstalled()
    }

    fun getPackFile(fileName: String): File = File(modelsDir, fileName)
    fun getVadFile(): File = File(modelsDir, ModelCatalog.VAD_FILE)
    fun getParaFile(): File = File(modelsDir, ModelCatalog.PARA_FILE)
    fun getLidFile(): File = File(modelsDir, ModelCatalog.LID_FILE)

    fun isInstalled(fileName: String): Boolean {
        val f = getPackFile(fileName)
        return f.exists() && f.length() > 1_000_000L
    }

    fun refreshInstalled() {
        val set = ModelCatalog.packs
            .filter { isInstalled(it.fileName) }
            .map { it.fileName }
            .toSet()
        _installedPacks.value = set
    }

    /**
     * Ensures the bundled offline English pack (en-ru-uk.tzf), Silero VAD,
     * tinypar paragraph model, and tinylid LID model are extracted into internal storage.
     */
    suspend fun ensureBundledAssets() = withContext(Dispatchers.IO) {
        extractAssetIfMissing(ModelCatalog.VAD_FILE, getVadFile(), 100_000L)
        extractAssetIfMissing(ModelCatalog.PARA_FILE, getParaFile(), 100_000L)
        extractAssetIfMissing(ModelCatalog.LID_FILE, getLidFile(), 500_000L)
        extractAssetIfMissing(ModelCatalog.DEFAULT_PACK, getPackFile(ModelCatalog.DEFAULT_PACK), 5_000_000L)
        refreshInstalled()
    }

    private fun extractAssetIfMissing(modelName: String, dest: File, minValidBytes: Long) {
        if (dest.exists() && dest.length() >= minValidBytes) return
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        val assetPath = listOf("models/$modelName", "models/$modelName.gz").firstOrNull { candidate ->
            try {
                context.assets.open(candidate).use { true }
            } catch (_: Exception) {
                false
            }
        } ?: throw IllegalStateException("Bundled asset missing: models/$modelName")

        try {
            context.assets.open(assetPath).use { raw ->
                val buffered = BufferedInputStream(raw, 65536)
                buffered.mark(4)
                val b0 = buffered.read()
                val b1 = buffered.read()
                buffered.reset()
                val isGzip = (b0 == 0x1f && b1 == 0x8b)

                val input = if (isGzip) GZIPInputStream(buffered) else buffered
                input.use { stream ->
                    FileOutputStream(tmp).use { out ->
                        stream.copyTo(out, 65536)
                    }
                }
            }
            if (tmp.length() < minValidBytes) {
                tmp.delete()
                throw IllegalStateException("Extracted asset too small: ${dest.name}")
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    suspend fun downloadPack(pack: ModelPack): Result<File> = withContext(Dispatchers.IO) {
        val dest = getPackFile(pack.fileName)
        if (isInstalled(pack.fileName)) {
            return@withContext Result.success(dest)
        }

        val gzFile = File(modelsDir, "${pack.fileName}.gz.part")
        val tmpOut = File(modelsDir, "${pack.fileName}.tmp")
        updateState(pack.fileName, PackDownloadState.Downloading(0f, 0L, (pack.sizeMb * 1_048_576L).toLong()))

        var conn: HttpURLConnection? = null
        try {
            val url = followRedirects(pack.downloadUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "TinyFlow-Android/1.0")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed (HTTP $code)")
            }

            val total = conn.contentLengthLong.takeIf { it > 0 }
                ?: (pack.sizeMb * 1_048_576L).toLong()

            var bytesRead = 0L
            val buf = ByteArray(32 * 1024)
            BufferedInputStream(conn.inputStream, 64 * 1024).use { input ->
                FileOutputStream(gzFile).use { output ->
                    while (coroutineContext.isActive) {
                        val n = input.read(buf)
                        if (n == -1) break
                        output.write(buf, 0, n)
                        bytesRead += n
                        val progress = (bytesRead.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        updateState(pack.fileName, PackDownloadState.Downloading(progress, bytesRead, total))
                    }
                }
            }

            if (!coroutineContext.isActive) {
                gzFile.delete()
                updateState(pack.fileName, PackDownloadState.Idle)
                return@withContext Result.failure(IllegalStateException("Download cancelled"))
            }

            updateState(pack.fileName, PackDownloadState.Extracting)

            // Verify gzip header (0x1f 0x8b); if server sent raw uncompressed bytes, move directly.
            val isGzip = FileInputStream(gzFile).use { fis ->
                val b0 = fis.read()
                val b1 = fis.read()
                b0 == 0x1f && b1 == 0x8b
            }

            if (isGzip) {
                GZIPInputStream(BufferedInputStream(FileInputStream(gzFile), 65536)).use { gz ->
                    FileOutputStream(tmpOut).use { out ->
                        gz.copyTo(out, 65536)
                    }
                }
                gzFile.delete()
            } else {
                if (!gzFile.renameTo(tmpOut)) {
                    gzFile.copyTo(tmpOut, overwrite = true)
                    gzFile.delete()
                }
            }

            if (tmpOut.length() < 1_000_000L) {
                tmpOut.delete()
                throw IllegalStateException("Downloaded pack appears corrupted")
            }

            if (dest.exists()) dest.delete()
            if (!tmpOut.renameTo(dest)) {
                tmpOut.copyTo(dest, overwrite = true)
                tmpOut.delete()
            }

            refreshInstalled()
            updateState(pack.fileName, PackDownloadState.Idle)
            Result.success(dest)
        } catch (t: Throwable) {
            gzFile.delete()
            tmpOut.delete()
            val msg = t.message ?: "Download failed"
            updateState(pack.fileName, PackDownloadState.Error(msg))
            Result.failure(t)
        } finally {
            conn?.disconnect()
            activeJobs.remove(pack.fileName)
        }
    }

    private fun followRedirects(initialUrl: String): URL {
        var current = URL(initialUrl)
        repeat(6) {
            val conn = (current.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "HEAD"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", "TinyFlow-Android/1.0")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: return current
                    current = URL(current, loc)
                } else {
                    return current
                }
            } finally {
                conn.disconnect()
            }
        }
        return current
    }

    fun registerJob(fileName: String, job: Job) {
        activeJobs[fileName] = job
    }

    fun cancelDownload(fileName: String) {
        activeJobs.remove(fileName)?.cancel()
        updateState(fileName, PackDownloadState.Idle)
    }

    fun deletePack(fileName: String): Boolean {
        if (fileName == ModelCatalog.DEFAULT_PACK) return false
        val ok = getPackFile(fileName).delete()
        refreshInstalled()
        return ok
    }

    fun installedSizeMb(): Double {
        val totalBytes = modelsDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".tmp") }
            ?.sumOf { it.length() }
            ?: 0L
        return totalBytes / 1_048_576.0
    }

    private fun updateState(fileName: String, state: PackDownloadState) {
        _downloadStates.value = _downloadStates.value.toMutableMap().apply {
            if (state is PackDownloadState.Idle) {
                remove(fileName)
            } else {
                put(fileName, state)
            }
        }
    }
}
