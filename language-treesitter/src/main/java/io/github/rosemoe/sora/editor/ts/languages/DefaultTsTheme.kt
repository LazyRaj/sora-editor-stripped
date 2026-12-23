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

package io.github.rosemoe.sora.editor.ts.languages

import io.github.rosemoe.sora.editor.ts.TsThemeBuilder
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * Default [TsThemeBuilder] mapping standard tree-sitter highlight capture names
 * (used by Python, Rust, C, C++, etc.) onto [EditorColorScheme] colors.
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
fun TsThemeBuilder.applyDefaultTheme() {
    TextStyle.makeStyle(EditorColorScheme.KEYWORD, 0, true, false, false) applyTo arrayOf(
        "keyword",
        "keyword.control",
        "keyword.conditional",
        "keyword.repeat",
        "keyword.modifier",
        "keyword.function",
        "keyword.operator",
        "keyword.return",
        "keyword.import",
        "keyword.storage",
        "keyword.directive",
        "include",
        "repeat",
        "conditional",
        "exception",
        "storageclass",
        "type.qualifier",
        "charset",
        "import",
        "keyframes",
        "media",
        "supports",
        "text.title",
        "markup.heading"
    )

    TextStyle.makeStyle(EditorColorScheme.COMMENT, 0, false, true, false) applyTo arrayOf(
        "comment",
        "comment.documentation",
        "comment.line",
        "comment.block"
    )

    TextStyle.makeStyle(EditorColorScheme.LITERAL) applyTo arrayOf(
        "string",
        "string.special",
        "string.special.symbol",
        "string.escape",
        "string.regex",
        "character",
        "number",
        "float",
        "boolean",
        "escape",
        "text.literal",
        "text.uri",
        "markup.raw",
        "markup.link"
    )

    TextStyle.makeStyle(EditorColorScheme.FUNCTION_NAME) applyTo arrayOf(
        "function",
        "function.builtin",
        "function.call",
        "function.macro",
        "function.method",
        "method",
        "method.call",
        "constructor"
    )

    TextStyle.makeStyle(EditorColorScheme.IDENTIFIER_NAME) applyTo arrayOf(
        "type",
        "type.builtin",
        "type.definition",
        "attribute",
        "namespace",
        "module",
        "property",
        "label",
        "string.special.key",
        "text.reference"
    )

    TextStyle.makeStyle(EditorColorScheme.IDENTIFIER_VAR) applyTo arrayOf(
        "variable",
        "variable.builtin",
        "variable.parameter",
        "variable.member",
        "parameter",
        "field"
    )

    TextStyle.makeStyle(EditorColorScheme.OPERATOR) applyTo arrayOf(
        "operator",
        "punctuation",
        "punctuation.delimiter",
        "punctuation.bracket",
        "punctuation.special",
        "embedded"
    )

    TextStyle.makeStyle(EditorColorScheme.HTML_TAG) applyTo arrayOf(
        "tag"
    )

    TextStyle.makeStyle(EditorColorScheme.ANNOTATION) applyTo arrayOf(
        "constant",
        "constant.builtin",
        "constant.macro",
        "preproc",
        "define",
        "text.note",
        "text.warning"
    )
}
