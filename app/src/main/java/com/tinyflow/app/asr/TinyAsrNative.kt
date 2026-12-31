package com.tinyflow.app.asr

/**
 * Direct JNI wrapper around Telegram's TinyASR C API (libtinyflow_jni.so).
 */
object TinyAsrNative {
    init {
        System.loadLibrary("tinyflow_jni")
    }

    external fun nativeVersion(): Int
    external fun nativePinToBigCores(): Int
    external fun nativeLoadFile(asrPath: String, vadPath: String, paraPath: String?): Long
    external fun nativeSetThreads(handle: Long, threads: Int)
    external fun nativeFree(handle: Long)
    external fun nativeLangCount(handle: Long): Int
    external fun nativeLang(handle: Long, index: Int): String?
    external fun nativeChunkMs(handle: Long): Int

    external fun nativeSessionNew(
        modelHandle: Long,
        lang: String,
        beam: Int,
        lowCpu: Boolean
    ): Long

    external fun nativeSessionPush(
        sessionHandle: Long,
        pcm: FloatArray,
        count: Int
    ): String

    external fun nativeSessionFinish(sessionHandle: Long): String

    external fun nativeSessionSetContext(
        sessionHandle: Long,
        title: String?,
        description: String?,
        caption: String?,
        score: Float
    )

    external fun nativeSessionFree(sessionHandle: Long)

    // Sliding-window recorded file transcription API
    external fun nativeFileNew(modelHandle: Long, lang: String, beam: Int): Long
    external fun nativeFilePush(fileHandle: Long, pcm: FloatArray, count: Int)
    external fun nativeFileFinish(fileHandle: Long)
    external fun nativeFileNext(fileHandle: Long): String?
    external fun nativeFileProgress(fileHandle: Long): Float
    external fun nativeFileFree(fileHandle: Long)

    // Spoken language identification (tinylid)
    external fun nativeLidLoadFile(lidPath: String, vadPath: String?): Long
    external fun nativeLidDetect(lidHandle: Long, pcm: FloatArray, count: Int, candidatesCsv: String?): String
    external fun nativeLidFree(lidHandle: Long)
}
