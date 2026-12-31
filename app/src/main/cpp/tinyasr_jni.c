#define _GNU_SOURCE
#include <jni.h>
#include <android/log.h>
#include <sched.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "tinyasr.h"

#define LOG_TAG "TinyFlowJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static jstring utf8_to_jstring(JNIEnv *env, const char *utf8) {
    if (utf8 == NULL) {
        return (*env)->NewStringUTF(env, "");
    }
    size_t len = strlen(utf8);
    if (len == 0) {
        return (*env)->NewStringUTF(env, "");
    }
    jbyteArray bytes = (*env)->NewByteArray(env, (jsize)len);
    if (bytes == NULL) {
        return NULL;
    }
    (*env)->SetByteArrayRegion(env, bytes, 0, (jsize)len, (const jbyte *)utf8);

    jclass strClass = (*env)->FindClass(env, "java/lang/String");
    jmethodID ctor = (*env)->GetMethodID(env, strClass, "<init>", "([BLjava/lang/String;)V");
    jstring charset = (*env)->NewStringUTF(env, "UTF-8");
    jstring result = (jstring)(*env)->NewObject(env, strClass, ctor, bytes, charset);

    (*env)->DeleteLocalRef(env, bytes);
    (*env)->DeleteLocalRef(env, charset);
    (*env)->DeleteLocalRef(env, strClass);
    return result;
}

static void throw_runtime(JNIEnv *env, const char *class_name, const char *msg) {
    jclass exClass = (*env)->FindClass(env, class_name);
    if (exClass != NULL) {
        (*env)->ThrowNew(env, exClass, msg ? msg : "Native error");
        (*env)->DeleteLocalRef(env, exClass);
    }
}

static int pin_to_big_cores(void) {
    int cap[CPU_SETSIZE];
    int n = 0;
    int max = 0;
    int big = 0;

    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == NULL) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }

    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (max > 0 && cap[i] * 10 >= max * 9) {
            CPU_SET(i, &set);
            big++;
        }
    }
    if (big > 0) {
        sched_setaffinity(0, sizeof set, &set);
    }
    return big;
}

JNIEXPORT jint JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeVersion(JNIEnv *env, jobject thiz) {
    return (jint)tinyasr_version();
}

JNIEXPORT jint JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativePinToBigCores(JNIEnv *env, jobject thiz) {
    int big = pin_to_big_cores();
    LOGI("pin_to_big_cores -> %d", big);
    return (jint)big;
}

JNIEXPORT jlong JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeLoadFile(
    JNIEnv *env,
    jobject thiz,
    jstring j_asr_path,
    jstring j_vad_path,
    jstring j_para_path
) {
    if (j_asr_path == NULL || j_vad_path == NULL) {
        throw_runtime(env, "java/lang/IllegalArgumentException", "ASR and VAD paths are required");
        return 0;
    }

    const char *asr_path = (*env)->GetStringUTFChars(env, j_asr_path, NULL);
    const char *vad_path = (*env)->GetStringUTFChars(env, j_vad_path, NULL);
    const char *para_path = j_para_path ? (*env)->GetStringUTFChars(env, j_para_path, NULL) : NULL;

    char err[512];
    memset(err, 0, sizeof err);

    tinyasr_models *m = tinyasr_load_file(asr_path, vad_path, err, sizeof err);
    if (m == NULL) {
        LOGE("tinyasr_load_file failed: %s", err);
        (*env)->ReleaseStringUTFChars(env, j_asr_path, asr_path);
        (*env)->ReleaseStringUTFChars(env, j_vad_path, vad_path);
        if (para_path) (*env)->ReleaseStringUTFChars(env, j_para_path, para_path);
        throw_runtime(env, "java/lang/IllegalStateException", err[0] ? err : "Failed to load TinyASR model");
        return 0;
    }

    if (para_path != NULL && para_path[0] != '\0') {
        char perr[512];
        memset(perr, 0, sizeof perr);
        if (!tinyasr_set_para_file(m, para_path, perr, sizeof perr)) {
            LOGE("tinyasr_set_para_file warning (continuing without para): %s", perr);
        } else {
            LOGI("Loaded tinypar paragraph model from %s", para_path);
        }
    }

    (*env)->ReleaseStringUTFChars(env, j_asr_path, asr_path);
    (*env)->ReleaseStringUTFChars(env, j_vad_path, vad_path);
    if (para_path) (*env)->ReleaseStringUTFChars(env, j_para_path, para_path);

    LOGI("Loaded TinyASR v%u with %u languages", tinyasr_version(), tinyasr_lang_count(m));
    return (jlong)(uintptr_t)m;
}

JNIEXPORT void JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeSetThreads(
    JNIEnv *env,
    jobject thiz,
    jlong handle,
    jint threads
) {
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)handle;
    if (m == NULL) return;
    int t = threads;
    if (t <= 0) {
        int big = pin_to_big_cores();
        t = big > 0 ? big : 2;
    }
    tinyasr_set_threads(m, (uint32_t)t);
    LOGI("tinyasr_set_threads(%d)", t);
}

JNIEXPORT void JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeFree(
    JNIEnv *env,
    jobject thiz,
    jlong handle
) {
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)handle;
    if (m != NULL) {
        tinyasr_free(m);
    }
}

JNIEXPORT jint JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeLangCount(
    JNIEnv *env,
    jobject thiz,
    jlong handle
) {
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)handle;
    return (jint)tinyasr_lang_count(m);
}

JNIEXPORT jstring JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeLang(
    JNIEnv *env,
    jobject thiz,
    jlong handle,
    jint index
) {
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)handle;
    if (m == NULL || index < 0) return NULL;
    const char *lang = tinyasr_lang(m, (uint32_t)index);
    return lang ? utf8_to_jstring(env, lang) : NULL;
}

JNIEXPORT jint JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeChunkMs(
    JNIEnv *env,
    jobject thiz,
    jlong handle
) {
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)handle;
    return (jint)tinyasr_chunk_ms(m);
}

JNIEXPORT jlong JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeSessionNew(
    JNIEnv *env,
    jobject thiz,
    jlong model_handle,
    jstring j_lang,
    jint beam,
    jboolean low_cpu
) {
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)model_handle;
    if (m == NULL || j_lang == NULL) {
        throw_runtime(env, "java/lang/IllegalArgumentException", "Model handle and language are required");
        return 0;
    }

    const char *lang = (*env)->GetStringUTFChars(env, j_lang, NULL);
    char err[512];
    memset(err, 0, sizeof err);

    tinyasr_session *s = tinyasr_session_new(
        m,
        lang,
        NULL,
        (uint32_t)(beam < 0 ? 0 : beam),
        low_cpu ? 1 : 0,
        err,
        sizeof err
    );

    (*env)->ReleaseStringUTFChars(env, j_lang, lang);

    if (s == NULL) {
        LOGE("tinyasr_session_new failed: %s", err);
        throw_runtime(env, "java/lang/IllegalStateException", err[0] ? err : "Failed to create TinyASR session");
        return 0;
    }

    return (jlong)(uintptr_t)s;
}

JNIEXPORT jstring JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeSessionPush(
    JNIEnv *env,
    jobject thiz,
    jlong session_handle,
    jfloatArray j_pcm,
    jint count
) {
    tinyasr_session *s = (tinyasr_session *)(uintptr_t)session_handle;
    if (s == NULL || j_pcm == NULL || count <= 0) {
        return (*env)->NewStringUTF(env, "[]");
    }

    jsize arr_len = (*env)->GetArrayLength(env, j_pcm);
    size_t n = (size_t)(count < arr_len ? count : arr_len);

    jfloat *pcm = (*env)->GetFloatArrayElements(env, j_pcm, NULL);
    if (pcm == NULL) {
        return (*env)->NewStringUTF(env, "[]");
    }

    const char *json = tinyasr_session_push(s, pcm, n);
    (*env)->ReleaseFloatArrayElements(env, j_pcm, pcm, JNI_ABORT);

    return utf8_to_jstring(env, json ? json : "[]");
}

JNIEXPORT jstring JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeSessionFinish(
    JNIEnv *env,
    jobject thiz,
    jlong session_handle
) {
    tinyasr_session *s = (tinyasr_session *)(uintptr_t)session_handle;
    if (s == NULL) {
        return (*env)->NewStringUTF(env, "[]");
    }
    const char *json = tinyasr_session_finish(s);
    return utf8_to_jstring(env, json ? json : "[]");
}

JNIEXPORT void JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeSessionSetContext(
    JNIEnv *env,
    jobject thiz,
    jlong session_handle,
    jstring j_title,
    jstring j_desc,
    jstring j_caption,
    jfloat score
) {
    tinyasr_session *s = (tinyasr_session *)(uintptr_t)session_handle;
    if (s == NULL) return;

    const char *title = j_title ? (*env)->GetStringUTFChars(env, j_title, NULL) : NULL;
    const char *desc = j_desc ? (*env)->GetStringUTFChars(env, j_desc, NULL) : NULL;
    const char *caption = j_caption ? (*env)->GetStringUTFChars(env, j_caption, NULL) : NULL;

    tinyasr_session_set_context(s, title, desc, caption, score);

    if (title) (*env)->ReleaseStringUTFChars(env, j_title, title);
    if (desc) (*env)->ReleaseStringUTFChars(env, j_desc, desc);
    if (caption) (*env)->ReleaseStringUTFChars(env, j_caption, caption);
}

JNIEXPORT void JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeSessionFree(
    JNIEnv *env,
    jobject thiz,
    jlong session_handle
) {
    tinyasr_session *s = (tinyasr_session *)(uintptr_t)session_handle;
    if (s != NULL) {
        tinyasr_session_free(s);
    }
}

/* ---- Recorded file transcription (bounded sliding window, ~2-3 MiB RAM) ---- */

JNIEXPORT jlong JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeFileNew(
    JNIEnv *env,
    jobject thiz,
    jlong model_handle,
    jstring j_lang,
    jint beam
) {
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)model_handle;
    if (m == NULL || j_lang == NULL) {
        throw_runtime(env, "java/lang/IllegalArgumentException", "Model handle and language are required");
        return 0;
    }

    const char *lang = (*env)->GetStringUTFChars(env, j_lang, NULL);
    char err[512];
    memset(err, 0, sizeof err);

    tinyasr_file *f = tinyasr_file_new(
        m,
        lang,
        (uint32_t)(beam < 0 ? 0 : beam),
        err,
        sizeof err
    );

    (*env)->ReleaseStringUTFChars(env, j_lang, lang);

    if (f == NULL) {
        LOGE("tinyasr_file_new failed: %s", err);
        throw_runtime(env, "java/lang/IllegalStateException", err[0] ? err : "Failed to create TinyASR file decoder");
        return 0;
    }
    return (jlong)(uintptr_t)f;
}

JNIEXPORT void JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeFilePush(
    JNIEnv *env,
    jobject thiz,
    jlong file_handle,
    jfloatArray j_pcm,
    jint count
) {
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)file_handle;
    if (f == NULL || j_pcm == NULL || count <= 0) return;

    jsize arr_len = (*env)->GetArrayLength(env, j_pcm);
    size_t n = (size_t)(count < arr_len ? count : arr_len);

    jfloat *pcm = (*env)->GetFloatArrayElements(env, j_pcm, NULL);
    if (pcm == NULL) return;
    tinyasr_file_push(f, pcm, n);
    (*env)->ReleaseFloatArrayElements(env, j_pcm, pcm, JNI_ABORT);
}

JNIEXPORT void JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeFileFinish(
    JNIEnv *env,
    jobject thiz,
    jlong file_handle
) {
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)file_handle;
    if (f != NULL) {
        tinyasr_file_finish(f);
    }
}

JNIEXPORT jstring JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeFileNext(
    JNIEnv *env,
    jobject thiz,
    jlong file_handle
) {
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)file_handle;
    if (f == NULL) return NULL;
    const char *json = tinyasr_file_next(f);
    if (json == NULL) return NULL;
    return utf8_to_jstring(env, json);
}

JNIEXPORT jfloat JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeFileProgress(
    JNIEnv *env,
    jobject thiz,
    jlong file_handle
) {
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)file_handle;
    return (jfloat)tinyasr_file_progress(f);
}

JNIEXPORT void JNICALL
Java_com_tinyflow_app_asr_TinyAsrNative_nativeFileFree(
    JNIEnv *env,
    jobject thiz,
    jlong file_handle
) {
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)file_handle;
    if (f != NULL) {
        tinyasr_file_free(f);
    }
}
