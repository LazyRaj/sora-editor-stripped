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

/**
 * Wraps a TSQueryCursor together with heap-stable progress callback state.
 *
 * In tree-sitter, `ts_query_cursor_exec_with_options` retains the `payload`
 * pointer inside `TSQueryCursor` and invokes `progress_callback` later during
 * `ts_query_cursor_next_match` / `ts_query_cursor_next_capture`. Storing the
 * payload on the stack inside `qc_exec` would leave a dangling pointer and
 * cause SIGBUS/SIGSEGV on the next cursor advance.
 */
typedef struct {
    TSQueryCursor *cursor;
    TSQueryCursorOptions opts; /* Must outlive exec -> next_match/next_capture! */
    JNIEnv *env;
    jobject progress_cb;       /* GlobalRef, or NULL when unused */
} SoraQueryCursor;

static void clear_progress_cb(JNIEnv *env, SoraQueryCursor *wrap) {
    if (wrap->progress_cb) {
        (*env)->DeleteGlobalRef(env, wrap->progress_cb);
        wrap->progress_cb = NULL;
    }
}

static bool query_progress_bridge(TSQueryCursorState *state) {
    SoraQueryCursor *wrap = (SoraQueryCursor *)state->payload;
    if (!wrap || !wrap->env || !wrap->progress_cb) return false;
    JNIEnv *env = wrap->env;
    if ((*env)->ExceptionCheck(env)) return true;
    jboolean stop = (*env)->CallBooleanMethod(
        env, wrap->progress_cb, g_ts_methods.TSQueryProgressCallback_onProgress,
        (jint)state->current_byte_offset
    );
    if ((*env)->ExceptionCheck(env)) return true;
    return (bool)stop;
}

static jlong qc_new(JNIEnv *env, jclass clazz) {
    (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)calloc(1, sizeof(SoraQueryCursor));
    if (!wrap) {
        TS_THROW(env, OutOfMemoryError, "Failed to allocate TSQueryCursor wrapper");
        return 0;
    }
    wrap->cursor = ts_query_cursor_new();
    if (!wrap->cursor) {
        free(wrap);
        TS_THROW(env, OutOfMemoryError, "Failed to allocate TSQueryCursor");
        return 0;
    }
    return (jlong)(uintptr_t)wrap;
}

static void qc_delete(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    if (!wrap) return;
    clear_progress_cb(env, wrap);
    if (wrap->cursor) {
        ts_query_cursor_delete(wrap->cursor);
        wrap->cursor = NULL;
    }
    free(wrap);
}

static void qc_exec(JNIEnv *env, jclass clazz, jlong ptr, jlong query_ptr, jobject node_obj, jobject progress_cb) {
    (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    const TSQuery *query = (const TSQuery *)(uintptr_t)query_ptr;
    TSNode node = ts_unmarshal_node(env, node_obj);

    clear_progress_cb(env, wrap);
    wrap->env = env;

    if (progress_cb) {
        wrap->progress_cb = (*env)->NewGlobalRef(env, progress_cb);
        wrap->opts.payload = wrap;
        wrap->opts.progress_callback = query_progress_bridge;
        ts_query_cursor_exec_with_options(wrap->cursor, query, node, &wrap->opts);
    } else {
        wrap->opts.payload = NULL;
        wrap->opts.progress_callback = NULL;
        ts_query_cursor_exec(wrap->cursor, query, node);
    }
}

static jboolean qc_did_exceed_match_limit(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    return (jboolean)ts_query_cursor_did_exceed_match_limit(wrap->cursor);
}

static jint qc_match_limit(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    return (jint)ts_query_cursor_match_limit(wrap->cursor);
}

static void qc_set_match_limit(JNIEnv *env, jclass clazz, jlong ptr, jint limit) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    ts_query_cursor_set_match_limit(wrap->cursor, (uint32_t)limit);
}

static jboolean qc_set_byte_range(JNIEnv *env, jclass clazz, jlong ptr, jint start, jint end) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    return (jboolean)ts_query_cursor_set_byte_range(wrap->cursor, (uint32_t)start, (uint32_t)end);
}

static jboolean qc_set_containing_byte_range(JNIEnv *env, jclass clazz, jlong ptr, jint start, jint end) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    return (jboolean)ts_query_cursor_set_containing_byte_range(wrap->cursor, (uint32_t)start, (uint32_t)end);
}

static jboolean qc_set_point_range(JNIEnv *env, jclass clazz, jlong ptr, jint sr, jint sc, jint er, jint ec) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    TSPoint s = {(uint32_t)sr, (uint32_t)sc};
    TSPoint e = {(uint32_t)er, (uint32_t)ec};
    return (jboolean)ts_query_cursor_set_point_range(wrap->cursor, s, e);
}

static jboolean qc_set_containing_point_range(JNIEnv *env, jclass clazz, jlong ptr, jint sr, jint sc, jint er, jint ec) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    TSPoint s = {(uint32_t)sr, (uint32_t)sc};
    TSPoint e = {(uint32_t)er, (uint32_t)ec};
    return (jboolean)ts_query_cursor_set_containing_point_range(wrap->cursor, s, e);
}

static void qc_set_max_start_depth(JNIEnv *env, jclass clazz, jlong ptr, jint depth) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    ts_query_cursor_set_max_start_depth(wrap->cursor, (uint32_t)depth);
}

static void qc_remove_match(JNIEnv *env, jclass clazz, jlong ptr, jint match_id) {
    (void)env; (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    ts_query_cursor_remove_match(wrap->cursor, (uint32_t)match_id);
}

static jobject build_match(JNIEnv *env, const TSQueryMatch *match, jobject tree) {
    jobjectArray captures = (*env)->NewObjectArray(
        env, (jsize)match->capture_count, g_ts_classes.TSQueryCapture, NULL
    );
    if (!captures) return NULL;
    for (uint16_t i = 0; i < match->capture_count; ++i) {
        TSQueryCapture c = match->captures[i];
        jobject node = ts_marshal_node(env, c.node, tree);
        jobject cap = (*env)->NewObject(
            env, g_ts_classes.TSQueryCapture, g_ts_methods.TSQueryCapture_init,
            (jint)c.index, node
        );
        if (cap) {
            (*env)->SetObjectArrayElement(env, captures, (jsize)i, cap);
            (*env)->DeleteLocalRef(env, cap);
        }
        if (node) (*env)->DeleteLocalRef(env, node);
    }
    jobject match_obj = (*env)->NewObject(
        env, g_ts_classes.TSQueryMatch, g_ts_methods.TSQueryMatch_init,
        (jint)match->id, (jint)match->pattern_index, captures
    );
    (*env)->DeleteLocalRef(env, captures);
    return match_obj;
}

static jobject qc_next_match(JNIEnv *env, jclass clazz, jlong ptr, jobject tree) {
    (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    wrap->env = env;
    TSQueryMatch match;
    if (!ts_query_cursor_next_match(wrap->cursor, &match)) {
        return NULL;
    }
    return build_match(env, &match, tree);
}

static jobject qc_next_capture(JNIEnv *env, jclass clazz, jlong ptr, jobject tree, jintArray out_capture_idx) {
    (void)clazz;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    wrap->env = env;
    TSQueryMatch match;
    uint32_t capture_idx = 0;
    if (!ts_query_cursor_next_capture(wrap->cursor, &match, &capture_idx)) {
        return NULL;
    }
    if (out_capture_idx) {
        jint v = (jint)capture_idx;
        (*env)->SetIntArrayRegion(env, out_capture_idx, 0, 1, &v);
    }
    return build_match(env, &match, tree);
}

/**
 * High-performance batch capture reader:
 * Writes up to max_entries captures into out_buf as 4 ints each:
 *   [startByte, endByte, captureIndex, patternIndex]
 * Returns number of captures written (0 when exhausted).
 */
static jint qc_next_captures_packed(JNIEnv *env, jclass clazz, jlong ptr, jintArray out_buf, jint max_entries) {
    (void)clazz;
    if (!out_buf || max_entries <= 0) return 0;
    SoraQueryCursor *wrap = (SoraQueryCursor *)(uintptr_t)ptr;
    wrap->env = env;
    jint *buf = (jint *)malloc(sizeof(jint) * (size_t)max_entries * 4);
    if (!buf) return 0;

    jint written = 0;
    TSQueryMatch match;
    uint32_t cap_idx = 0;
    while (written < max_entries && ts_query_cursor_next_capture(wrap->cursor, &match, &cap_idx)) {
        TSQueryCapture c = match.captures[cap_idx];
        jint base = written * 4;
        buf[base]     = (jint)ts_node_start_byte(c.node);
        buf[base + 1] = (jint)ts_node_end_byte(c.node);
        buf[base + 2] = (jint)c.index;
        buf[base + 3] = (jint)match.pattern_index;
        written++;
    }
    if (written > 0) {
        (*env)->SetIntArrayRegion(env, out_buf, 0, written * 4, buf);
    }
    free(buf);
    return written;
}

const JNINativeMethod g_ts_query_cursor_methods[] = {
    {"nativeNew", "()J", (void *)&qc_new},
    {"nativeDelete", "(J)V", (void *)&qc_delete},
    {"nativeExec", "(JJL" TS_PKG "TSNode;L" TS_PKG "TSQueryProgressCallback;)V", (void *)&qc_exec},
    {"nativeDidExceedMatchLimit", "(J)Z", (void *)&qc_did_exceed_match_limit},
    {"nativeMatchLimit", "(J)I", (void *)&qc_match_limit},
    {"nativeSetMatchLimit", "(JI)V", (void *)&qc_set_match_limit},
    {"nativeSetByteRange", "(JII)Z", (void *)&qc_set_byte_range},
    {"nativeSetContainingByteRange", "(JII)Z", (void *)&qc_set_containing_byte_range},
    {"nativeSetPointRange", "(JIIII)Z", (void *)&qc_set_point_range},
    {"nativeSetContainingPointRange", "(JIIII)Z", (void *)&qc_set_containing_point_range},
    {"nativeSetMaxStartDepth", "(JI)V", (void *)&qc_set_max_start_depth},
    {"nativeRemoveMatch", "(JI)V", (void *)&qc_remove_match},
    {"nativeNextMatch", "(JL" TS_PKG "TSTree;)L" TS_PKG "TSQueryMatch;", (void *)&qc_next_match},
    {"nativeNextCapture", "(JL" TS_PKG "TSTree;[I)L" TS_PKG "TSQueryMatch;", (void *)&qc_next_capture},
    {"nativeNextCapturesPacked", "(J[II)I", (void *)&qc_next_captures_packed},
};

const jint g_ts_query_cursor_method_count =
    (jint)(sizeof(g_ts_query_cursor_methods) / sizeof(JNINativeMethod));
