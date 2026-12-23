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
 * Wrapper around a native `TSTree*` (tree-sitter 0.27.3).
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSTree private constructor(
    @JvmField internal var nativePtr: Long
) : AutoCloseable {

    private val closed = AtomicBoolean(false)

    val isClosed: Boolean get() = closed.get() || nativePtr == 0L

    private fun checkOpen(): Long {
        check(!closed.get() && nativePtr != 0L) { "TSTree is closed" }
        return nativePtr
    }

    val rootNode: TSNode
        get() = nativeRootNode(checkOpen())

    val language: TSLanguage
        get() = nativeLanguage(checkOpen())

    val includedRanges: Array<TSRange>
        get() = nativeIncludedRanges(checkOpen())

    fun rootNodeWithOffset(offsetBytes: Int, offsetExtent: TSPoint): TSNode =
        nativeRootNodeWithOffset(checkOpen(), offsetBytes, offsetExtent.row, offsetExtent.column)

    fun edit(edit: TSInputEdit) {
        nativeEdit(checkOpen(), edit)
    }

    fun getChangedRanges(newTree: TSTree): Array<TSRange> =
        nativeChangedRanges(checkOpen(), newTree.checkOpen())

    fun copy(): TSTree = TSTree(nativeCopy(checkOpen()))

    fun printDotGraph(fd: Int) {
        nativePrintDotGraph(checkOpen(), fd)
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

    private external fun nativeRootNode(ptr: Long): TSNode
    private external fun nativeRootNodeWithOffset(ptr: Long, offsetBytes: Int, row: Int, col: Int): TSNode

    companion object {
        init {
            TreeSitterNative.ensureLoaded()
        }

        internal fun fromNative(ptr: Long): TSTree = TSTree(ptr)

        @JvmStatic private external fun nativeCopy(ptr: Long): Long
        @JvmStatic private external fun nativeDelete(ptr: Long)
        @JvmStatic private external fun nativeLanguage(ptr: Long): TSLanguage
        @JvmStatic private external fun nativeEdit(ptr: Long, edit: TSInputEdit)
        @JvmStatic private external fun nativeChangedRanges(oldPtr: Long, newPtr: Long): Array<TSRange>
        @JvmStatic private external fun nativeIncludedRanges(ptr: Long): Array<TSRange>
        @JvmStatic private external fun nativePrintDotGraph(ptr: Long, fd: Int)
    }
}
