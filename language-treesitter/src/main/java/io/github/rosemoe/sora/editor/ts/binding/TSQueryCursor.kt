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
 * Wrapper around a native `TSQueryCursor*` (tree-sitter 0.27.3).
 *
 * Includes [nextCapturesPacked] for zero-allocation batch capture reads in hot
 * syntax-highlighting loops.
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSQueryCursor : AutoCloseable, Iterable<TSQueryMatch> {

    init {
        TreeSitterNative.ensureLoaded()
    }

    private var nativePtr: Long = nativeNew()
    private var currentTree: TSTree? = null
    private val closed = AtomicBoolean(false)

    val isClosed: Boolean get() = closed.get() || nativePtr == 0L

    private fun checkOpen(): Long {
        check(!closed.get() && nativePtr != 0L) { "TSQueryCursor is closed" }
        return nativePtr
    }

    var matchLimit: Int
        get() = nativeMatchLimit(checkOpen())
        set(value) = nativeSetMatchLimit(checkOpen(), value)

    val didExceedMatchLimit: Boolean
        get() = nativeDidExceedMatchLimit(checkOpen())

    fun setByteRange(startByte: Int, endByte: Int): Boolean =
        nativeSetByteRange(checkOpen(), startByte, endByte)

    fun setContainingByteRange(startByte: Int, endByte: Int): Boolean =
        nativeSetContainingByteRange(checkOpen(), startByte, endByte)

    fun setPointRange(startPoint: TSPoint, endPoint: TSPoint): Boolean =
        nativeSetPointRange(checkOpen(), startPoint.row, startPoint.column, endPoint.row, endPoint.column)

    fun setContainingPointRange(startPoint: TSPoint, endPoint: TSPoint): Boolean =
        nativeSetContainingPointRange(checkOpen(), startPoint.row, startPoint.column, endPoint.row, endPoint.column)

    fun setMaxStartDepth(maxStartDepth: Int) =
        nativeSetMaxStartDepth(checkOpen(), maxStartDepth)

    fun removeMatch(matchId: Int) =
        nativeRemoveMatch(checkOpen(), matchId)

    fun exec(query: TSQuery, node: TSNode, onProgress: TSQueryProgressCallback? = null) {
        currentTree = node.tree
        nativeExec(checkOpen(), query.checkOpen(), node, onProgress)
    }

    fun nextMatch(): TSQueryMatch? {
        val tree = currentTree ?: return null
        return nativeNextMatch(checkOpen(), tree)
    }

    fun nextCapture(outCaptureIndex: IntArray? = null): TSQueryMatch? {
        val tree = currentTree ?: return null
        return nativeNextCapture(checkOpen(), tree, outCaptureIndex)
    }

    /**
     * Batch-reads up to [maxEntries] captures into [outBuffer] as 4 ints each:
     * `[startByte, endByte, captureIndex, patternIndex]`.
     *
     * Returns the number of captures written, or 0 when exhausted.
     */
    fun nextCapturesPacked(outBuffer: IntArray, maxEntries: Int = outBuffer.size / 4): Int =
        nativeNextCapturesPacked(checkOpen(), outBuffer, maxEntries)

    override fun iterator(): Iterator<TSQueryMatch> = object : Iterator<TSQueryMatch> {
        private var pending: TSQueryMatch? = null
        private var fetched = false

        private fun ensureFetched() {
            if (!fetched) {
                pending = nextMatch()
                fetched = true
            }
        }

        override fun hasNext(): Boolean {
            ensureFetched()
            return pending != null
        }

        override fun next(): TSQueryMatch {
            ensureFetched()
            val value = pending ?: throw NoSuchElementException("No more TSQueryMatch elements")
            pending = null
            fetched = false
            return value
        }
    }

    /** Lazy Kotlin [Sequence] over all remaining matches. */
    fun matches(): Sequence<TSQueryMatch> = generateSequence { nextMatch() }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            val ptr = nativePtr
            nativePtr = 0L
            currentTree = null
            if (ptr != 0L) {
                nativeDelete(ptr)
            }
        }
    }

    companion object {
        @JvmStatic private external fun nativeNew(): Long
        @JvmStatic private external fun nativeDelete(ptr: Long)
        @JvmStatic private external fun nativeExec(ptr: Long, queryPtr: Long, node: TSNode, progress: TSQueryProgressCallback?)
        @JvmStatic private external fun nativeDidExceedMatchLimit(ptr: Long): Boolean
        @JvmStatic private external fun nativeMatchLimit(ptr: Long): Int
        @JvmStatic private external fun nativeSetMatchLimit(ptr: Long, limit: Int)
        @JvmStatic private external fun nativeSetByteRange(ptr: Long, start: Int, end: Int): Boolean
        @JvmStatic private external fun nativeSetContainingByteRange(ptr: Long, start: Int, end: Int): Boolean
        @JvmStatic private external fun nativeSetPointRange(ptr: Long, sr: Int, sc: Int, er: Int, ec: Int): Boolean
        @JvmStatic private external fun nativeSetContainingPointRange(ptr: Long, sr: Int, sc: Int, er: Int, ec: Int): Boolean
        @JvmStatic private external fun nativeSetMaxStartDepth(ptr: Long, depth: Int)
        @JvmStatic private external fun nativeRemoveMatch(ptr: Long, matchId: Int)
        @JvmStatic private external fun nativeNextMatch(ptr: Long, tree: TSTree): TSQueryMatch?
        @JvmStatic private external fun nativeNextCapture(ptr: Long, tree: TSTree, outCaptureIdx: IntArray?): TSQueryMatch?
        @JvmStatic private external fun nativeNextCapturesPacked(ptr: Long, outBuf: IntArray, maxEntries: Int): Int
    }
}
