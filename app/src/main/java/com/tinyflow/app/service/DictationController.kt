package com.tinyflow.app.service

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.tinyflow.app.asr.AudioFileDecoder
import com.tinyflow.app.asr.AudioRecorder
import com.tinyflow.app.asr.SmartTextProcessor
import com.tinyflow.app.asr.TinyAsrEngine
import com.tinyflow.app.asr.TranscriptAssembler
import com.tinyflow.app.asr.TranscriptWord
import com.tinyflow.app.data.NoteSource
import com.tinyflow.app.data.NotesRepository
import com.tinyflow.app.data.SavedNote
import com.tinyflow.app.data.UserSettings
import com.tinyflow.app.models.ModelManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class DictationPhase {
    IDLE,
    PREPARING,
    LISTENING,
    PROCESSING,
    DONE,
    ERROR
}

data class DictationUiState(
    val phase: DictationPhase = DictationPhase.IDLE,
    val amplitude: Float = 0f,
    val committedText: String = "",
    val partialText: String = "",
    val rawTranscript: String = "",
    val finalTranscript: String = "",
    val statusNote: String = "",
    val fromOverlay: Boolean = false
) {
    val liveDisplayText: String
        get() = when {
            phase == DictationPhase.LISTENING || phase == DictationPhase.PROCESSING -> {
                if (committedText.isEmpty()) partialText
                else if (partialText.isEmpty()) committedText
                else "$committedText $partialText"
            }
            finalTranscript.isNotEmpty() -> finalTranscript
            else -> committedText
        }
}

/**
 * Coordinates AudioRecorder, AudioFileDecoder, TinyAsrEngine, SmartTextProcessor,
 * and offline NotesRepository as a single shared state machine for MainActivity,
 * OverlayService, and TinyFlowImeService.
 */
class DictationController(
    private val context: Context,
    private val engine: TinyAsrEngine,
    private val modelManager: ModelManager,
    private val notesRepository: NotesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val recorder = AudioRecorder()

    private val _uiState = MutableStateFlow(DictationUiState())
    val uiState: StateFlow<DictationUiState> = _uiState.asStateFlow()

    private val _fileProgress = MutableStateFlow<Float?>(null)
    val fileProgress: StateFlow<Float?> = _fileProgress.asStateFlow()

    private val _fileStatus = MutableStateFlow("")
    val fileStatus: StateFlow<String> = _fileStatus.asStateFlow()

    private var audioChannel: Channel<Pair<FloatArray, Int>>? = null
    private var consumerJob: Job? = null
    private var activeSettings: UserSettings = UserSettings()
    private var activeSource: NoteSource = NoteSource.DICTATION
    private var activeLangUsed: String = "en"
    private var activePackLangs: List<String> = emptyList()
    private val capturedAudioChunks = mutableListOf<FloatArray>()
    private var capturedSampleCount = 0
    private var isStopping = false

    fun updateSettingsSnapshot(settings: UserSettings) {
        activeSettings = settings
    }

    suspend fun ensureModelLoaded(settings: UserSettings = activeSettings): Result<List<String>> {
        modelManager.ensureBundledAssets()
        val packFile = settings.activePack
        val asrFile = modelManager.getPackFile(packFile)
        if (!asrFile.exists()) {
            return Result.failure(IllegalStateException("Language pack $packFile is not downloaded yet"))
        }
        return engine.loadModel(
            packFile = packFile,
            asrFile = asrFile,
            vadFile = modelManager.getVadFile(),
            paraFile = modelManager.getParaFile(),
            threads = settings.threads
        )
    }

    fun startDictation(
        fromOverlay: Boolean,
        source: NoteSource = if (fromOverlay) NoteSource.BUBBLE else NoteSource.DICTATION,
        settings: UserSettings = activeSettings
    ) {
        val current = _uiState.value.phase
        if (current == DictationPhase.LISTENING || current == DictationPhase.PREPARING || current == DictationPhase.PROCESSING) {
            return
        }
        activeSettings = settings
        activeSource = source
        isStopping = false
        capturedAudioChunks.clear()
        capturedSampleCount = 0

        _uiState.value = DictationUiState(
            phase = DictationPhase.PREPARING,
            statusNote = "Preparing TinyASR…",
            fromOverlay = fromOverlay
        )

        scope.launch {
            val loadResult = ensureModelLoaded(settings)
            if (loadResult.isFailure) {
                val msg = loadResult.exceptionOrNull()?.message ?: "Could not load model"
                _uiState.value = DictationUiState(
                    phase = DictationPhase.ERROR,
                    statusNote = msg,
                    fromOverlay = fromOverlay
                )
                return@launch
            }

            val loadedLangs = loadResult.getOrNull().orEmpty()
            activePackLangs = loadedLangs
            val chosenLang = loadedLangs.firstOrNull { it.equals(settings.activeLang, ignoreCase = true) }
                ?: loadedLangs.firstOrNull()
                ?: settings.activeLang
            activeLangUsed = chosenLang

            if (settings.autoDetectLanguage && loadedLangs.size > 1) {
                engine.ensureLidLoaded(modelManager.getLidFile(), modelManager.getVadFile())
            }

            val sessionResult = engine.startSession(
                lang = chosenLang,
                beam = settings.beamWidth,
                lowCpu = false,
                contextVocabulary = settings.customVocabulary
            )
            if (sessionResult.isFailure) {
                val msg = sessionResult.exceptionOrNull()?.message ?: "Could not start ASR session"
                _uiState.value = DictationUiState(
                    phase = DictationPhase.ERROR,
                    statusNote = msg,
                    fromOverlay = fromOverlay
                )
                return@launch
            }

            if (settings.hapticFeedback) vibrateTick(28L)

            val channel = Channel<Pair<FloatArray, Int>>(capacity = Channel.UNLIMITED)
            audioChannel = channel

            _uiState.value = DictationUiState(
                phase = DictationPhase.LISTENING,
                statusNote = "Listening ($chosenLang)…",
                fromOverlay = fromOverlay
            )

            consumerJob = scope.launch(Dispatchers.Default) {
                val keepForLid = settings.autoDetectLanguage && loadedLangs.size > 1
                val maxSamples = 16000 * 30 // cap at 30 s (~1.9 MB) for LID + fast re-decode
                for ((pcm, count) in channel) {
                    if (keepForLid && capturedSampleCount < maxSamples) {
                        capturedAudioChunks.add(pcm.copyOf(count))
                        capturedSampleCount += count
                    }
                    val snap = engine.pushAudio(pcm, count) ?: continue
                    _uiState.value = _uiState.value.copy(
                        committedText = snap.committedText,
                        partialText = snap.partialText
                    )
                }
            }

            recorder.start(
                scope = scope,
                onChunk = { pcm, count -> channel.trySend(pcm to count) },
                onAmplitude = { level ->
                    if (_uiState.value.phase == DictationPhase.LISTENING) {
                        _uiState.value = _uiState.value.copy(amplitude = level)
                    }
                },
                onError = { err ->
                    Log.e(TAG, "AudioRecord error", err)
                    _uiState.value = _uiState.value.copy(
                        phase = DictationPhase.ERROR,
                        amplitude = 0f,
                        statusNote = err.message ?: "Microphone error"
                    )
                }
            )
        }
    }

    fun stopAndFinalize(
        source: NoteSource = activeSource,
        onFinalized: ((String) -> Unit)? = null
    ) {
        if (isStopping) return
        val phase = _uiState.value.phase
        if (phase != DictationPhase.LISTENING && phase != DictationPhase.PREPARING) return
        isStopping = true

        recorder.stop()
        val channel = audioChannel
        audioChannel = null
        channel?.close()

        if (activeSettings.hapticFeedback) vibrateTick(20L)

        _uiState.value = _uiState.value.copy(
            phase = DictationPhase.PROCESSING,
            amplitude = 0f,
            statusNote = "Second-pass polishing…"
        )

        scope.launch {
            try {
                consumerJob?.join()
                consumerJob = null

                val startNs = System.nanoTime()
                val finalSnap = engine.finishSession()
                var raw = finalSnap.fullText.ifBlank { finalSnap.committedText }
                var resolvedLang = activeLangUsed

                // Optional tinylid spoken language detection across active pack's languages
                if (activeSettings.autoDetectLanguage &&
                    activePackLangs.size > 1 &&
                    capturedSampleCount >= 8000
                ) {
                    val flat = FloatArray(capturedSampleCount)
                    var pos = 0
                    for (chunk in capturedAudioChunks) {
                        chunk.copyInto(flat, pos)
                        pos += chunk.size
                    }
                    val detected = engine.detectLanguage(flat, flat.size, activePackLangs)
                    if (detected != null &&
                        detected.second >= 0.55f &&
                        !detected.first.equals(resolvedLang, ignoreCase = true)
                    ) {
                        val newLang = detected.first
                        Log.i(TAG, "tinylid switched language $resolvedLang -> $newLang (p=${detected.second})")
                        val words = mutableListOf<TranscriptWord>()
                        val redecode = engine.transcribeFileStream(
                            lang = newLang,
                            beam = activeSettings.beamWidth,
                            pumpAudio = { emit -> emit(flat, flat.size) },
                            onWordsJson = { json -> words.addAll(TranscriptAssembler.parseWordsArrayJson(json)) },
                            onProgress = {}
                        )
                        if (redecode.isSuccess) {
                            val altRaw = TranscriptAssembler.formatWords(words)
                            if (altRaw.isNotBlank()) {
                                raw = altRaw
                                resolvedLang = newLang
                            }
                        }
                    }
                }
                capturedAudioChunks.clear()
                capturedSampleCount = 0

                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val cleaned = SmartTextProcessor.process(raw, activeSettings.toCleanupOptions())

                var saved = false
                if (cleaned.isNotBlank() && activeSettings.autoSaveNotes) {
                    notesRepository.addNote(
                        content = cleaned,
                        source = source,
                        language = resolvedLang,
                        latencyMs = latencyMs
                    )
                    saved = true
                }

                _uiState.value = _uiState.value.copy(
                    phase = DictationPhase.DONE,
                    amplitude = 0f,
                    committedText = finalSnap.committedText,
                    partialText = "",
                    rawTranscript = raw,
                    finalTranscript = cleaned,
                    statusNote = when {
                        cleaned.isEmpty() -> "No speech detected"
                        saved -> "${latencyMs} ms · $resolvedLang · Saved"
                        else -> "${latencyMs} ms · $resolvedLang"
                    }
                )
                onFinalized?.invoke(cleaned)
            } catch (t: Throwable) {
                Log.e(TAG, "Finalize error", t)
                _uiState.value = _uiState.value.copy(
                    phase = DictationPhase.ERROR,
                    amplitude = 0f,
                    statusNote = t.message ?: "Transcription error"
                )
            } finally {
                isStopping = false
            }
        }
    }

    /**
     * Transcribes any local audio/video file (.wav, .m4a, .mp3, .mp4, etc.) completely offline
     * using TinyASR's bounded sliding-window file API and saves the result to Notes.
     */
    fun transcribeAudioFile(
        uri: Uri,
        displayName: String,
        settings: UserSettings = activeSettings,
        onComplete: (Result<SavedNote>) -> Unit
    ) {
        if (_fileProgress.value != null) {
            onComplete(Result.failure(IllegalStateException("Another file is already transcribing")))
            return
        }
        _fileProgress.value = 0f
        _fileStatus.value = "Preparing $displayName…"

        scope.launch {
            try {
                val loadRes = ensureModelLoaded(settings)
                if (loadRes.isFailure) {
                    throw loadRes.exceptionOrNull() ?: IllegalStateException("Could not load TinyASR model")
                }
                val loadedLangs = loadRes.getOrNull().orEmpty()
                val chosenLang = loadedLangs.firstOrNull { it.equals(settings.activeLang, ignoreCase = true) }
                    ?: loadedLangs.firstOrNull()
                    ?: settings.activeLang

                val allWords = mutableListOf<TranscriptWord>()
                _fileStatus.value = "Transcribing $displayName ($chosenLang)…"

                val res = engine.transcribeFileStream(
                    lang = chosenLang,
                    beam = settings.beamWidth,
                    pumpAudio = { emitChunk ->
                        AudioFileDecoder.decodeTo16kMono(
                            context = context,
                            uri = uri,
                            onChunk = emitChunk,
                            onDecodeProgress = { p ->
                                _fileProgress.value = p.coerceIn(0f, 0.99f)
                            }
                        )
                    },
                    onWordsJson = { json ->
                        allWords.addAll(TranscriptAssembler.parseWordsArrayJson(json))
                    },
                    onProgress = { p ->
                        if (p > 0f) _fileProgress.value = p
                    }
                )

                if (res.isFailure) {
                    throw res.exceptionOrNull() ?: IllegalStateException("File transcription failed")
                }

                val raw = TranscriptAssembler.formatWords(allWords)
                val cleaned = SmartTextProcessor.process(raw, settings.toCleanupOptions())
                if (cleaned.isBlank()) {
                    throw IllegalStateException("No speech detected in audio file")
                }

                val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "Audio Transcript" }
                val note = notesRepository.addNote(
                    content = cleaned,
                    source = NoteSource.AUDIO_FILE,
                    language = chosenLang,
                    titleOverride = cleanTitle
                ) ?: throw IllegalStateException("Could not save note")

                _fileStatus.value = "Saved transcript: $cleanTitle"
                _fileProgress.value = null
                onComplete(Result.success(note))
            } catch (t: Throwable) {
                Log.e(TAG, "transcribeAudioFile error", t)
                _fileStatus.value = t.message ?: "Transcription failed"
                _fileProgress.value = null
                onComplete(Result.failure(t))
            }
        }
    }

    fun cancelDictation() {
        isStopping = false
        recorder.stop()
        audioChannel?.close()
        audioChannel = null
        consumerJob?.cancel()
        consumerJob = null
        scope.launch { engine.cancelSession() }
        _uiState.value = DictationUiState(phase = DictationPhase.IDLE)
    }

    fun clearTranscript() {
        if (_uiState.value.phase == DictationPhase.LISTENING) return
        _uiState.value = DictationUiState(phase = DictationPhase.IDLE)
    }

    private fun vibrateTick(durationMs: Long) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "DictationController"
    }
}
