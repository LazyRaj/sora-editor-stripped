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

#pragma once

#include <jni.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <tree_sitter/api.h>

#define TS_PKG "io/github/rosemoe/sora/editor/ts/binding/"

#define TS_CAT2_IMPL(a, b) a##_##b
#define TS_CAT2(a, b) TS_CAT2_IMPL(a, b)

#define TS_THROW(env, cls_field, msg) \
    (*(env))->ThrowNew((env), g_ts_classes.cls_field, (msg))

typedef struct {
    jclass IllegalArgumentException;
    jclass IllegalStateException;
    jclass IndexOutOfBoundsException;
    jclass OutOfMemoryError;
    jclass ArrayList;
    jclass String;
    jclass TSPoint;
    jclass TSRange;
    jclass TSInputEdit;
    jclass TSNode;
    jclass TSTree;
    jclass TSLanguage;
    jclass TSMetadata;
    jclass TSQueryCapture;
    jclass TSQueryMatch;
    jclass TSQueryErrorSyntax;
    jclass TSQueryErrorNodeType;
    jclass TSQueryErrorField;
    jclass TSQueryErrorCapture;
    jclass TSQueryErrorStructure;
    jclass TSQueryErrorLanguage;
    jclass TSLogCallback;
    jclass TSReadCallback;
    jclass TSParseProgressCallback;
    jclass TSQueryProgressCallback;
} TsClassCache;

typedef struct {
    jfieldID TSPoint_row;
    jfieldID TSPoint_column;
    jfieldID TSRange_startPoint;
    jfieldID TSRange_endPoint;
    jfieldID TSRange_startByte;
    jfieldID TSRange_endByte;
    jfieldID TSInputEdit_startByte;
    jfieldID TSInputEdit_oldEndByte;
    jfieldID TSInputEdit_newEndByte;
    jfieldID TSInputEdit_startPoint;
    jfieldID TSInputEdit_oldEndPoint;
    jfieldID TSInputEdit_newEndPoint;
    jfieldID TSNode_id;
    jfieldID TSNode_ctx0;
    jfieldID TSNode_ctx1;
    jfieldID TSNode_ctx2;
    jfieldID TSNode_ctx3;
    jfieldID TSNode_tree;
    jfieldID TSTree_nativePtr;
    jfieldID TSLanguage_nativePtr;
} TsFieldCache;

typedef struct {
    jmethodID ArrayList_init;
    jmethodID ArrayList_add;
    jmethodID TSPoint_init;
    jmethodID TSRange_init;
    jmethodID TSNode_init;
    jmethodID TSLanguage_fromNative;
    jmethodID TSMetadata_init;
    jmethodID TSQueryCapture_init;
    jmethodID TSQueryMatch_init;
    jmethodID TSQueryErrorSyntax_init;
    jmethodID TSQueryErrorNodeType_init;
    jmethodID TSQueryErrorField_init;
    jmethodID TSQueryErrorCapture_init;
    jmethodID TSQueryErrorStructure_init;
    jmethodID TSQueryErrorLanguage_init;
    jmethodID TSLogCallback_onLog;
    jmethodID TSReadCallback_read;
    jmethodID TSParseProgressCallback_onProgress;
    jmethodID TSQueryProgressCallback_onProgress;
} TsMethodCache;

extern JavaVM *g_ts_jvm;
extern TsClassCache g_ts_classes;
extern TsFieldCache g_ts_fields;
extern TsMethodCache g_ts_methods;

static inline jobject ts_marshal_point(JNIEnv *env, TSPoint p) {
    return (*env)->NewObject(env, g_ts_classes.TSPoint, g_ts_methods.TSPoint_init,
                             (jint)p.row, (jint)p.column);
}

static inline TSPoint ts_unmarshal_point(JNIEnv *env, jobject obj) {
    TSPoint p;
    p.row = (uint32_t)(*env)->GetIntField(env, obj, g_ts_fields.TSPoint_row);
    p.column = (uint32_t)(*env)->GetIntField(env, obj, g_ts_fields.TSPoint_column);
    return p;
}

static inline jobject ts_marshal_range(JNIEnv *env, TSRange r) {
    jobject start_pt = ts_marshal_point(env, r.start_point);
    jobject end_pt = ts_marshal_point(env, r.end_point);
    jobject range_obj = (*env)->NewObject(env, g_ts_classes.TSRange, g_ts_methods.TSRange_init,
                                          start_pt, end_pt, (jint)r.start_byte, (jint)r.end_byte);
    (*env)->DeleteLocalRef(env, start_pt);
    (*env)->DeleteLocalRef(env, end_pt);
    return range_obj;
}

static inline TSRange ts_unmarshal_range(JNIEnv *env, jobject obj) {
    TSRange r;
    jobject start_pt = (*env)->GetObjectField(env, obj, g_ts_fields.TSRange_startPoint);
    jobject end_pt = (*env)->GetObjectField(env, obj, g_ts_fields.TSRange_endPoint);
    r.start_point = ts_unmarshal_point(env, start_pt);
    r.end_point = ts_unmarshal_point(env, end_pt);
    r.start_byte = (uint32_t)(*env)->GetIntField(env, obj, g_ts_fields.TSRange_startByte);
    r.end_byte = (uint32_t)(*env)->GetIntField(env, obj, g_ts_fields.TSRange_endByte);
    (*env)->DeleteLocalRef(env, start_pt);
    (*env)->DeleteLocalRef(env, end_pt);
    return r;
}

static inline TSInputEdit ts_unmarshal_edit(JNIEnv *env, jobject obj) {
    TSInputEdit e;
    jobject sp = (*env)->GetObjectField(env, obj, g_ts_fields.TSInputEdit_startPoint);
    jobject op = (*env)->GetObjectField(env, obj, g_ts_fields.TSInputEdit_oldEndPoint);
    jobject np = (*env)->GetObjectField(env, obj, g_ts_fields.TSInputEdit_newEndPoint);
    e.start_byte = (uint32_t)(*env)->GetIntField(env, obj, g_ts_fields.TSInputEdit_startByte);
    e.old_end_byte = (uint32_t)(*env)->GetIntField(env, obj, g_ts_fields.TSInputEdit_oldEndByte);
    e.new_end_byte = (uint32_t)(*env)->GetIntField(env, obj, g_ts_fields.TSInputEdit_newEndByte);
    e.start_point = ts_unmarshal_point(env, sp);
    e.old_end_point = ts_unmarshal_point(env, op);
    e.new_end_point = ts_unmarshal_point(env, np);
    (*env)->DeleteLocalRef(env, sp);
    (*env)->DeleteLocalRef(env, op);
    (*env)->DeleteLocalRef(env, np);
    return e;
}

static inline jobject ts_marshal_node(JNIEnv *env, TSNode node, jobject tree) {
    if (ts_node_is_null(node)) {
        return NULL;
    }
    return (*env)->NewObject(
        env, g_ts_classes.TSNode, g_ts_methods.TSNode_init,
        (jlong)(uintptr_t)node.id,
        (jint)node.context[0],
        (jint)node.context[1],
        (jint)node.context[2],
        (jint)node.context[3],
        tree
    );
}

static inline TSNode ts_make_node(jlong id, jint c0, jint c1, jint c2, jint c3, jlong tree_ptr) {
    TSNode node;
    node.id = (const void *)(uintptr_t)id;
    node.context[0] = (uint32_t)c0;
    node.context[1] = (uint32_t)c1;
    node.context[2] = (uint32_t)c2;
    node.context[3] = (uint32_t)c3;
    node.tree = (const TSTree *)(uintptr_t)tree_ptr;
    return node;
}

static inline TSNode ts_unmarshal_node(JNIEnv *env, jobject obj) {
    jobject tree = (*env)->GetObjectField(env, obj, g_ts_fields.TSNode_tree);
    jlong tree_ptr = tree ? (*env)->GetLongField(env, tree, g_ts_fields.TSTree_nativePtr) : 0;
    TSNode node = ts_make_node(
        (*env)->GetLongField(env, obj, g_ts_fields.TSNode_id),
        (*env)->GetIntField(env, obj, g_ts_fields.TSNode_ctx0),
        (*env)->GetIntField(env, obj, g_ts_fields.TSNode_ctx1),
        (*env)->GetIntField(env, obj, g_ts_fields.TSNode_ctx2),
        (*env)->GetIntField(env, obj, g_ts_fields.TSNode_ctx3),
        tree_ptr
    );
    if (tree) (*env)->DeleteLocalRef(env, tree);
    return node;
}

static inline jobject ts_wrap_language(JNIEnv *env, const TSLanguage *lang) {
    if (!lang) return NULL;
    return (*env)->CallStaticObjectMethod(env, g_ts_classes.TSLanguage,
                                          g_ts_methods.TSLanguage_fromNative,
                                          (jlong)(uintptr_t)lang);
}

static inline jstring ts_new_jstring(JNIEnv *env, const char *s) {
    return s ? (*env)->NewStringUTF(env, s) : NULL;
}

static inline jstring ts_new_jstring_len(JNIEnv *env, const char *s, uint32_t len) {
    if (!s) return NULL;
    char *buf = (char *)malloc((size_t)len + 1);
    if (!buf) return NULL;
    memcpy(buf, s, len);
    buf[len] = '\0';
    jstring res = (*env)->NewStringUTF(env, buf);
    free(buf);
    return res;
}
