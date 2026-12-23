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

#define UNMARSHAL_THIS(env, obj) ts_unmarshal_node((env), (obj))

static jint node_symbol(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_symbol(UNMARSHAL_THIS(env, thiz));
}

static jint node_grammar_symbol(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_grammar_symbol(UNMARSHAL_THIS(env, thiz));
}

static jstring node_type(JNIEnv *env, jobject thiz) {
    return ts_new_jstring(env, ts_node_type(UNMARSHAL_THIS(env, thiz)));
}

static jstring node_grammar_type(JNIEnv *env, jobject thiz) {
    return ts_new_jstring(env, ts_node_grammar_type(UNMARSHAL_THIS(env, thiz)));
}

static jobject node_language(JNIEnv *env, jobject thiz) {
    return ts_wrap_language(env, ts_node_language(UNMARSHAL_THIS(env, thiz)));
}

static jboolean node_is_null(JNIEnv *env, jobject thiz) {
    return (jboolean)ts_node_is_null(UNMARSHAL_THIS(env, thiz));
}

static jboolean node_is_named(JNIEnv *env, jobject thiz) {
    return (jboolean)ts_node_is_named(UNMARSHAL_THIS(env, thiz));
}

static jboolean node_is_extra(JNIEnv *env, jobject thiz) {
    return (jboolean)ts_node_is_extra(UNMARSHAL_THIS(env, thiz));
}

static jboolean node_is_error(JNIEnv *env, jobject thiz) {
    return (jboolean)ts_node_is_error(UNMARSHAL_THIS(env, thiz));
}

static jboolean node_is_missing(JNIEnv *env, jobject thiz) {
    return (jboolean)ts_node_is_missing(UNMARSHAL_THIS(env, thiz));
}

static jboolean node_has_error(JNIEnv *env, jobject thiz) {
    return (jboolean)ts_node_has_error(UNMARSHAL_THIS(env, thiz));
}

static jboolean node_has_changes(JNIEnv *env, jobject thiz) {
    return (jboolean)ts_node_has_changes(UNMARSHAL_THIS(env, thiz));
}

static jint node_parse_state(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_parse_state(UNMARSHAL_THIS(env, thiz));
}

static jint node_next_parse_state(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_next_parse_state(UNMARSHAL_THIS(env, thiz));
}

static jint node_start_byte(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_start_byte(UNMARSHAL_THIS(env, thiz));
}

static jint node_end_byte(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_end_byte(UNMARSHAL_THIS(env, thiz));
}

static jobject node_start_point(JNIEnv *env, jobject thiz) {
    return ts_marshal_point(env, ts_node_start_point(UNMARSHAL_THIS(env, thiz)));
}

static jobject node_end_point(JNIEnv *env, jobject thiz) {
    return ts_marshal_point(env, ts_node_end_point(UNMARSHAL_THIS(env, thiz)));
}

static jint node_child_count(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_child_count(UNMARSHAL_THIS(env, thiz));
}

static jint node_named_child_count(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_named_child_count(UNMARSHAL_THIS(env, thiz));
}

static jint node_descendant_count(JNIEnv *env, jobject thiz) {
    return (jint)ts_node_descendant_count(UNMARSHAL_THIS(env, thiz));
}

static jobject wrap_rel_node(JNIEnv *env, jobject thiz, TSNode res) {
    if (ts_node_is_null(res)) return NULL;
    jobject tree = (*env)->GetObjectField(env, thiz, g_ts_fields.TSNode_tree);
    jobject out = ts_marshal_node(env, res, tree);
    if (tree) (*env)->DeleteLocalRef(env, tree);
    return out;
}

static jobject node_parent(JNIEnv *env, jobject thiz) {
    return wrap_rel_node(env, thiz, ts_node_parent(UNMARSHAL_THIS(env, thiz)));
}

static jobject node_next_sibling(JNIEnv *env, jobject thiz) {
    return wrap_rel_node(env, thiz, ts_node_next_sibling(UNMARSHAL_THIS(env, thiz)));
}

static jobject node_prev_sibling(JNIEnv *env, jobject thiz) {
    return wrap_rel_node(env, thiz, ts_node_prev_sibling(UNMARSHAL_THIS(env, thiz)));
}

static jobject node_next_named_sibling(JNIEnv *env, jobject thiz) {
    return wrap_rel_node(env, thiz, ts_node_next_named_sibling(UNMARSHAL_THIS(env, thiz)));
}

static jobject node_prev_named_sibling(JNIEnv *env, jobject thiz) {
    return wrap_rel_node(env, thiz, ts_node_prev_named_sibling(UNMARSHAL_THIS(env, thiz)));
}

static jobject node_child(JNIEnv *env, jobject thiz, jint index) {
    TSNode self = UNMARSHAL_THIS(env, thiz);
    if (index < 0 || (uint32_t)index >= ts_node_child_count(self)) {
        char buf[64];
        snprintf(buf, sizeof(buf), "Child index %d out of bounds", index);
        TS_THROW(env, IndexOutOfBoundsException, buf);
        return NULL;
    }
    return wrap_rel_node(env, thiz, ts_node_child(self, (uint32_t)index));
}

static jobject node_named_child(JNIEnv *env, jobject thiz, jint index) {
    TSNode self = UNMARSHAL_THIS(env, thiz);
    if (index < 0 || (uint32_t)index >= ts_node_named_child_count(self)) {
        char buf[64];
        snprintf(buf, sizeof(buf), "Named child index %d out of bounds", index);
        TS_THROW(env, IndexOutOfBoundsException, buf);
        return NULL;
    }
    return wrap_rel_node(env, thiz, ts_node_named_child(self, (uint32_t)index));
}

static jobject node_children(JNIEnv *env, jobject thiz) {
    TSNode self = UNMARSHAL_THIS(env, thiz);
    uint32_t count = ts_node_child_count(self);
    jobject list = (*env)->NewObject(env, g_ts_classes.ArrayList, g_ts_methods.ArrayList_init, (jint)count);
    if (count == 0 || !list) return list;
    jobject tree = (*env)->GetObjectField(env, thiz, g_ts_fields.TSNode_tree);
    TSTreeCursor cursor = ts_tree_cursor_new(self);
    bool ok = ts_tree_cursor_goto_first_child(&cursor);
    while (ok) {
        jobject child = ts_marshal_node(env, ts_tree_cursor_current_node(&cursor), tree);
        if (child) {
            (*env)->CallBooleanMethod(env, list, g_ts_methods.ArrayList_add, child);
            (*env)->DeleteLocalRef(env, child);
        }
        ok = ts_tree_cursor_goto_next_sibling(&cursor);
    }
    ts_tree_cursor_delete(&cursor);
    if (tree) (*env)->DeleteLocalRef(env, tree);
    return list;
}

static jobject node_first_child_for_byte(JNIEnv *env, jobject thiz, jint byte) {
    return wrap_rel_node(env, thiz, ts_node_first_child_for_byte(UNMARSHAL_THIS(env, thiz), (uint32_t)byte));
}

static jobject node_first_named_child_for_byte(JNIEnv *env, jobject thiz, jint byte) {
    return wrap_rel_node(env, thiz, ts_node_first_named_child_for_byte(UNMARSHAL_THIS(env, thiz), (uint32_t)byte));
}

static jobject node_child_by_field_id(JNIEnv *env, jobject thiz, jint id) {
    return wrap_rel_node(env, thiz, ts_node_child_by_field_id(UNMARSHAL_THIS(env, thiz), (TSFieldId)id));
}

static jobject node_child_by_field_name(JNIEnv *env, jobject thiz, jstring name) {
    TSNode self = UNMARSHAL_THIS(env, thiz);
    const char *chars = (*env)->GetStringUTFChars(env, name, NULL);
    uint32_t len = (uint32_t)(*env)->GetStringUTFLength(env, name);
    TSNode res = ts_node_child_by_field_name(self, chars, len);
    (*env)->ReleaseStringUTFChars(env, name, chars);
    return wrap_rel_node(env, thiz, res);
}

static jobject node_children_by_field_id(JNIEnv *env, jobject thiz, jint id) {
    jobject list = (*env)->NewObject(env, g_ts_classes.ArrayList, g_ts_methods.ArrayList_init, 0);
    if (id == 0 || !list) return list;
    TSNode self = UNMARSHAL_THIS(env, thiz);
    jobject tree = (*env)->GetObjectField(env, thiz, g_ts_fields.TSNode_tree);
    TSTreeCursor cursor = ts_tree_cursor_new(self);
    bool ok = ts_tree_cursor_goto_first_child(&cursor);
    while (ok) {
        if (ts_tree_cursor_current_field_id(&cursor) == (TSFieldId)id) {
            jobject child = ts_marshal_node(env, ts_tree_cursor_current_node(&cursor), tree);
            if (child) {
                (*env)->CallBooleanMethod(env, list, g_ts_methods.ArrayList_add, child);
                (*env)->DeleteLocalRef(env, child);
            }
        }
        ok = ts_tree_cursor_goto_next_sibling(&cursor);
    }
    ts_tree_cursor_delete(&cursor);
    if (tree) (*env)->DeleteLocalRef(env, tree);
    return list;
}

static jstring node_field_name_for_child(JNIEnv *env, jobject thiz, jint index) {
    TSNode self = UNMARSHAL_THIS(env, thiz);
    if (index < 0 || (uint32_t)index >= ts_node_child_count(self)) {
        char buf[64];
        snprintf(buf, sizeof(buf), "Child index %d out of bounds", index);
        TS_THROW(env, IndexOutOfBoundsException, buf);
        return NULL;
    }
    return ts_new_jstring(env, ts_node_field_name_for_child(self, (uint32_t)index));
}

static jstring node_field_name_for_named_child(JNIEnv *env, jobject thiz, jint index) {
    TSNode self = UNMARSHAL_THIS(env, thiz);
    if (index < 0 || (uint32_t)index >= ts_node_named_child_count(self)) {
        char buf[64];
        snprintf(buf, sizeof(buf), "Named child index %d out of bounds", index);
        TS_THROW(env, IndexOutOfBoundsException, buf);
        return NULL;
    }
    return ts_new_jstring(env, ts_node_field_name_for_named_child(self, (uint32_t)index));
}

static jobject node_child_with_descendant(JNIEnv *env, jobject thiz, jobject other) {
    return wrap_rel_node(env, thiz, ts_node_child_with_descendant(
        UNMARSHAL_THIS(env, thiz), UNMARSHAL_THIS(env, other)
    ));
}

static jobject node_descendant_bytes(JNIEnv *env, jobject thiz, jint start, jint end) {
    return wrap_rel_node(env, thiz, ts_node_descendant_for_byte_range(
        UNMARSHAL_THIS(env, thiz), (uint32_t)start, (uint32_t)end
    ));
}

static jobject node_descendant_points(JNIEnv *env, jobject thiz, jint sr, jint sc, jint er, jint ec) {
    TSPoint s = {(uint32_t)sr, (uint32_t)sc};
    TSPoint e = {(uint32_t)er, (uint32_t)ec};
    return wrap_rel_node(env, thiz, ts_node_descendant_for_point_range(UNMARSHAL_THIS(env, thiz), s, e));
}

static jobject node_named_descendant_bytes(JNIEnv *env, jobject thiz, jint start, jint end) {
    return wrap_rel_node(env, thiz, ts_node_named_descendant_for_byte_range(
        UNMARSHAL_THIS(env, thiz), (uint32_t)start, (uint32_t)end
    ));
}

static jobject node_named_descendant_points(JNIEnv *env, jobject thiz, jint sr, jint sc, jint er, jint ec) {
    TSPoint s = {(uint32_t)sr, (uint32_t)sc};
    TSPoint e = {(uint32_t)er, (uint32_t)ec};
    return wrap_rel_node(env, thiz, ts_node_named_descendant_for_point_range(UNMARSHAL_THIS(env, thiz), s, e));
}

static void node_edit(JNIEnv *env, jobject thiz, jobject edit_obj) {
    TSNode self = UNMARSHAL_THIS(env, thiz);
    TSInputEdit edit = ts_unmarshal_edit(env, edit_obj);
    ts_node_edit(&self, &edit);
    (*env)->SetIntField(env, thiz, g_ts_fields.TSNode_ctx0, (jint)self.context[0]);
    (*env)->SetIntField(env, thiz, g_ts_fields.TSNode_ctx1, (jint)self.context[1]);
    (*env)->SetIntField(env, thiz, g_ts_fields.TSNode_ctx2, (jint)self.context[2]);
    (*env)->SetIntField(env, thiz, g_ts_fields.TSNode_ctx3, (jint)self.context[3]);
}

static jstring node_sexp(JNIEnv *env, jobject thiz) {
    char *s = ts_node_string(UNMARSHAL_THIS(env, thiz));
    jstring res = ts_new_jstring(env, s);
    free(s);
    return res;
}

static jboolean node_eq(JNIEnv *env, jobject thiz, jobject other) {
    return (jboolean)ts_node_eq(UNMARSHAL_THIS(env, thiz), UNMARSHAL_THIS(env, other));
}

const JNINativeMethod g_ts_node_methods[] = {
    {"nativeSymbol", "()I", (void *)&node_symbol},
    {"nativeGrammarSymbol", "()I", (void *)&node_grammar_symbol},
    {"nativeType", "()Ljava/lang/String;", (void *)&node_type},
    {"nativeGrammarType", "()Ljava/lang/String;", (void *)&node_grammar_type},
    {"nativeLanguage", "()L" TS_PKG "TSLanguage;", (void *)&node_language},
    {"nativeIsNull", "()Z", (void *)&node_is_null},
    {"nativeIsNamed", "()Z", (void *)&node_is_named},
    {"nativeIsExtra", "()Z", (void *)&node_is_extra},
    {"nativeIsError", "()Z", (void *)&node_is_error},
    {"nativeIsMissing", "()Z", (void *)&node_is_missing},
    {"nativeHasError", "()Z", (void *)&node_has_error},
    {"nativeHasChanges", "()Z", (void *)&node_has_changes},
    {"nativeParseState", "()I", (void *)&node_parse_state},
    {"nativeNextParseState", "()I", (void *)&node_next_parse_state},
    {"nativeStartByte", "()I", (void *)&node_start_byte},
    {"nativeEndByte", "()I", (void *)&node_end_byte},
    {"nativeStartPoint", "()L" TS_PKG "TSPoint;", (void *)&node_start_point},
    {"nativeEndPoint", "()L" TS_PKG "TSPoint;", (void *)&node_end_point},
    {"nativeChildCount", "()I", (void *)&node_child_count},
    {"nativeNamedChildCount", "()I", (void *)&node_named_child_count},
    {"nativeDescendantCount", "()I", (void *)&node_descendant_count},
    {"nativeParent", "()L" TS_PKG "TSNode;", (void *)&node_parent},
    {"nativeNextSibling", "()L" TS_PKG "TSNode;", (void *)&node_next_sibling},
    {"nativePrevSibling", "()L" TS_PKG "TSNode;", (void *)&node_prev_sibling},
    {"nativeNextNamedSibling", "()L" TS_PKG "TSNode;", (void *)&node_next_named_sibling},
    {"nativePrevNamedSibling", "()L" TS_PKG "TSNode;", (void *)&node_prev_named_sibling},
    {"nativeChild", "(I)L" TS_PKG "TSNode;", (void *)&node_child},
    {"nativeNamedChild", "(I)L" TS_PKG "TSNode;", (void *)&node_named_child},
    {"nativeChildren", "()Ljava/util/List;", (void *)&node_children},
    {"nativeFirstChildForByte", "(I)L" TS_PKG "TSNode;", (void *)&node_first_child_for_byte},
    {"nativeFirstNamedChildForByte", "(I)L" TS_PKG "TSNode;", (void *)&node_first_named_child_for_byte},
    {"nativeChildByFieldId", "(I)L" TS_PKG "TSNode;", (void *)&node_child_by_field_id},
    {"nativeChildByFieldName", "(Ljava/lang/String;)L" TS_PKG "TSNode;", (void *)&node_child_by_field_name},
    {"nativeChildrenByFieldId", "(I)Ljava/util/List;", (void *)&node_children_by_field_id},
    {"nativeFieldNameForChild", "(I)Ljava/lang/String;", (void *)&node_field_name_for_child},
    {"nativeFieldNameForNamedChild", "(I)Ljava/lang/String;", (void *)&node_field_name_for_named_child},
    {"nativeChildWithDescendant", "(L" TS_PKG "TSNode;)L" TS_PKG "TSNode;", (void *)&node_child_with_descendant},
    {"nativeDescendantForByteRange", "(II)L" TS_PKG "TSNode;", (void *)&node_descendant_bytes},
    {"nativeDescendantForPointRange", "(IIII)L" TS_PKG "TSNode;", (void *)&node_descendant_points},
    {"nativeNamedDescendantForByteRange", "(II)L" TS_PKG "TSNode;", (void *)&node_named_descendant_bytes},
    {"nativeNamedDescendantForPointRange", "(IIII)L" TS_PKG "TSNode;", (void *)&node_named_descendant_points},
    {"nativeEdit", "(L" TS_PKG "TSInputEdit;)V", (void *)&node_edit},
    {"nativeSexp", "()Ljava/lang/String;", (void *)&node_sexp},
    {"nativeEquals", "(L" TS_PKG "TSNode;)Z", (void *)&node_eq},
};

const jint g_ts_node_method_count =
    (jint)(sizeof(g_ts_node_methods) / sizeof(JNINativeMethod));
