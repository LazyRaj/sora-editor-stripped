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

package io.github.rosemoe.sora.editor.ts.binding

data class TSPoint(
    @JvmField val row: Int,
    @JvmField val column: Int
)

data class TSRange(
    @JvmField val startPoint: TSPoint,
    @JvmField val endPoint: TSPoint,
    @JvmField val startByte: Int,
    @JvmField val endByte: Int
) {
    fun edit(edit: TSInputEdit): TSRange = TreeSitterNative.editRange(this, edit)
}

data class TSInputEdit(
    @JvmField val startByte: Int,
    @JvmField val oldEndByte: Int,
    @JvmField val newEndByte: Int,
    @JvmField val startPoint: TSPoint,
    @JvmField val oldEndPoint: TSPoint,
    @JvmField val newEndPoint: TSPoint
)

data class TSMetadata(
    @JvmField val majorVersion: Int,
    @JvmField val minorVersion: Int,
    @JvmField val patchVersion: Int
)

enum class TSInputEncoding(val value: Int) {
    UTF8(0),
    UTF16LE(1),
    UTF16BE(2);

    companion object {
        val UTF16: TSInputEncoding = UTF16LE
    }
}

enum class TSSymbolType(val value: Int) {
    REGULAR(0),
    ANONYMOUS(1),
    SUPERTYPE(2),
    AUXILIARY(3);

    companion object {
        fun fromValue(v: Int): TSSymbolType = entries.firstOrNull { it.value == v } ?: AUXILIARY
    }
}

enum class TSLogType(val value: Int) {
    PARSE(0),
    LEX(1);

    companion object {
        fun fromValue(v: Int): TSLogType = if (v == 1) LEX else PARSE
    }
}

enum class TSQuantifier(val value: Int) {
    ZERO(0),
    ZERO_OR_ONE(1),
    ZERO_OR_MORE(2),
    ONE(3),
    ONE_OR_MORE(4);

    companion object {
        fun fromValue(v: Int): TSQuantifier = entries.getOrElse(v) { ZERO }
    }
}

enum class TSQueryPredicateStepType(val value: Int) {
    DONE(0),
    CAPTURE(1),
    STRING(2);

    companion object {
        fun fromValue(v: Int): TSQueryPredicateStepType = entries.getOrElse(v) { DONE }
    }
}

data class TSQueryPredicateStep(
    val type: TSQueryPredicateStepType,
    val valueId: Int
)

data class TSQueryCapture(
    @JvmField val index: Int,
    @JvmField val node: TSNode
)

class TSQueryMatch(
    @JvmField val id: Int,
    @JvmField val patternIndex: Int,
    @JvmField val captures: Array<TSQueryCapture>
) {
    fun getCapture(index: Int): TSQueryCapture = captures[index]

    fun capturesForIndex(captureIndex: Int): List<TSQueryCapture> =
        captures.filter { it.index == captureIndex }
}

sealed class TSQueryError(message: String, val offset: Int) : IllegalArgumentException(message) {
    class Syntax(offset: Int) :
        TSQueryError("Query syntax error at byte offset $offset", offset)

    class NodeType(offset: Int, val nodeType: String) :
        TSQueryError("Invalid node type '$nodeType' at byte offset $offset", offset)

    class Field(offset: Int, val fieldName: String) :
        TSQueryError("Invalid field '$fieldName' at byte offset $offset", offset)

    class Capture(offset: Int, val captureName: String) :
        TSQueryError("Invalid capture '@$captureName' at byte offset $offset", offset)

    class Structure(offset: Int) :
        TSQueryError("Invalid query structure at byte offset $offset", offset)

    class Language(offset: Int) :
        TSQueryError("Incompatible language at byte offset $offset", offset)
}

fun interface TSLogCallback {
    fun onLog(type: Int, message: String)
}

fun interface TSReadCallback {
    fun read(byteIndex: Int, row: Int, column: Int): ByteArray?
}

fun interface TSParseProgressCallback {
    /** Return `true` to cancel parsing. */
    fun onProgress(currentByteOffset: Int, hasError: Boolean): Boolean
}

fun interface TSQueryProgressCallback {
    /** Return `true` to cancel query execution. */
    fun onProgress(currentByteOffset: Int): Boolean
}
