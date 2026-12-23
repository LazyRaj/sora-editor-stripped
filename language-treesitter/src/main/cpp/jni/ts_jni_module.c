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

JavaVM *g_ts_jvm = NULL;
TsClassCache g_ts_classes = {0};
TsFieldCache g_ts_fields = {0};
TsMethodCache g_ts_methods = {0};

extern const JNINativeMethod g_ts_language_methods[];
extern const jint g_ts_language_method_count;
extern const JNINativeMethod g_ts_parser_methods[];
extern const jint g_ts_parser_method_count;
extern const JNINativeMethod g_ts_tree_methods[];
extern const jint g_ts_tree_method_count;
extern const JNINativeMethod g_ts_node_methods[];
extern const jint g_ts_node_method_count;
extern const JNINativeMethod g_ts_tree_cursor_methods[];
extern const jint g_ts_tree_cursor_method_count;
extern const JNINativeMethod g_ts_query_methods[];
extern const jint g_ts_query_method_count;
extern const JNINativeMethod g_ts_query_cursor_methods[];
extern const jint g_ts_query_cursor_method_count;
extern const JNINativeMethod g_ts_lookahead_methods[];
extern const jint g_ts_lookahead_method_count;

static bool cache_class(JNIEnv *env, const char *name, jclass *out) {
    jclass local = (*env)->FindClass(env, name);
    if (!local) return false;
    *out = (jclass)(*env)->NewGlobalRef(env, local);
    (*env)->DeleteLocalRef(env, local);
    return *out != NULL;
}

static bool register_natives(JNIEnv *env, jclass clazz, const JNINativeMethod *methods, jint count) {
    return (*env)->RegisterNatives(env, clazz, methods, count) == JNI_OK;
}

static jintArray ts_edit_point(JNIEnv *env, jclass clazz, jint row, jint col, jint byte_offset, jobject edit_obj) {
    (void)clazz;
    TSPoint pt = {(uint32_t)row, (uint32_t)col};
    uint32_t pb = (uint32_t)byte_offset;
    TSInputEdit edit = ts_unmarshal_edit(env, edit_obj);
    ts_point_edit(&pt, &pb, &edit);
    jint out[3] = {(jint)pt.row, (jint)pt.column, (jint)pb};
    jintArray arr = (*env)->NewIntArray(env, 3);
    if (arr) (*env)->SetIntArrayRegion(env, arr, 0, 3, out);
    return arr;
}

static jobject ts_edit_range(JNIEnv *env, jclass clazz, jobject range_obj, jobject edit_obj) {
    (void)clazz;
    TSRange r = ts_unmarshal_range(env, range_obj);
    TSInputEdit edit = ts_unmarshal_edit(env, edit_obj);
    ts_range_edit(&r, &edit);
    return ts_marshal_range(env, r);
}

static jint ts_abi_version(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return TREE_SITTER_LANGUAGE_VERSION;
}

static jint ts_min_abi_version(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return TREE_SITTER_MIN_COMPATIBLE_LANGUAGE_VERSION;
}

static const JNINativeMethod g_ts_native_methods[] = {
    {"nativeLanguageVersion", "()I", (void *)&ts_abi_version},
    {"nativeMinCompatibleLanguageVersion", "()I", (void *)&ts_min_abi_version},
    {"nativeEditPoint", "(IIIL" TS_PKG "TSInputEdit;)[I", (void *)&ts_edit_point},
    {"nativeEditRange", "(L" TS_PKG "TSRange;L" TS_PKG "TSInputEdit;)L" TS_PKG "TSRange;", (void *)&ts_edit_range},
};

JNIEXPORT jint JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)reserved;
    g_ts_jvm = vm;

    JNIEnv *env = NULL;
    if ((*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) {
        return JNI_ERR;
    }

    if (!cache_class(env, "java/lang/IllegalArgumentException", &g_ts_classes.IllegalArgumentException) ||
        !cache_class(env, "java/lang/IllegalStateException", &g_ts_classes.IllegalStateException) ||
        !cache_class(env, "java/lang/IndexOutOfBoundsException", &g_ts_classes.IndexOutOfBoundsException) ||
        !cache_class(env, "java/lang/OutOfMemoryError", &g_ts_classes.OutOfMemoryError) ||
        !cache_class(env, "java/util/ArrayList", &g_ts_classes.ArrayList) ||
        !cache_class(env, "java/lang/String", &g_ts_classes.String) ||
        !cache_class(env, TS_PKG "TSPoint", &g_ts_classes.TSPoint) ||
        !cache_class(env, TS_PKG "TSRange", &g_ts_classes.TSRange) ||
        !cache_class(env, TS_PKG "TSInputEdit", &g_ts_classes.TSInputEdit) ||
        !cache_class(env, TS_PKG "TSNode", &g_ts_classes.TSNode) ||
        !cache_class(env, TS_PKG "TSTree", &g_ts_classes.TSTree) ||
        !cache_class(env, TS_PKG "TSLanguage", &g_ts_classes.TSLanguage) ||
        !cache_class(env, TS_PKG "TSMetadata", &g_ts_classes.TSMetadata) ||
        !cache_class(env, TS_PKG "TSQueryCapture", &g_ts_classes.TSQueryCapture) ||
        !cache_class(env, TS_PKG "TSQueryMatch", &g_ts_classes.TSQueryMatch) ||
        !cache_class(env, TS_PKG "TSQueryError$Syntax", &g_ts_classes.TSQueryErrorSyntax) ||
        !cache_class(env, TS_PKG "TSQueryError$NodeType", &g_ts_classes.TSQueryErrorNodeType) ||
        !cache_class(env, TS_PKG "TSQueryError$Field", &g_ts_classes.TSQueryErrorField) ||
        !cache_class(env, TS_PKG "TSQueryError$Capture", &g_ts_classes.TSQueryErrorCapture) ||
        !cache_class(env, TS_PKG "TSQueryError$Structure", &g_ts_classes.TSQueryErrorStructure) ||
        !cache_class(env, TS_PKG "TSQueryError$Language", &g_ts_classes.TSQueryErrorLanguage) ||
        !cache_class(env, TS_PKG "TSLogCallback", &g_ts_classes.TSLogCallback) ||
        !cache_class(env, TS_PKG "TSReadCallback", &g_ts_classes.TSReadCallback) ||
        !cache_class(env, TS_PKG "TSParseProgressCallback", &g_ts_classes.TSParseProgressCallback) ||
        !cache_class(env, TS_PKG "TSQueryProgressCallback", &g_ts_classes.TSQueryProgressCallback)) {
        return JNI_ERR;
    }

    jclass native_cls = (*env)->FindClass(env, TS_PKG "TreeSitterNative");
    if (!native_cls) return JNI_ERR;
    bool ok = register_natives(env, native_cls, g_ts_native_methods,
                               (jint)(sizeof(g_ts_native_methods) / sizeof(JNINativeMethod)));
    (*env)->DeleteLocalRef(env, native_cls);
    if (!ok) return JNI_ERR;

    jclass parser_cls = (*env)->FindClass(env, TS_PKG "TSParser");
    jclass tree_cursor_cls = (*env)->FindClass(env, TS_PKG "TSTreeCursor");
    jclass query_cls = (*env)->FindClass(env, TS_PKG "TSQuery");
    jclass query_cursor_cls = (*env)->FindClass(env, TS_PKG "TSQueryCursor");
    jclass lookahead_cls = (*env)->FindClass(env, TS_PKG "TSLookaheadIterator");
    if (!parser_cls || !tree_cursor_cls || !query_cls || !query_cursor_cls || !lookahead_cls) {
        return JNI_ERR;
    }

    ok = register_natives(env, g_ts_classes.TSLanguage, g_ts_language_methods, g_ts_language_method_count) &&
         register_natives(env, parser_cls, g_ts_parser_methods, g_ts_parser_method_count) &&
         register_natives(env, g_ts_classes.TSTree, g_ts_tree_methods, g_ts_tree_method_count) &&
         register_natives(env, g_ts_classes.TSNode, g_ts_node_methods, g_ts_node_method_count) &&
         register_natives(env, tree_cursor_cls, g_ts_tree_cursor_methods, g_ts_tree_cursor_method_count) &&
         register_natives(env, query_cls, g_ts_query_methods, g_ts_query_method_count) &&
         register_natives(env, query_cursor_cls, g_ts_query_cursor_methods, g_ts_query_cursor_method_count) &&
         register_natives(env, lookahead_cls, g_ts_lookahead_methods, g_ts_lookahead_method_count);

    (*env)->DeleteLocalRef(env, parser_cls);
    (*env)->DeleteLocalRef(env, tree_cursor_cls);
    (*env)->DeleteLocalRef(env, query_cls);
    (*env)->DeleteLocalRef(env, query_cursor_cls);
    (*env)->DeleteLocalRef(env, lookahead_cls);
    if (!ok) return JNI_ERR;

    g_ts_fields.TSPoint_row = (*env)->GetFieldID(env, g_ts_classes.TSPoint, "row", "I");
    g_ts_fields.TSPoint_column = (*env)->GetFieldID(env, g_ts_classes.TSPoint, "column", "I");
    g_ts_fields.TSRange_startPoint = (*env)->GetFieldID(env, g_ts_classes.TSRange, "startPoint", "L" TS_PKG "TSPoint;");
    g_ts_fields.TSRange_endPoint = (*env)->GetFieldID(env, g_ts_classes.TSRange, "endPoint", "L" TS_PKG "TSPoint;");
    g_ts_fields.TSRange_startByte = (*env)->GetFieldID(env, g_ts_classes.TSRange, "startByte", "I");
    g_ts_fields.TSRange_endByte = (*env)->GetFieldID(env, g_ts_classes.TSRange, "endByte", "I");
    g_ts_fields.TSInputEdit_startByte = (*env)->GetFieldID(env, g_ts_classes.TSInputEdit, "startByte", "I");
    g_ts_fields.TSInputEdit_oldEndByte = (*env)->GetFieldID(env, g_ts_classes.TSInputEdit, "oldEndByte", "I");
    g_ts_fields.TSInputEdit_newEndByte = (*env)->GetFieldID(env, g_ts_classes.TSInputEdit, "newEndByte", "I");
    g_ts_fields.TSInputEdit_startPoint = (*env)->GetFieldID(env, g_ts_classes.TSInputEdit, "startPoint", "L" TS_PKG "TSPoint;");
    g_ts_fields.TSInputEdit_oldEndPoint = (*env)->GetFieldID(env, g_ts_classes.TSInputEdit, "oldEndPoint", "L" TS_PKG "TSPoint;");
    g_ts_fields.TSInputEdit_newEndPoint = (*env)->GetFieldID(env, g_ts_classes.TSInputEdit, "newEndPoint", "L" TS_PKG "TSPoint;");
    g_ts_fields.TSNode_id = (*env)->GetFieldID(env, g_ts_classes.TSNode, "id", "J");
    g_ts_fields.TSNode_ctx0 = (*env)->GetFieldID(env, g_ts_classes.TSNode, "ctx0", "I");
    g_ts_fields.TSNode_ctx1 = (*env)->GetFieldID(env, g_ts_classes.TSNode, "ctx1", "I");
    g_ts_fields.TSNode_ctx2 = (*env)->GetFieldID(env, g_ts_classes.TSNode, "ctx2", "I");
    g_ts_fields.TSNode_ctx3 = (*env)->GetFieldID(env, g_ts_classes.TSNode, "ctx3", "I");
    g_ts_fields.TSNode_tree = (*env)->GetFieldID(env, g_ts_classes.TSNode, "tree", "L" TS_PKG "TSTree;");
    g_ts_fields.TSTree_nativePtr = (*env)->GetFieldID(env, g_ts_classes.TSTree, "nativePtr", "J");
    g_ts_fields.TSLanguage_nativePtr = (*env)->GetFieldID(env, g_ts_classes.TSLanguage, "nativePtr", "J");

    g_ts_methods.ArrayList_init = (*env)->GetMethodID(env, g_ts_classes.ArrayList, "<init>", "(I)V");
    g_ts_methods.ArrayList_add = (*env)->GetMethodID(env, g_ts_classes.ArrayList, "add", "(Ljava/lang/Object;)Z");
    g_ts_methods.TSPoint_init = (*env)->GetMethodID(env, g_ts_classes.TSPoint, "<init>", "(II)V");
    g_ts_methods.TSRange_init = (*env)->GetMethodID(env, g_ts_classes.TSRange, "<init>", "(L" TS_PKG "TSPoint;L" TS_PKG "TSPoint;II)V");
    g_ts_methods.TSNode_init = (*env)->GetMethodID(env, g_ts_classes.TSNode, "<init>", "(JIIIIL" TS_PKG "TSTree;)V");
    g_ts_methods.TSLanguage_fromNative = (*env)->GetStaticMethodID(env, g_ts_classes.TSLanguage, "fromNative", "(J)L" TS_PKG "TSLanguage;");
    g_ts_methods.TSMetadata_init = (*env)->GetMethodID(env, g_ts_classes.TSMetadata, "<init>", "(III)V");
    g_ts_methods.TSQueryCapture_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryCapture, "<init>", "(IL" TS_PKG "TSNode;)V");
    g_ts_methods.TSQueryMatch_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryMatch, "<init>", "(II[L" TS_PKG "TSQueryCapture;)V");
    g_ts_methods.TSQueryErrorSyntax_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryErrorSyntax, "<init>", "(I)V");
    g_ts_methods.TSQueryErrorNodeType_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryErrorNodeType, "<init>", "(ILjava/lang/String;)V");
    g_ts_methods.TSQueryErrorField_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryErrorField, "<init>", "(ILjava/lang/String;)V");
    g_ts_methods.TSQueryErrorCapture_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryErrorCapture, "<init>", "(ILjava/lang/String;)V");
    g_ts_methods.TSQueryErrorStructure_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryErrorStructure, "<init>", "(I)V");
    g_ts_methods.TSQueryErrorLanguage_init = (*env)->GetMethodID(env, g_ts_classes.TSQueryErrorLanguage, "<init>", "(I)V");
    g_ts_methods.TSLogCallback_onLog = (*env)->GetMethodID(env, g_ts_classes.TSLogCallback, "onLog", "(ILjava/lang/String;)V");
    g_ts_methods.TSReadCallback_read = (*env)->GetMethodID(env, g_ts_classes.TSReadCallback, "read", "(III)[B");
    g_ts_methods.TSParseProgressCallback_onProgress = (*env)->GetMethodID(env, g_ts_classes.TSParseProgressCallback, "onProgress", "(IZ)Z");
    g_ts_methods.TSQueryProgressCallback_onProgress = (*env)->GetMethodID(env, g_ts_classes.TSQueryProgressCallback, "onProgress", "(I)Z");

    ts_set_allocator(malloc, calloc, realloc, free);

    if ((*env)->ExceptionCheck(env)) {
        return JNI_ERR;
    }

    return JNI_VERSION_1_6;
}

JNIEXPORT void JNI_OnUnload(JavaVM *vm, void *reserved) {
    (void)reserved;
    JNIEnv *env = NULL;
    if ((*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) {
        return;
    }
    (*env)->DeleteGlobalRef(env, g_ts_classes.IllegalArgumentException);
    (*env)->DeleteGlobalRef(env, g_ts_classes.IllegalStateException);
    (*env)->DeleteGlobalRef(env, g_ts_classes.IndexOutOfBoundsException);
    (*env)->DeleteGlobalRef(env, g_ts_classes.OutOfMemoryError);
    (*env)->DeleteGlobalRef(env, g_ts_classes.ArrayList);
    (*env)->DeleteGlobalRef(env, g_ts_classes.String);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSPoint);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSRange);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSInputEdit);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSNode);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSTree);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSLanguage);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSMetadata);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryCapture);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryMatch);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryErrorSyntax);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryErrorNodeType);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryErrorField);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryErrorCapture);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryErrorStructure);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryErrorLanguage);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSLogCallback);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSReadCallback);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSParseProgressCallback);
    (*env)->DeleteGlobalRef(env, g_ts_classes.TSQueryProgressCallback);
}
