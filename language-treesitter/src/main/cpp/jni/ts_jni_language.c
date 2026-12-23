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

static jlong lang_copy(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jlong)(uintptr_t)ts_language_copy((const TSLanguage *)(uintptr_t)ptr);
}

static void lang_delete(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    ts_language_delete((const TSLanguage *)(uintptr_t)ptr);
}

static jint lang_abi_version(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_language_abi_version((const TSLanguage *)(uintptr_t)ptr);
}

static jint lang_symbol_count(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_language_symbol_count((const TSLanguage *)(uintptr_t)ptr);
}

static jint lang_state_count(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_language_state_count((const TSLanguage *)(uintptr_t)ptr);
}

static jint lang_field_count(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_language_field_count((const TSLanguage *)(uintptr_t)ptr);
}

static jstring lang_name(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    return ts_new_jstring(env, ts_language_name((const TSLanguage *)(uintptr_t)ptr));
}

static jobject lang_metadata(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    const TSLanguageMetadata *meta = ts_language_metadata((const TSLanguage *)(uintptr_t)ptr);
    if (!meta) return NULL;
    return (*env)->NewObject(env, g_ts_classes.TSMetadata, g_ts_methods.TSMetadata_init,
                             (jint)meta->major_version, (jint)meta->minor_version,
                             (jint)meta->patch_version);
}

static jintArray lang_supertypes(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)clazz;
    uint32_t len = 0;
    const TSSymbol *syms = ts_language_supertypes((const TSLanguage *)(uintptr_t)ptr, &len);
    jintArray arr = (*env)->NewIntArray(env, (jsize)len);
    if (!arr || len == 0 || !syms) return arr;
    jint *buf = (jint *)malloc(sizeof(jint) * len);
    if (!buf) return arr;
    for (uint32_t i = 0; i < len; ++i) buf[i] = (jint)syms[i];
    (*env)->SetIntArrayRegion(env, arr, 0, (jsize)len, buf);
    free(buf);
    return arr;
}

static jintArray lang_subtypes(JNIEnv *env, jclass clazz, jlong ptr, jint supertype) {
    (void)clazz;
    uint32_t len = 0;
    const TSSymbol *syms = ts_language_subtypes((const TSLanguage *)(uintptr_t)ptr, (TSSymbol)supertype, &len);
    jintArray arr = (*env)->NewIntArray(env, (jsize)len);
    if (!arr || len == 0 || !syms) return arr;
    jint *buf = (jint *)malloc(sizeof(jint) * len);
    if (!buf) return arr;
    for (uint32_t i = 0; i < len; ++i) buf[i] = (jint)syms[i];
    (*env)->SetIntArrayRegion(env, arr, 0, (jsize)len, buf);
    free(buf);
    return arr;
}

static jstring lang_symbol_name(JNIEnv *env, jclass clazz, jlong ptr, jint symbol) {
    (void)clazz;
    return ts_new_jstring(env, ts_language_symbol_name((const TSLanguage *)(uintptr_t)ptr, (TSSymbol)symbol));
}

static jint lang_symbol_for_name(JNIEnv *env, jclass clazz, jlong ptr, jstring name, jboolean is_named) {
    (void)clazz;
    const char *chars = (*env)->GetStringUTFChars(env, name, NULL);
    uint32_t len = (uint32_t)(*env)->GetStringUTFLength(env, name);
    TSSymbol sym = ts_language_symbol_for_name((const TSLanguage *)(uintptr_t)ptr, chars, len, (bool)is_named);
    (*env)->ReleaseStringUTFChars(env, name, chars);
    return (jint)sym;
}

static jint lang_symbol_type(JNIEnv *env, jclass clazz, jlong ptr, jint symbol) {
    (void)env; (void)clazz;
    return (jint)ts_language_symbol_type((const TSLanguage *)(uintptr_t)ptr, (TSSymbol)symbol);
}

static jstring lang_field_name_for_id(JNIEnv *env, jclass clazz, jlong ptr, jint id) {
    (void)clazz;
    return ts_new_jstring(env, ts_language_field_name_for_id((const TSLanguage *)(uintptr_t)ptr, (TSFieldId)id));
}

static jint lang_field_id_for_name(JNIEnv *env, jclass clazz, jlong ptr, jstring name) {
    (void)clazz;
    const char *chars = (*env)->GetStringUTFChars(env, name, NULL);
    uint32_t len = (uint32_t)(*env)->GetStringUTFLength(env, name);
    TSFieldId fid = ts_language_field_id_for_name((const TSLanguage *)(uintptr_t)ptr, chars, len);
    (*env)->ReleaseStringUTFChars(env, name, chars);
    return (jint)fid;
}

static jint lang_next_state(JNIEnv *env, jclass clazz, jlong ptr, jint state, jint symbol) {
    (void)env; (void)clazz;
    return (jint)ts_language_next_state((const TSLanguage *)(uintptr_t)ptr, (TSStateId)state, (TSSymbol)symbol);
}

static jboolean lang_is_parseable(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_language_is_parseable((const TSLanguage *)(uintptr_t)ptr);
}

static jboolean lang_is_wasm(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jboolean)ts_language_is_wasm((const TSLanguage *)(uintptr_t)ptr);
}

const JNINativeMethod g_ts_language_methods[] = {
    {"nativeCopy", "(J)J", (void *)&lang_copy},
    {"nativeDelete", "(J)V", (void *)&lang_delete},
    {"nativeAbiVersion", "(J)I", (void *)&lang_abi_version},
    {"nativeSymbolCount", "(J)I", (void *)&lang_symbol_count},
    {"nativeStateCount", "(J)I", (void *)&lang_state_count},
    {"nativeFieldCount", "(J)I", (void *)&lang_field_count},
    {"nativeName", "(J)Ljava/lang/String;", (void *)&lang_name},
    {"nativeMetadata", "(J)L" TS_PKG "TSMetadata;", (void *)&lang_metadata},
    {"nativeSupertypes", "(J)[I", (void *)&lang_supertypes},
    {"nativeSubtypes", "(JI)[I", (void *)&lang_subtypes},
    {"nativeSymbolName", "(JI)Ljava/lang/String;", (void *)&lang_symbol_name},
    {"nativeSymbolForName", "(JLjava/lang/String;Z)I", (void *)&lang_symbol_for_name},
    {"nativeSymbolType", "(JI)I", (void *)&lang_symbol_type},
    {"nativeFieldNameForId", "(JI)Ljava/lang/String;", (void *)&lang_field_name_for_id},
    {"nativeFieldIdForName", "(JLjava/lang/String;)I", (void *)&lang_field_id_for_name},
    {"nativeNextState", "(JII)I", (void *)&lang_next_state},
    {"nativeIsParseable", "(J)Z", (void *)&lang_is_parseable},
    {"nativeIsWasm", "(J)Z", (void *)&lang_is_wasm},
};

const jint g_ts_language_method_count =
    (jint)(sizeof(g_ts_language_methods) / sizeof(JNINativeMethod));
