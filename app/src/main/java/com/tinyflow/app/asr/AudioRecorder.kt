package com.tinyflow.app.asr

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Captures 16 kHz mono PCM audio from the device microphone and emits
 * normalized float chunks in [-1.0, 1.0] compatible with TinyASR.
 */
class AudioRecorder(
    private val sampleRate: Int = 16000,
    private val chunkSamples: Int = 1600 // 100 ms per chunk for snappy live streaming
) {
    private var audioRecord: AudioRecord? = null
    private var recordJob: Job? = null

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        onChunk: (FloatArray, Int) -> Unit,
        onAmplitude: (Float) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        stop()

        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            onError(IllegalStateException("AudioRecord unavailable on this device (code $minBufBytes)"))
            return
        }

        val bufferBytes = maxOf(minBufBytes * 2, chunkSamples * 2 * 4)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
        } catch (e: Exception) {
            onError(e)
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onError(IllegalStateException("Failed to initialize microphone AudioRecord"))
            return
        }

        audioRecord = recorder
        recorder.startRecording()

        recordJob = scope.launch(Dispatchers.IO) {
            val shortBuf = ShortArray(chunkSamples)
            val floatBuf = FloatArray(chunkSamples)
            try {
                while (isActive) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val sample = shortBuf[i] / 32768f
                            floatBuf[i] = sample
                            sumSq += (sample * sample)
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        // Scale RMS into a visually responsive 0..1 level
                        val level = (rms * 4.5f).coerceIn(0f, 1f)
                        onAmplitude(level)
                        // Emit a copy so downstream single-threaded consumer owns its data safely
                        onChunk(floatBuf.copyOf(read), read)
                    } else if (read < 0) {
                        if (read == AudioRecord.ERROR_INVALID_OPERATION ||
                            read == AudioRecord.ERROR_BAD_VALUE
                        ) {
                            break
                        }
                    }
                }
            } catch (t: Throwable) {
                onError(t)
            } finally {
                onAmplitude(0f)
            }
        }
    }

    fun stop() {
        recordJob?.cancel()
        recordJob = null
        val rec = audioRecord
        audioRecord = null
        if (rec != null) {
            try {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            } catch (_: Exception) {
            }
            try {
                rec.release()
            } catch (_: Exception) {
            }
        }
    }
}
