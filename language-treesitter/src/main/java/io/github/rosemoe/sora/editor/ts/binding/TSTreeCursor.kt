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
 * Wrapper around a native `TSTreeCursor` (tree-sitter 0.27.3).
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSTreeCursor private constructor(
    private var nativePtr: Long,
    private var tree: TSTree
) : AutoCloseable {

    constructor(node: TSNode) : this(nativeNew(node), node.tree)

    private val closed = AtomicBoolean(false)

    val isClosed: Boolean get() = closed.get() || nativePtr == 0L

    private fun checkOpen(): Long {
        check(!closed.get() && nativePtr != 0L) { "TSTreeCursor is closed" }
        return nativePtr
    }

    val currentNode: TSNode get() = nativeCurrentNode(checkOpen(), tree)
    val currentFieldName: String? get() = nativeCurrentFieldName(checkOpen())
    val currentFieldId: Int get() = nativeCurrentFieldId(checkOpen())
    val currentDepth: Int get() = nativeCurrentDepth(checkOpen())
    val currentDescendantIndex: Int get() = nativeCurrentDescendantIndex(checkOpen())

    fun copy(): TSTreeCursor = TSTreeCursor(nativeCopy(checkOpen()), tree)

    fun reset(node: TSNode) {
        tree = node.tree
        nativeReset(checkOpen(), node)
    }

    fun resetTo(other: TSTreeCursor) {
        tree = other.tree
        nativeResetTo(checkOpen(), other.checkOpen())
    }

    fun gotoParent(): Boolean = nativeGotoParent(checkOpen())
    fun gotoNextSibling(): Boolean = nativeGotoNextSibling(checkOpen())
    fun gotoPreviousSibling(): Boolean = nativeGotoPreviousSibling(checkOpen())
    fun gotoFirstChild(): Boolean = nativeGotoFirstChild(checkOpen())
    fun gotoLastChild(): Boolean = nativeGotoLastChild(checkOpen())
    fun gotoDescendant(index: Int) = nativeGotoDescendant(checkOpen(), index)
    fun gotoFirstChildForByte(byte: Int): Long = nativeGotoFirstChildForByte(checkOpen(), byte)
    fun gotoFirstChildForPoint(point: TSPoint): Long =
        nativeGotoFirstChildForPoint(checkOpen(), point.row, point.column)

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
        init {
            TreeSitterNative.ensureLoaded()
        }

        @JvmStatic private external fun nativeNew(node: TSNode): Long
        @JvmStatic private external fun nativeCopy(ptr: Long): Long
        @JvmStatic private external fun nativeDelete(ptr: Long)
        @JvmStatic private external fun nativeReset(ptr: Long, node: TSNode)
        @JvmStatic private external fun nativeResetTo(ptr: Long, otherPtr: Long)
        @JvmStatic private external fun nativeCurrentNode(ptr: Long, tree: TSTree): TSNode
        @JvmStatic private external fun nativeCurrentFieldName(ptr: Long): String?
        @JvmStatic private external fun nativeCurrentFieldId(ptr: Long): Int
        @JvmStatic private external fun nativeCurrentDepth(ptr: Long): Int
        @JvmStatic private external fun nativeCurrentDescendantIndex(ptr: Long): Int
        @JvmStatic private external fun nativeGotoParent(ptr: Long): Boolean
        @JvmStatic private external fun nativeGotoNextSibling(ptr: Long): Boolean
        @JvmStatic private external fun nativeGotoPreviousSibling(ptr: Long): Boolean
        @JvmStatic private external fun nativeGotoFirstChild(ptr: Long): Boolean
        @JvmStatic private external fun nativeGotoLastChild(ptr: Long): Boolean
        @JvmStatic private external fun nativeGotoDescendant(ptr: Long, index: Int)
        @JvmStatic private external fun nativeGotoFirstChildForByte(ptr: Long, byte: Int): Long
        @JvmStatic private external fun nativeGotoFirstChildForPoint(ptr: Long, row: Int, col: Int): Long
    }
}
