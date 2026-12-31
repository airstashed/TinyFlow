package com.tinyflow.app.asr

import android.util.Log
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

sealed interface EngineState {
    data object Unloaded : EngineState
    data class Loading(val label: String) : EngineState
    data class Ready(
        val packFile: String,
        val languages: List<String>,
        val chunkMs: Int,
        val threads: Int
    ) : EngineState
    data class Error(val message: String) : EngineState
}

/**
 * Owns the native TinyASR model and streaming session on a single dedicated
 * thread (pinned to the phone's big CPU cores per tinyasr.h recommendations).
 */
class TinyAsrEngine {
    private val workerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tinyasr-engine").apply {
            priority = Thread.MAX_PRIORITY - 1
        }
    }
    private val dispatcher = workerExecutor.asCoroutineDispatcher()

    private var modelHandle: Long = 0L
    private var lidHandle: Long = 0L
    private var loadedPackFile: String? = null
    private var sessionHandle: Long = 0L
    private val assembler = TranscriptAssembler()

    private val _state = MutableStateFlow<EngineState>(EngineState.Unloaded)
    val state: StateFlow<EngineState> = _state.asStateFlow()

    val isReady: Boolean
        get() = _state.value is EngineState.Ready

    suspend fun ensureLidLoaded(lidFile: File, vadFile: File): Boolean = withContext(dispatcher) {
        if (lidHandle != 0L) return@withContext true
        if (!lidFile.exists()) return@withContext false
        return@withContext try {
            val h = TinyAsrNative.nativeLidLoadFile(
                lidFile.absolutePath,
                vadFile.takeIf { it.exists() }?.absolutePath
            )
            lidHandle = h
            h != 0L
        } catch (t: Throwable) {
            Log.e(TAG, "ensureLidLoaded error", t)
            false
        }
    }

    /**
     * Detects the most likely spoken language from candidates (comma-separated codes).
     * Returns Pair(langCode, probability) or null when no speech / LID not loaded.
     */
    suspend fun detectLanguage(
        pcm: FloatArray,
        count: Int,
        candidates: List<String>
    ): Pair<String, Float>? = withContext(dispatcher) {
        val h = lidHandle
        if (h == 0L || count <= 0 || candidates.isEmpty()) return@withContext null
        val csv = candidates.joinToString(",")
        val raw = TinyAsrNative.nativeLidDetect(h, pcm, count, csv)
        if (raw.isBlank() || !raw.contains('|')) return@withContext null
        val parts = raw.split('|', limit = 2)
        val lang = parts[0].trim()
        val prob = parts[1].toFloatOrNull() ?: 0f
        if (lang.isEmpty()) null else lang to prob
    }

    suspend fun loadModel(
        packFile: String,
        asrFile: File,
        vadFile: File,
        paraFile: File?,
        threads: Int = 0
    ): Result<List<String>> = withContext(dispatcher) {
        if (modelHandle != 0L && loadedPackFile == packFile) {
            val current = _state.value
            if (current is EngineState.Ready) {
                return@withContext Result.success(current.languages)
            }
        }

        _state.value = EngineState.Loading("Loading $packFile…")

        try {
            closeSessionInternal()
            if (modelHandle != 0L) {
                TinyAsrNative.nativeFree(modelHandle)
                modelHandle = 0L
                loadedPackFile = null
            }

            val bigCores = TinyAsrNative.nativePinToBigCores()
            val effectiveThreads = if (threads > 0) threads else if (bigCores > 0) bigCores else 2

            val handle = TinyAsrNative.nativeLoadFile(
                asrPath = asrFile.absolutePath,
                vadPath = vadFile.absolutePath,
                paraPath = paraFile?.takeIf { it.exists() }?.absolutePath
            )
            TinyAsrNative.nativeSetThreads(handle, effectiveThreads)

            val langCount = TinyAsrNative.nativeLangCount(handle)
            val languages = (0 until langCount).mapNotNull { idx ->
                TinyAsrNative.nativeLang(handle, idx)
            }
            val chunkMs = TinyAsrNative.nativeChunkMs(handle)

            modelHandle = handle
            loadedPackFile = packFile
            _state.value = EngineState.Ready(
                packFile = packFile,
                languages = languages,
                chunkMs = chunkMs,
                threads = effectiveThreads
            )
            Log.i(TAG, "Loaded $packFile with languages=$languages chunkMs=$chunkMs threads=$effectiveThreads")
            Result.success(languages)
        } catch (t: Throwable) {
            val msg = t.message ?: "Failed to load TinyASR model"
            Log.e(TAG, "loadModel error", t)
            _state.value = EngineState.Error(msg)
            Result.failure(t)
        }
    }

    suspend fun startSession(
        lang: String,
        beam: Int = 4,
        lowCpu: Boolean = false,
        contextVocabulary: String? = null
    ): Result<Unit> = withContext(dispatcher) {
        if (modelHandle == 0L) {
            return@withContext Result.failure(IllegalStateException("Model not loaded"))
        }
        try {
            closeSessionInternal()
            assembler.reset()
            val handle = TinyAsrNative.nativeSessionNew(
                modelHandle = modelHandle,
                lang = lang,
                beam = beam,
                lowCpu = lowCpu
            )
            val cleanedVocab = contextVocabulary
                ?.lineSequence()
                ?.flatMap { it.split(',') }
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.joinToString(", ")
                ?.takeIf { it.isNotEmpty() }
            if (cleanedVocab != null) {
                TinyAsrNative.nativeSessionSetContext(handle, cleanedVocab, null, null, 0f)
                Log.i(TAG, "Applied TinyASR context biasing: $cleanedVocab")
            }
            sessionHandle = handle
            Result.success(Unit)
        } catch (t: Throwable) {
            Log.e(TAG, "startSession failed for lang=$lang", t)
            Result.failure(t)
        }
    }

    suspend fun pushAudio(pcm: FloatArray, count: Int): TranscriptSnapshot? = withContext(dispatcher) {
        val handle = sessionHandle
        if (handle == 0L) return@withContext null
        val json = TinyAsrNative.nativeSessionPush(handle, pcm, count)
        assembler.applyEventsJson(json)
    }

    suspend fun finishSession(): TranscriptSnapshot = withContext(dispatcher) {
        val handle = sessionHandle
        if (handle == 0L) {
            return@withContext assembler.snapshot()
        }
        val json = TinyAsrNative.nativeSessionFinish(handle)
        val snap = assembler.applyEventsJson(json)
        closeSessionInternal()
        snap
    }

    suspend fun cancelSession() = withContext(dispatcher) {
        closeSessionInternal()
        assembler.reset()
    }

    /**
     * Transcribes a recorded audio stream using TinyASR's sliding-window file decoder
     * (~2–3 MiB audio RAM even for hour-long meetings).
     */
    suspend fun transcribeFileStream(
        lang: String,
        beam: Int,
        pumpAudio: (onChunk: (FloatArray, Int) -> Unit) -> Unit,
        onWordsJson: (String) -> Unit,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(dispatcher) {
        val model = modelHandle
        if (model == 0L) {
            return@withContext Result.failure(IllegalStateException("Model not loaded"))
        }
        var fileHandle = 0L
        try {
            fileHandle = TinyAsrNative.nativeFileNew(model, lang, beam)
            pumpAudio { pcm, count ->
                TinyAsrNative.nativeFilePush(fileHandle, pcm, count)
                while (true) {
                    val json = TinyAsrNative.nativeFileNext(fileHandle) ?: break
                    if (json.isNotBlank() && json != "[]") {
                        onWordsJson(json)
                    }
                }
                val prog = TinyAsrNative.nativeFileProgress(fileHandle)
                if (prog >= 0f) onProgress(prog.coerceIn(0f, 1f))
            }
            TinyAsrNative.nativeFileFinish(fileHandle)
            while (true) {
                val json = TinyAsrNative.nativeFileNext(fileHandle) ?: break
                if (json.isNotBlank() && json != "[]") {
                    onWordsJson(json)
                }
            }
            onProgress(1f)
            Result.success(Unit)
        } catch (t: Throwable) {
            Log.e(TAG, "transcribeFileStream error", t)
            Result.failure(t)
        } finally {
            if (fileHandle != 0L) {
                TinyAsrNative.nativeFileFree(fileHandle)
            }
        }
    }

    private fun closeSessionInternal() {
        val s = sessionHandle
        sessionHandle = 0L
        if (s != 0L) {
            TinyAsrNative.nativeSessionFree(s)
        }
    }

    fun release() {
        workerExecutor.execute {
            closeSessionInternal()
            if (modelHandle != 0L) {
                TinyAsrNative.nativeFree(modelHandle)
                modelHandle = 0L
                loadedPackFile = null
            }
            if (lidHandle != 0L) {
                TinyAsrNative.nativeLidFree(lidHandle)
                lidHandle = 0L
            }
            _state.value = EngineState.Unloaded
        }
        workerExecutor.shutdown()
    }

    companion object {
        private const val TAG = "TinyAsrEngine"
    }
}
