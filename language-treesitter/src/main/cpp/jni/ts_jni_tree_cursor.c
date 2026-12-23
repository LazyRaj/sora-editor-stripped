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

static TSTreeCursor *alloc_cursor(TSTreeCursor value) {
    TSTreeCursor *p = (TSTreeCursor *)malloc(sizeof(TSTreeCursor));
    if (p) *p = value;
    return p;
}

static jlong tc_new(JNIEnv *env, jclass clazz, jobject node_obj) {
    (void)clazz;
    TSTreeCursor c = ts_tree_cursor_new(ts_unmarshal_node(env, node_obj));
    TSTreeCursor *p = alloc_cursor(c);
    if (!p) {
        TS_THROW(env, OutOfMemoryError, "Failed to allocate TSTreeCursor");
        return 0;
    }
    return (jlong)(uintptr_t)p;
}

static jlong tc_copy(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    TSTreeCursor c = ts_tree_cursor_copy((const TSTreeCursor *)(uintptr_t)ptr);
    TSTreeCursor *p = alloc_cursor(c);
    if (!p) {
        TS_THROW(env, OutOfMemoryError, "Failed to copy TSTreeCursor");
        return 0;
    }
    return (jlong)(uintptr_t)p;
}

static void tc_delete(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    TSTreeCursor *p = (TSTreeCursor *)(uintptr_t)ptr;
    ts_tree_cursor_delete(p);
    free(p);
}

static void tc_reset(JNIEnv *env, jclass clazz, jlong ptr, jobject node_obj) {
    (void)clazz;
    ts_tree_cursor_reset((TSTreeCursor *)(uintptr_t)ptr, ts_unmarshal_node(env, node_obj));
}

static void tc_reset_to(JNIEnv *env, jclass clazz, jlong ptr, jlong other_ptr) {
    (void)env; (void)clazz;
    ts_tree_cursor_reset_to((TSTreeCursor *)(uintptr_t)ptr,
                            (const TSTreeCursor *)(uintptr_t)other_ptr);
}

static jobject tc_current_node(JNIEnv *env, jclass clazz, jlong ptr, jobject tree) {
    (void)clazz;
    return ts_marshal_node(env, ts_tree_cursor_current_node((const TSTreeCursor *)(uintptr_t)ptr), tree);
}

static jstring tc_current_field_name(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    return ts_new_jstring(env, ts_tree_cursor_current_field_name((const TSTreeCursor *)(uintptr_t)ptr));
}

static jint tc_current_field_id(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_tree_cursor_current_field_id((const TSTreeCursor *)(uintptr_t)ptr);
}

static jint tc_current_depth(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_tree_cursor_current_depth((const TSTreeCursor *)(uintptr_t)ptr);
}

static jint tc_current_descendant_index(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_tree_cursor_current_descendant_index((const TSTreeCursor *)(uintptr_t)ptr);
}

static jboolean tc_goto_parent(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_tree_cursor_goto_parent((TSTreeCursor *)(uintptr_t)ptr);
}

static jboolean tc_goto_next_sibling(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_tree_cursor_goto_next_sibling((TSTreeCursor *)(uintptr_t)ptr);
}

static jboolean tc_goto_previous_sibling(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_tree_cursor_goto_previous_sibling((TSTreeCursor *)(uintptr_t)ptr);
}

static jboolean tc_goto_first_child(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_tree_cursor_goto_first_child((TSTreeCursor *)(uintptr_t)ptr);
}

static jboolean tc_goto_last_child(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_tree_cursor_goto_last_child((TSTreeCursor *)(uintptr_t)ptr);
}

static void tc_goto_descendant(JNIEnv *env, jclass clazz, jlong ptr, jint index) {
    (void)env; (void)clazz;
    ts_tree_cursor_goto_descendant((TSTreeCursor *)(uintptr_t)ptr, (uint32_t)index);
}

static jlong tc_goto_first_child_for_byte(JNIEnv *env, jclass clazz, jlong ptr, jint byte) {
    (void)env; (void)clazz;
    return (jlong)ts_tree_cursor_goto_first_child_for_byte((TSTreeCursor *)(uintptr_t)ptr, (uint32_t)byte);
}

static jlong tc_goto_first_child_for_point(JNIEnv *env, jclass clazz, jlong ptr, jint row, jint col) {
    (void)env; (void)clazz;
    TSPoint pt = {(uint32_t)row, (uint32_t)col};
    return (jlong)ts_tree_cursor_goto_first_child_for_point((TSTreeCursor *)(uintptr_t)ptr, pt);
}

const JNINativeMethod g_ts_tree_cursor_methods[] = {
    {"nativeNew", "(L" TS_PKG "TSNode;)J", (void *)&tc_new},
    {"nativeCopy", "(J)J", (void *)&tc_copy},
    {"nativeDelete", "(J)V", (void *)&tc_delete},
    {"nativeReset", "(JL" TS_PKG "TSNode;)V", (void *)&tc_reset},
    {"nativeResetTo", "(JJ)V", (void *)&tc_reset_to},
    {"nativeCurrentNode", "(JL" TS_PKG "TSTree;)L" TS_PKG "TSNode;", (void *)&tc_current_node},
    {"nativeCurrentFieldName", "(J)Ljava/lang/String;", (void *)&tc_current_field_name},
    {"nativeCurrentFieldId", "(J)I", (void *)&tc_current_field_id},
    {"nativeCurrentDepth", "(J)I", (void *)&tc_current_depth},
    {"nativeCurrentDescendantIndex", "(J)I", (void *)&tc_current_descendant_index},
    {"nativeGotoParent", "(J)Z", (void *)&tc_goto_parent},
    {"nativeGotoNextSibling", "(J)Z", (void *)&tc_goto_next_sibling},
    {"nativeGotoPreviousSibling", "(J)Z", (void *)&tc_goto_previous_sibling},
    {"nativeGotoFirstChild", "(J)Z", (void *)&tc_goto_first_child},
    {"nativeGotoLastChild", "(J)Z", (void *)&tc_goto_last_child},
    {"nativeGotoDescendant", "(JI)V", (void *)&tc_goto_descendant},
    {"nativeGotoFirstChildForByte", "(JI)J", (void *)&tc_goto_first_child_for_byte},
    {"nativeGotoFirstChildForPoint", "(JII)J", (void *)&tc_goto_first_child_for_point},
};

const jint g_ts_tree_cursor_method_count =
    (jint)(sizeof(g_ts_tree_cursor_methods) / sizeof(JNINativeMethod));
