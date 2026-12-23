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

static jlong lh_new(JNIEnv *env, jclass clazz, jlong lang_ptr, jint state) {
    (void)env; (void)clazz;
    return (jlong)(uintptr_t)ts_lookahead_iterator_new(
        (const TSLanguage *)(uintptr_t)lang_ptr, (TSStateId)state
    );
}

static void lh_delete(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    ts_lookahead_iterator_delete((TSLookaheadIterator *)(uintptr_t)ptr);
}

static jboolean lh_reset_state(JNIEnv *env, jclass clazz, jlong ptr, jint state) {
    (void)env; (void)clazz;
    return (jboolean)ts_lookahead_iterator_reset_state(
        (TSLookaheadIterator *)(uintptr_t)ptr, (TSStateId)state
    );
}

static jboolean lh_reset(JNIEnv *env, jclass clazz, jlong ptr, jlong lang_ptr, jint state) {
    (void)env; (void)clazz;
    return (jboolean)ts_lookahead_iterator_reset(
        (TSLookaheadIterator *)(uintptr_t)ptr,
        (const TSLanguage *)(uintptr_t)lang_ptr,
        (TSStateId)state
    );
}

static jobject lh_language(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    return ts_wrap_language(env, ts_lookahead_iterator_language(
        (const TSLookaheadIterator *)(uintptr_t)ptr
    ));
}

static jboolean lh_next(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_lookahead_iterator_next((TSLookaheadIterator *)(uintptr_t)ptr);
}

static jint lh_current_symbol(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_lookahead_iterator_current_symbol((const TSLookaheadIterator *)(uintptr_t)ptr);
}

static jstring lh_current_symbol_name(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    return ts_new_jstring(env, ts_lookahead_iterator_current_symbol_name(
        (const TSLookaheadIterator *)(uintptr_t)ptr
    ));
}

const JNINativeMethod g_ts_lookahead_methods[] = {
    {"nativeNew", "(JI)J", (void *)&lh_new},
    {"nativeDelete", "(J)V", (void *)&lh_delete},
    {"nativeResetState", "(JI)Z", (void *)&lh_reset_state},
    {"nativeReset", "(JJI)Z", (void *)&lh_reset},
    {"nativeLanguage", "(J)L" TS_PKG "TSLanguage;", (void *)&lh_language},
    {"nativeNext", "(J)Z", (void *)&lh_next},
    {"nativeCurrentSymbol", "(J)I", (void *)&lh_current_symbol},
    {"nativeCurrentSymbolName", "(J)Ljava/lang/String;", (void *)&lh_current_symbol_name},
};

const jint g_ts_lookahead_method_count =
    (jint)(sizeof(g_ts_lookahead_methods) / sizeof(JNINativeMethod));
