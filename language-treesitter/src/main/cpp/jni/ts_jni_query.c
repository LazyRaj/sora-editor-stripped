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

static bool is_ident_char(char ch) {
    return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') ||
           (ch >= '0' && ch <= '9') || ch == '_';
}

static bool is_capture_char(char ch) {
    return is_ident_char(ch) || ch == '-' || ch == '?' || ch == '.' || ch == '!';
}

static jstring extract_token(JNIEnv *env, const char *src, uint32_t len, uint32_t offset, bool capture) {
    if (offset >= len) return (*env)->NewStringUTF(env, "");
    uint32_t end = offset;
    while (end < len && (capture ? is_capture_char(src[end]) : is_ident_char(src[end]))) {
        end++;
    }
    return ts_new_jstring_len(env, src + offset, end - offset);
}

static jlong query_new(JNIEnv *env, jclass clazz, jlong lang_ptr, jstring source) {
    (void)clazz;
    const char *src = (*env)->GetStringUTFChars(env, source, NULL);
    uint32_t len = (uint32_t)(*env)->GetStringUTFLength(env, source);
    uint32_t error_offset = 0;
    TSQueryError error_type = TSQueryErrorNone;
    TSQuery *q = ts_query_new((const TSLanguage *)(uintptr_t)lang_ptr, src, len,
                              &error_offset, &error_type);
    if (q) {
        (*env)->ReleaseStringUTFChars(env, source, src);
        return (jlong)(uintptr_t)q;
    }

    jobject ex = NULL;
    switch (error_type) {
        case TSQueryErrorSyntax:
            ex = (*env)->NewObject(env, g_ts_classes.TSQueryErrorSyntax,
                                   g_ts_methods.TSQueryErrorSyntax_init, (jint)error_offset);
            break;
        case TSQueryErrorNodeType: {
            jstring tok = extract_token(env, src, len, error_offset, false);
            ex = (*env)->NewObject(env, g_ts_classes.TSQueryErrorNodeType,
                                   g_ts_methods.TSQueryErrorNodeType_init, (jint)error_offset, tok);
            if (tok) (*env)->DeleteLocalRef(env, tok);
            break;
        }
        case TSQueryErrorField: {
            jstring tok = extract_token(env, src, len, error_offset, false);
            ex = (*env)->NewObject(env, g_ts_classes.TSQueryErrorField,
                                   g_ts_methods.TSQueryErrorField_init, (jint)error_offset, tok);
            if (tok) (*env)->DeleteLocalRef(env, tok);
            break;
        }
        case TSQueryErrorCapture: {
            jstring tok = extract_token(env, src, len, error_offset, true);
            ex = (*env)->NewObject(env, g_ts_classes.TSQueryErrorCapture,
                                   g_ts_methods.TSQueryErrorCapture_init, (jint)error_offset, tok);
            if (tok) (*env)->DeleteLocalRef(env, tok);
            break;
        }
        case TSQueryErrorStructure:
            ex = (*env)->NewObject(env, g_ts_classes.TSQueryErrorStructure,
                                   g_ts_methods.TSQueryErrorStructure_init, (jint)error_offset);
            break;
        case TSQueryErrorLanguage:
            ex = (*env)->NewObject(env, g_ts_classes.TSQueryErrorLanguage,
                                   g_ts_methods.TSQueryErrorLanguage_init, (jint)error_offset);
            break;
        default:
            break;
    }

    (*env)->ReleaseStringUTFChars(env, source, src);
    if (ex) {
        (*env)->Throw(env, (jthrowable)ex);
        (*env)->DeleteLocalRef(env, ex);
    }
    return 0;
}

static jlong query_copy(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jlong)(uintptr_t)ts_query_copy((const TSQuery *)(uintptr_t)ptr);
}

static void query_delete(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    ts_query_delete((TSQuery *)(uintptr_t)ptr);
}

static jint query_pattern_count(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_query_pattern_count((const TSQuery *)(uintptr_t)ptr);
}

static jint query_capture_count(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_query_capture_count((const TSQuery *)(uintptr_t)ptr);
}

static jint query_string_count(JNIEnv *env, jclass clazz, jlong ptr) {
    (void)env; (void)clazz;
    return (jint)ts_query_string_count((const TSQuery *)(uintptr_t)ptr);
}

static jint query_start_byte_for_pattern(JNIEnv *env, jclass clazz, jlong ptr, jint pattern_idx) {
    (void)env; (void)clazz;
    return (jint)ts_query_start_byte_for_pattern((const TSQuery *)(uintptr_t)ptr, (uint32_t)pattern_idx);
}

static jint query_end_byte_for_pattern(JNIEnv *env, jclass clazz, jlong ptr, jint pattern_idx) {
    (void)env; (void)clazz;
    return (jint)ts_query_end_byte_for_pattern((const TSQuery *)(uintptr_t)ptr, (uint32_t)pattern_idx);
}

static jintArray query_predicates_for_pattern(JNIEnv *env, jclass clazz, jlong ptr, jint pattern_idx) {
    (void)clazz;
    uint32_t count = 0;
    const TSQueryPredicateStep *steps = ts_query_predicates_for_pattern(
        (const TSQuery *)(uintptr_t)ptr, (uint32_t)pattern_idx, &count
    );
    jintArray arr = (*env)->NewIntArray(env, (jsize)(count * 2));
    if (!arr || count == 0 || !steps) return arr;
    jint *buf = (jint *)malloc(sizeof(jint) * count * 2);
    if (!buf) return arr;
    for (uint32_t i = 0; i < count; ++i) {
        buf[i * 2] = (jint)steps[i].type;
        buf[i * 2 + 1] = (jint)steps[i].value_id;
    }
    (*env)->SetIntArrayRegion(env, arr, 0, (jsize)(count * 2), buf);
    free(buf);
    return arr;
}

static jboolean query_is_pattern_rooted(JNIEnv *env, jclass clazz, jlong ptr, jint pattern_idx) {
    (void)env; (void)clazz;
    return (jboolean)ts_query_is_pattern_rooted((const TSQuery *)(uintptr_t)ptr, (uint32_t)pattern_idx);
}

static jboolean query_is_pattern_non_local(JNIEnv *env, jclass clazz, jlong ptr, jint pattern_idx) {
    (void)env; (void)clazz;
    return (jboolean)ts_query_is_pattern_non_local((const TSQuery *)(uintptr_t)ptr, (uint32_t)pattern_idx);
}

static jboolean query_is_pattern_guaranteed_at_step(JNIEnv *env, jclass clazz, jlong ptr, jint byte_offset) {
    (void)env; (void)clazz;
    return (jboolean)ts_query_is_pattern_guaranteed_at_step((const TSQuery *)(uintptr_t)ptr, (uint32_t)byte_offset);
}

static jstring query_capture_name_for_id(JNIEnv *env, jclass clazz, jlong ptr, jint id) {
    (void)clazz;
    uint32_t len = 0;
    const char *name = ts_query_capture_name_for_id((const TSQuery *)(uintptr_t)ptr, (uint32_t)id, &len);
    return ts_new_jstring_len(env, name, len);
}

static jint query_capture_quantifier_for_id(JNIEnv *env, jclass clazz, jlong ptr, jint pattern_idx, jint capture_idx) {
    (void)env; (void)clazz;
    return (jint)ts_query_capture_quantifier_for_id(
        (const TSQuery *)(uintptr_t)ptr, (uint32_t)pattern_idx, (uint32_t)capture_idx
    );
}

static jstring query_string_value_for_id(JNIEnv *env, jclass clazz, jlong ptr, jint id) {
    (void)clazz;
    uint32_t len = 0;
    const char *val = ts_query_string_value_for_id((const TSQuery *)(uintptr_t)ptr, (uint32_t)id, &len);
    return ts_new_jstring_len(env, val, len);
}

static void query_disable_capture(JNIEnv *env, jclass clazz, jlong ptr, jstring name) {
    (void)clazz;
    const char *chars = (*env)->GetStringUTFChars(env, name, NULL);
    uint32_t len = (uint32_t)(*env)->GetStringUTFLength(env, name);
    ts_query_disable_capture((TSQuery *)(uintptr_t)ptr, chars, len);
    (*env)->ReleaseStringUTFChars(env, name, chars);
}

static void query_disable_pattern(JNIEnv *env, jclass clazz, jlong ptr, jint pattern_idx) {
    (void)env; (void)clazz;
    ts_query_disable_pattern((TSQuery *)(uintptr_t)ptr, (uint32_t)pattern_idx);
}

const JNINativeMethod g_ts_query_methods[] = {
    {"nativeNew", "(JLjava/lang/String;)J", (void *)&query_new},
    {"nativeCopy", "(J)J", (void *)&query_copy},
    {"nativeDelete", "(J)V", (void *)&query_delete},
    {"nativePatternCount", "(J)I", (void *)&query_pattern_count},
    {"nativeCaptureCount", "(J)I", (void *)&query_capture_count},
    {"nativeStringCount", "(J)I", (void *)&query_string_count},
    {"nativeStartByteForPattern", "(JI)I", (void *)&query_start_byte_for_pattern},
    {"nativeEndByteForPattern", "(JI)I", (void *)&query_end_byte_for_pattern},
    {"nativePredicatesForPattern", "(JI)[I", (void *)&query_predicates_for_pattern},
    {"nativeIsPatternRooted", "(JI)Z", (void *)&query_is_pattern_rooted},
    {"nativeIsPatternNonLocal", "(JI)Z", (void *)&query_is_pattern_non_local},
    {"nativeIsPatternGuaranteedAtStep", "(JI)Z", (void *)&query_is_pattern_guaranteed_at_step},
    {"nativeCaptureNameForId", "(JI)Ljava/lang/String;", (void *)&query_capture_name_for_id},
    {"nativeCaptureQuantifierForId", "(JII)I", (void *)&query_capture_quantifier_for_id},
    {"nativeStringValueForId", "(JI)Ljava/lang/String;", (void *)&query_string_value_for_id},
    {"nativeDisableCapture", "(JLjava/lang/String;)V", (void *)&query_disable_capture},
    {"nativeDisablePattern", "(JI)V", (void *)&query_disable_pattern},
};

const jint g_ts_query_method_count =
    (jint)(sizeof(g_ts_query_methods) / sizeof(JNINativeMethod));
