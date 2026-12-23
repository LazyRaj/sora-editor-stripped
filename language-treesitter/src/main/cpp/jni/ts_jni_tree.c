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

static jlong tree_copy(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jlong)(uintptr_t)ts_tree_copy((const TSTree *)(uintptr_t)ptr);
}

static void tree_delete(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    ts_tree_delete((TSTree *)(uintptr_t)ptr);
}

static jobject tree_root_node(JNIEnv *env, jobject thiz, jlong ptr) {
    return ts_marshal_node(env, ts_tree_root_node((const TSTree *)(uintptr_t)ptr), thiz);
}

static jobject tree_root_node_with_offset(JNIEnv *env, jobject thiz, jlong ptr,
                                          jint offset_bytes, jint row, jint col) {
    TSPoint extent = {(uint32_t)row, (uint32_t)col};
    TSNode node = ts_tree_root_node_with_offset((const TSTree *)(uintptr_t)ptr,
                                                (uint32_t)offset_bytes, extent);
    return ts_marshal_node(env, node, thiz);
}

static jobject tree_language(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    return ts_wrap_language(env, ts_tree_language((const TSTree *)(uintptr_t)ptr));
}

static void tree_edit(JNIEnv *env, jclass clazz, jlong ptr, jobject edit_obj) {
    (void)clazz;
    TSInputEdit edit = ts_unmarshal_edit(env, edit_obj);
    ts_tree_edit((TSTree *)(uintptr_t)ptr, &edit);
}

static jobjectArray tree_changed_ranges(JNIEnv *env, jclass clazz, jlong old_ptr, jlong new_ptr) {
    (void)clazz;
    uint32_t len = 0;
    TSRange *ranges = ts_tree_get_changed_ranges(
        (const TSTree *)(uintptr_t)old_ptr, (const TSTree *)(uintptr_t)new_ptr, &len
    );
    jobjectArray arr = (*env)->NewObjectArray(env, (jsize)len, g_ts_classes.TSRange, NULL);
    if (!arr || !ranges) {
        free(ranges);
        return arr;
    }
    for (uint32_t i = 0; i < len; ++i) {
        jobject r = ts_marshal_range(env, ranges[i]);
        (*env)->SetObjectArrayElement(env, arr, (jsize)i, r);
        (*env)->DeleteLocalRef(env, r);
    }
    free(ranges);
    return arr;
}

static jobjectArray tree_included_ranges(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    uint32_t len = 0;
    TSRange *ranges = ts_tree_included_ranges((const TSTree *)(uintptr_t)ptr, &len);
    jobjectArray arr = (*env)->NewObjectArray(env, (jsize)len, g_ts_classes.TSRange, NULL);
    if (!arr || !ranges) {
        free(ranges);
        return arr;
    }
    for (uint32_t i = 0; i < len; ++i) {
        jobject r = ts_marshal_range(env, ranges[i]);
        (*env)->SetObjectArrayElement(env, arr, (jsize)i, r);
        (*env)->DeleteLocalRef(env, r);
    }
    free(ranges);
    return arr;
}

static void tree_print_dot_graph(JNIEnv *env, jclass clazz, jlong ptr, jint fd) {
    (void)env; (void)clazz;
    ts_tree_print_dot_graph((const TSTree *)(uintptr_t)ptr, (int)fd);
}

const JNINativeMethod g_ts_tree_methods[] = {
    {"nativeCopy", "(J)J", (void *)&tree_copy},
    {"nativeDelete", "(J)V", (void *)&tree_delete},
    {"nativeRootNode", "(J)L" TS_PKG "TSNode;", (void *)&tree_root_node},
    {"nativeRootNodeWithOffset", "(JIII)L" TS_PKG "TSNode;", (void *)&tree_root_node_with_offset},
    {"nativeLanguage", "(J)L" TS_PKG "TSLanguage;", (void *)&tree_language},
    {"nativeEdit", "(JL" TS_PKG "TSInputEdit;)V", (void *)&tree_edit},
    {"nativeChangedRanges", "(JJ)[L" TS_PKG "TSRange;", (void *)&tree_changed_ranges},
    {"nativeIncludedRanges", "(J)[L" TS_PKG "TSRange;", (void *)&tree_included_ranges},
    {"nativePrintDotGraph", "(JI)V", (void *)&tree_print_dot_graph},
};

const jint g_ts_tree_method_count =
    (jint)(sizeof(g_ts_tree_methods) / sizeof(JNINativeMethod));
