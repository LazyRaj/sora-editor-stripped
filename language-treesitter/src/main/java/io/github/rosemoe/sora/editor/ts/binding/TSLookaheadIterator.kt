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
 * Wrapper around a native `TSLookaheadIterator*` (tree-sitter 0.27.3).
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSLookaheadIterator(language: TSLanguage, state: Int) : AutoCloseable {

    init {
        TreeSitterNative.ensureLoaded()
    }

    private var nativePtr: Long = nativeNew(language.nativePtr, state)
    private val closed = AtomicBoolean(false)

    val isClosed: Boolean get() = closed.get() || nativePtr == 0L

    private fun checkOpen(): Long {
        check(!closed.get() && nativePtr != 0L) { "TSLookaheadIterator is closed" }
        return nativePtr
    }

    val language: TSLanguage get() = nativeLanguage(checkOpen())
    val currentSymbol: Int get() = nativeCurrentSymbol(checkOpen())
    val currentSymbolName: String? get() = nativeCurrentSymbolName(checkOpen())

    fun resetState(state: Int): Boolean = nativeResetState(checkOpen(), state)
    fun reset(language: TSLanguage, state: Int): Boolean =
        nativeReset(checkOpen(), language.nativePtr, state)

    fun next(): Boolean = nativeNext(checkOpen())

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
        @JvmStatic private external fun nativeNew(langPtr: Long, state: Int): Long
        @JvmStatic private external fun nativeDelete(ptr: Long)
        @JvmStatic private external fun nativeResetState(ptr: Long, state: Int): Boolean
        @JvmStatic private external fun nativeReset(ptr: Long, langPtr: Long, state: Int): Boolean
        @JvmStatic private external fun nativeLanguage(ptr: Long): TSLanguage
        @JvmStatic private external fun nativeNext(ptr: Long): Boolean
        @JvmStatic private external fun nativeCurrentSymbol(ptr: Long): Int
        @JvmStatic private external fun nativeCurrentSymbolName(ptr: Long): String?
    }
}
