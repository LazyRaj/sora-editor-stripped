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

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Wrapper around a native `TSParser*` (tree-sitter 0.27.3).
 *
 * Not thread-safe: use one parser per coroutine/thread.
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSParser : AutoCloseable {

    init {
        TreeSitterNative.ensureLoaded()
    }

    private var nativePtr: Long = nativeNew()
    private val closed = AtomicBoolean(false)

    val isClosed: Boolean get() = closed.get()

    private fun checkOpen(): Long {
        check(!closed.get() && nativePtr != 0L) { "TSParser is closed" }
        return nativePtr
    }

    var language: TSLanguage?
        get() = nativeLanguage(checkOpen())
        set(value) {
            if (value == null) {
                nativeSetLanguage(checkOpen(), 0L)
            } else {
                val ok = nativeSetLanguage(checkOpen(), value.nativePtr)
                require(ok) {
                    "Incompatible language ABI version ${value.abiVersion}. " +
                        "Expected ${TreeSitterNative.minCompatibleLanguageVersion}..${TreeSitterNative.languageVersion}"
                }
            }
        }

    var includedRanges: Array<TSRange>
        get() = nativeIncludedRanges(checkOpen())
        set(value) {
            val ok = nativeSetIncludedRanges(checkOpen(), value)
            require(ok) { "Included ranges must be in ascending order and non-overlapping" }
        }

    fun setLogger(callback: ((TSLogType, String) -> Unit)?) {
        if (callback == null) {
            nativeSetLogger(checkOpen(), null)
        } else {
            nativeSetLogger(checkOpen(), TSLogCallback { type, msg ->
                callback(TSLogType.fromValue(type), msg)
            })
        }
    }

    /** Fast UTF-16LE parse directly from a JVM/Kotlin [String] using `GetStringChars`. */
    fun parseStringUtf16(source: String, oldTree: TSTree? = null): TSTree? {
        val ptr = nativeParseUtf16String(checkOpen(), source, oldTree?.nativePtr ?: 0L)
        return if (ptr == 0L) null else TSTree.fromNative(ptr)
    }

    /** Parse raw bytes with an explicit [TSInputEncoding]. */
    fun parseBytes(
        bytes: ByteArray,
        length: Int = bytes.size,
        encoding: TSInputEncoding = TSInputEncoding.UTF8,
        oldTree: TSTree? = null
    ): TSTree? {
        val ptr = nativeParseBytes(checkOpen(), bytes, length, encoding.value, oldTree?.nativePtr ?: 0L)
        return if (ptr == 0L) null else TSTree.fromNative(ptr)
    }

    /** Parse using a streaming [TSReadCallback] and optional cancellation [TSParseProgressCallback]. */
    fun parse(
        oldTree: TSTree? = null,
        encoding: TSInputEncoding = TSInputEncoding.UTF16LE,
        read: TSReadCallback,
        onProgress: TSParseProgressCallback? = null
    ): TSTree? {
        val ptr = nativeParseCallback(
            checkOpen(),
            encoding.value,
            oldTree?.nativePtr ?: 0L,
            read,
            onProgress
        )
        return if (ptr == 0L) null else TSTree.fromNative(ptr)
    }

    fun reset() {
        nativeReset(checkOpen())
    }

    fun printDotGraphs(fd: Int) {
        nativePrintDotGraphs(checkOpen(), fd)
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            val ptr = nativePtr
            nativePtr = 0L
            if (ptr != 0L) {
                nativeDelete(ptr)
            }
        }
    }

    companion object {
        @JvmStatic private external fun nativeNew(): Long
        @JvmStatic private external fun nativeDelete(ptr: Long)
        @JvmStatic private external fun nativeSetLanguage(ptr: Long, langPtr: Long): Boolean
        @JvmStatic private external fun nativeLanguage(ptr: Long): TSLanguage?
        @JvmStatic private external fun nativeSetIncludedRanges(ptr: Long, ranges: Array<TSRange>?): Boolean
        @JvmStatic private external fun nativeIncludedRanges(ptr: Long): Array<TSRange>
        @JvmStatic private external fun nativeSetLogger(ptr: Long, callback: TSLogCallback?)
        @JvmStatic private external fun nativeParseBytes(ptr: Long, bytes: ByteArray, length: Int, encoding: Int, oldTreePtr: Long): Long
        @JvmStatic private external fun nativeParseUtf16String(ptr: Long, source: String, oldTreePtr: Long): Long
        @JvmStatic private external fun nativeParseCallback(ptr: Long, encoding: Int, oldTreePtr: Long, read: TSReadCallback, progress: TSParseProgressCallback?): Long
        @JvmStatic private external fun nativeReset(ptr: Long)
        @JvmStatic private external fun nativePrintDotGraphs(ptr: Long, fd: Int)
    }
}
