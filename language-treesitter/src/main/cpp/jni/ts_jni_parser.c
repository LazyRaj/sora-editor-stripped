/*******************************************************************************
 *    sora-editor - the awesome code editor for Android
 *    https://github.com/Rosemoe/sora-editor
 *    Copyright (C) 2020-2024  Rosemoe
 *
 *     This library is free software; you can redistribute it and/or
 *     modify it under the terms of the GNU Lesser General Public
 *     License as published by the Free Software Foundation; either
 *     version 2.1 of the License, or (at your option) any later version.
 *
 *     Author: Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 ******************************************************************************/

#include "ts_jni_common.h"

typedef struct {
    JNIEnv *env;
    jobject callback;
    char *buffer;
    size_t capacity;
} ReadPayload;

typedef struct {
    JNIEnv *env;
    jobject callback;
} ProgressPayload;

static void log_bridge(void *payload, TSLogType log_type, const char *buffer) {
    if (!payload || !g_ts_jvm) return;
    JNIEnv *env = NULL;
    bool attached = false;
    jint rc = (*g_ts_jvm)->GetEnv(g_ts_jvm, (void **)&env, JNI_VERSION_1_6);
    if (rc == JNI_EDETACHED) {
        if ((*g_ts_jvm)->AttachCurrentThread(g_ts_jvm, &env, NULL) != JNI_OK) return;
        attached = true;
    } else if (rc != JNI_OK) {
        return;
    }
    jstring msg = (*env)->NewStringUTF(env, buffer ? buffer : "");
    (*env)->CallVoidMethod(env, (jobject)payload, g_ts_methods.TSLogCallback_onLog,
                           (jint)log_type, msg);
    if (msg) (*env)->DeleteLocalRef(env, msg);
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    if (attached) (*g_ts_jvm)->DetachCurrentThread(g_ts_jvm);
}

static const char *read_bridge(void *payload, uint32_t byte_index, TSPoint position,
                               uint32_t *bytes_read) {
    ReadPayload *rp = (ReadPayload *)payload;
    JNIEnv *env = rp->env;
    *bytes_read = 0;

    jbyteArray arr = (jbyteArray)(*env)->CallObjectMethod(
        env, rp->callback, g_ts_methods.TSReadCallback_read,
        (jint)byte_index, (jint)position.row, (jint)position.column
    );
    if ((*env)->ExceptionCheck(env) || !arr) {
        if (arr) (*env)->DeleteLocalRef(env, arr);
        return NULL;
    }
    jsize len = (*env)->GetArrayLength(env, arr);
    if (len <= 0) {
        (*env)->DeleteLocalRef(env, arr);
        return NULL;
    }
    if ((size_t)len > rp->capacity) {
        char *grown = (char *)realloc(rp->buffer, (size_t)len);
        if (!grown) {
            (*env)->DeleteLocalRef(env, arr);
            TS_THROW(env, OutOfMemoryError, "Failed to grow read callback buffer");
            return NULL;
        }
        rp->buffer = grown;
        rp->capacity = (size_t)len;
    }
    (*env)->GetByteArrayRegion(env, arr, 0, len, (jbyte *)rp->buffer);
    (*env)->DeleteLocalRef(env, arr);
    *bytes_read = (uint32_t)len;
    return rp->buffer;
}

static bool progress_bridge(TSParseState *state) {
    ProgressPayload *pp = (ProgressPayload *)state->payload;
    JNIEnv *env = pp->env;
    if ((*env)->ExceptionCheck(env)) return true;
    jboolean stop = (*env)->CallBooleanMethod(
        env, pp->callback, g_ts_methods.TSParseProgressCallback_onProgress,
        (jint)state->current_byte_offset, (jboolean)state->has_error
    );
    if ((*env)->ExceptionCheck(env)) return true;
    return (bool)stop;
}

static jlong parser_new(JNIEnv *env, jclass clazz) {
    (void)env; (void)clazz;
    return (jlong)(uintptr_t)ts_parser_new();
}

static void parser_delete(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    TSParser *self = (TSParser *)(uintptr_t)ptr;
    TSLogger logger = ts_parser_logger(self);
    if (logger.payload) {
        (*env)->DeleteGlobalRef(env, (jobject)logger.payload);
    }
    ts_parser_delete(self);
}

static jboolean parser_set_language(JNIEnv *env, jclass clazz, jlong ptr, jlong lang_ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_parser_set_language((TSParser *)(uintptr_t)ptr,
                                             (const TSLanguage *)(uintptr_t)lang_ptr);
}

static jobject parser_language(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    return ts_wrap_language(env, ts_parser_language((TSParser *)(uintptr_t)ptr));
}

static jboolean parser_set_included_ranges(JNIEnv *env, jclass clazz, jlong ptr, jobjectArray ranges) {
    (void)clazz;
    TSParser *self = (TSParser *)(uintptr_t)ptr;
    if (!ranges) {
        return (jboolean)ts_parser_set_included_ranges(self, NULL, 0);
    }
    jsize count = (*env)->GetArrayLength(env, ranges);
    if (count == 0) {
        return (jboolean)ts_parser_set_included_ranges(self, NULL, 0);
    }
    TSRange *ts_ranges = (TSRange *)calloc((size_t)count, sizeof(TSRange));
    if (!ts_ranges) {
        TS_THROW(env, OutOfMemoryError, "Failed to allocate TSRange array");
        return JNI_FALSE;
    }
    for (jsize i = 0; i < count; ++i) {
        jobject r = (*env)->GetObjectArrayElement(env, ranges, i);
        ts_ranges[i] = ts_unmarshal_range(env, r);
        (*env)->DeleteLocalRef(env, r);
    }
    bool ok = ts_parser_set_included_ranges(self, ts_ranges, (uint32_t)count);
    free(ts_ranges);
    return (jboolean)ok;
}

static jobjectArray parser_included_ranges(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    uint32_t count = 0;
    const TSRange *ranges = ts_parser_included_ranges((TSParser *)(uintptr_t)ptr, &count);
    jobjectArray arr = (*env)->NewObjectArray(env, (jsize)count, g_ts_classes.TSRange, NULL);
    if (!arr || !ranges) return arr;
    for (uint32_t i = 0; i < count; ++i) {
        jobject r = ts_marshal_range(env, ranges[i]);
        (*env)->SetObjectArrayElement(env, arr, (jsize)i, r);
        (*env)->DeleteLocalRef(env, r);
    }
    return arr;
}

static void parser_set_logger(JNIEnv *env, jclass clazz, jlong ptr, jobject callback) {
    (void)clazz;
    TSParser *self = (TSParser *)(uintptr_t)ptr;
    TSLogger prev = ts_parser_logger(self);
    if (prev.payload) {
        (*env)->DeleteGlobalRef(env, (jobject)prev.payload);
    }
    TSLogger next = {0};
    if (callback) {
        next.payload = (void *)(*env)->NewGlobalRef(env, callback);
        next.log = log_bridge;
    }
    ts_parser_set_logger(self, next);
}

static jlong parser_parse_bytes(JNIEnv *env, jclass clazz, jlong ptr, jbyteArray bytes,
                                jint length, jint encoding, jlong old_tree_ptr) {
    (void)clazz;
    TSParser *self = (TSParser *)(uintptr_t)ptr;
    const TSTree *old_tree = (const TSTree *)(uintptr_t)old_tree_ptr;
    jbyte *data = (*env)->GetByteArrayElements(env, bytes, NULL);
    if (!data) {
        TS_THROW(env, OutOfMemoryError, "Failed to access source byte array");
        return 0;
    }
    TSTree *tree = ts_parser_parse_string_encoding(
        self, old_tree, (const char *)data, (uint32_t)length, (TSInputEncoding)encoding
    );
    (*env)->ReleaseByteArrayElements(env, bytes, data, JNI_ABORT);
    return (jlong)(uintptr_t)tree;
}

static jlong parser_parse_utf16_string(JNIEnv *env, jclass clazz, jlong ptr, jstring source,
                                       jlong old_tree_ptr) {
    (void)clazz;
    TSParser *self = (TSParser *)(uintptr_t)ptr;
    const TSTree *old_tree = (const TSTree *)(uintptr_t)old_tree_ptr;
    jsize char_len = (*env)->GetStringLength(env, source);
    const jchar *chars = (*env)->GetStringChars(env, source, NULL);
    if (!chars) {
        TS_THROW(env, OutOfMemoryError, "Failed to access UTF-16 string chars");
        return 0;
    }
    TSTree *tree = ts_parser_parse_string_encoding(
        self, old_tree, (const char *)chars, (uint32_t)(char_len * 2), TSInputEncodingUTF16LE
    );
    (*env)->ReleaseStringChars(env, source, chars);
    return (jlong)(uintptr_t)tree;
}

static jlong parser_parse_callback(JNIEnv *env, jclass clazz, jlong ptr, jint encoding,
                                   jlong old_tree_ptr, jobject read_cb, jobject progress_cb) {
    (void)clazz;
    TSParser *self = (TSParser *)(uintptr_t)ptr;
    const TSTree *old_tree = (const TSTree *)(uintptr_t)old_tree_ptr;
    ReadPayload rp = {.env = env, .callback = read_cb, .buffer = NULL, .capacity = 0};
    TSInput input = {
        .payload = &rp,
        .read = read_bridge,
        .encoding = (TSInputEncoding)encoding,
    };
    TSTree *tree = NULL;
    if (progress_cb) {
        ProgressPayload pp = {.env = env, .callback = progress_cb};
        TSParseOptions opts = {
            .payload = &pp,
            .progress_callback = progress_bridge,
        };
        tree = ts_parser_parse_with_options(self, old_tree, input, opts);
    } else {
        tree = ts_parser_parse(self, old_tree, input);
    }
    free(rp.buffer);
    if ((*env)->ExceptionCheck(env)) {
        if (tree) ts_tree_delete(tree);
        return 0;
    }
    return (jlong)(uintptr_t)tree;
}

static void parser_reset(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    ts_parser_reset((TSParser *)(uintptr_t)ptr);
}

static void parser_print_dot_graphs(JNIEnv *env, jclass clazz, jlong ptr, jint fd) {
    (void)env; (void)clazz;
    ts_parser_print_dot_graphs((TSParser *)(uintptr_t)ptr, (int)fd);
}

const JNINativeMethod g_ts_parser_methods[] = {
    {"nativeNew", "()J", (void *)&parser_new},
    {"nativeDelete", "(J)V", (void *)&parser_delete},
    {"nativeSetLanguage", "(JJ)Z", (void *)&parser_set_language},
    {"nativeLanguage", "(J)L" TS_PKG "TSLanguage;", (void *)&parser_language},
    {"nativeSetIncludedRanges", "(J[L" TS_PKG "TSRange;)Z", (void *)&parser_set_included_ranges},
    {"nativeIncludedRanges", "(J)[L" TS_PKG "TSRange;", (void *)&parser_included_ranges},
    {"nativeSetLogger", "(JL" TS_PKG "TSLogCallback;)V", (void *)&parser_set_logger},
    {"nativeParseBytes", "(J[BIIJ)J", (void *)&parser_parse_bytes},
    {"nativeParseUtf16String", "(JLjava/lang/String;J)J", (void *)&parser_parse_utf16_string},
    {"nativeParseCallback", "(JIJL" TS_PKG "TSReadCallback;L" TS_PKG "TSParseProgressCallback;)J", (void *)&parser_parse_callback},
    {"nativeReset", "(J)V", (void *)&parser_reset},
    {"nativePrintDotGraphs", "(JI)V", (void *)&parser_print_dot_graphs},
};

const jint g_ts_parser_method_count =
    (jint)(sizeof(g_ts_parser_methods) / sizeof(JNINativeMethod));
