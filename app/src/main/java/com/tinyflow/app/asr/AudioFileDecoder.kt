package com.tinyflow.app.asr

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import java.nio.ByteOrder

/**
 * Decodes local audio/video files (.wav, .m4a, .mp3, .aac, .ogg, .mp4, etc.)
 * into 16 kHz mono float PCM chunks using Android's built-in MediaExtractor + MediaCodec.
 */
object AudioFileDecoder {
    private const val TARGET_SAMPLE_RATE = 16000
    private const val OUTPUT_CHUNK_SAMPLES = 16000 * 4 // 4 s chunks for fast sliding-window decode
    private const val TIMEOUT_US = 10_000L

    fun decodeTo16kMono(
        context: Context,
        uri: Uri,
        onChunk: (FloatArray, Int) -> Unit,
        onDecodeProgress: ((Float) -> Unit)? = null
    ) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)

            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex == -1 || trackFormat == null) {
                throw IllegalArgumentException("No audio track found in selected file")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalArgumentException("Missing audio MIME type")
            val durationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                trackFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(trackFormat, null, null, 0)
                codec.start()

                var sampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var channelCount = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                var isFloatPcm = false

                var inputEos = false
                var outputEos = false
                val info = MediaCodec.BufferInfo()
                val resampler = LinearResampler(sampleRate, TARGET_SAMPLE_RATE)
                val outBuf = FloatArray(OUTPUT_CHUNK_SAMPLES)
                var outPos = 0

                fun flushOut() {
                    if (outPos > 0) {
                        onChunk(outBuf, outPos)
                        outPos = 0
                    }
                }

                while (!outputEos) {
                    if (!inputEos) {
                        val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuffer = codec.getInputBuffer(inIdx)
                            if (inBuffer != null) {
                                val size = extractor.readSampleData(inBuffer, 0)
                                if (size < 0) {
                                    codec.queueInputBuffer(
                                        inIdx, 0, 0, 0,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    inputEos = true
                                } else {
                                    codec.queueInputBuffer(
                                        inIdx, 0, size,
                                        extractor.sampleTime, 0
                                    )
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            isFloatPcm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                                outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT
                            resampler.setInputRate(sampleRate)
                        }
                        outIdx >= 0 -> {
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputEos = true
                            }
                            if (info.size > 0) {
                                val buffer = codec.getOutputBuffer(outIdx)
                                if (buffer != null) {
                                    buffer.position(info.offset)
                                    buffer.limit(info.offset + info.size)
                                    buffer.order(ByteOrder.LITTLE_ENDIAN)

                                    val mono = if (isFloatPcm) {
                                        val fb = buffer.asFloatBuffer()
                                        val total = fb.remaining()
                                        val frames = total / maxOf(1, channelCount)
                                        FloatArray(frames).also { dst ->
                                            for (f in 0 until frames) {
                                                var sum = 0f
                                                for (c in 0 until channelCount) {
                                                    sum += fb.get(f * channelCount + c)
                                                }
                                                dst[f] = (sum / channelCount).coerceIn(-1f, 1f)
                                            }
                                        }
                                    } else {
                                        val sb = buffer.asShortBuffer()
                                        val total = sb.remaining()
                                        val frames = total / maxOf(1, channelCount)
                                        FloatArray(frames).also { dst ->
                                            for (f in 0 until frames) {
                                                var sum = 0f
                                                for (c in 0 until channelCount) {
                                                    sum += sb.get(f * channelCount + c) / 32768f
                                                }
                                                dst[f] = (sum / channelCount).coerceIn(-1f, 1f)
                                            }
                                        }
                                    }

                                    resampler.process(mono) { resampled ->
                                        outBuf[outPos++] = resampled
                                        if (outPos == outBuf.size) {
                                            flushOut()
                                        }
                                    }
                                }
                            }
                            if (durationUs > 0 && info.presentationTimeUs > 0) {
                                onDecodeProgress?.invoke((info.presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f))
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                        }
                    }
                }

                flushOut()
            } finally {
                try { codec.stop() } catch (_: Exception) {}
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }

    /**
     * Streaming linear resampler converting arbitrary input sample rates to 16 kHz.
     */
    private class LinearResampler(inRate: Int, private val outRate: Int) {
        private var step: Double = inRate.toDouble() / outRate.toDouble()
        private var pos: Double = 0.0
        private var prevSample: Float = 0f
        private var hasPrev: Boolean = false

        fun setInputRate(inRate: Int) {
            step = inRate.toDouble() / outRate.toDouble()
        }

        fun process(input: FloatArray, emit: (Float) -> Unit) {
            if (input.isEmpty()) return
            if (step == 1.0) {
                for (s in input) emit(s)
                prevSample = input.last()
                hasPrev = true
                return
            }

            if (!hasPrev) {
                prevSample = input[0]
                hasPrev = true
            }

            var p = pos
            while (p < input.size.toDouble()) {
                val idx = p.toInt()
                val frac = (p - idx).toFloat()
                val s0 = if (idx == 0) prevSample else input[idx - 1]
                val s1 = input[idx]
                emit(s0 + (s1 - s0) * frac)
                p += step
            }
            pos = p - input.size.toDouble()
            prevSample = input.last()
        }
    }
}
