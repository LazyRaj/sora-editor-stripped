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
 * Wrapper around a native `TSQuery*` (tree-sitter 0.27.3).
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSQuery private constructor(
    @JvmField internal var nativePtr: Long,
    val language: TSLanguage,
    val source: String
) : AutoCloseable {

    constructor(language: TSLanguage, source: String) : this(
        nativeNew(language.nativePtr, source),
        language,
        source
    )

    private val closed = AtomicBoolean(false)

    val isClosed: Boolean get() = closed.get() || nativePtr == 0L

    internal fun checkOpen(): Long {
        check(!closed.get() && nativePtr != 0L) { "TSQuery is closed" }
        return nativePtr
    }

    val patternCount: Int get() = nativePatternCount(checkOpen())
    val captureCount: Int get() = nativeCaptureCount(checkOpen())
    val stringCount: Int get() = nativeStringCount(checkOpen())

    val captureNames: List<String> by lazy {
        val ptr = checkOpen()
        val count = nativeCaptureCount(ptr)
        List(count) { nativeCaptureNameForId(ptr, it).orEmpty() }
    }

    fun copy(): TSQuery = TSQuery(nativeCopy(checkOpen()), language, source)

    fun startByteForPattern(patternIndex: Int): Int =
        nativeStartByteForPattern(checkOpen(), patternIndex)

    fun endByteForPattern(patternIndex: Int): Int =
        nativeEndByteForPattern(checkOpen(), patternIndex)

    fun predicatesForPattern(patternIndex: Int): List<TSQueryPredicateStep> {
        val raw = nativePredicatesForPattern(checkOpen(), patternIndex)
        if (raw.isEmpty()) return emptyList()
        val count = raw.size / 2
        return List(count) { i ->
            TSQueryPredicateStep(
                TSQueryPredicateStepType.fromValue(raw[i * 2]),
                raw[i * 2 + 1]
            )
        }
    }

    fun isPatternRooted(patternIndex: Int): Boolean =
        nativeIsPatternRooted(checkOpen(), patternIndex)

    fun isPatternNonLocal(patternIndex: Int): Boolean =
        nativeIsPatternNonLocal(checkOpen(), patternIndex)

    fun isPatternGuaranteedAtStep(byteOffset: Int): Boolean =
        nativeIsPatternGuaranteedAtStep(checkOpen(), byteOffset)

    fun captureNameForId(captureId: Int): String =
        nativeCaptureNameForId(checkOpen(), captureId).orEmpty()

    fun captureQuantifierForId(patternIndex: Int, captureIndex: Int): TSQuantifier =
        TSQuantifier.fromValue(nativeCaptureQuantifierForId(checkOpen(), patternIndex, captureIndex))

    fun stringValueForId(stringId: Int): String =
        nativeStringValueForId(checkOpen(), stringId).orEmpty()

    fun disableCapture(name: String) = nativeDisableCapture(checkOpen(), name)
    fun disablePattern(patternIndex: Int) = nativeDisablePattern(checkOpen(), patternIndex)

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

        @JvmStatic private external fun nativeNew(langPtr: Long, source: String): Long
        @JvmStatic private external fun nativeCopy(ptr: Long): Long
        @JvmStatic private external fun nativeDelete(ptr: Long)
        @JvmStatic private external fun nativePatternCount(ptr: Long): Int
        @JvmStatic private external fun nativeCaptureCount(ptr: Long): Int
        @JvmStatic private external fun nativeStringCount(ptr: Long): Int
        @JvmStatic private external fun nativeStartByteForPattern(ptr: Long, patternIdx: Int): Int
        @JvmStatic private external fun nativeEndByteForPattern(ptr: Long, patternIdx: Int): Int
        @JvmStatic private external fun nativePredicatesForPattern(ptr: Long, patternIdx: Int): IntArray
        @JvmStatic private external fun nativeIsPatternRooted(ptr: Long, patternIdx: Int): Boolean
        @JvmStatic private external fun nativeIsPatternNonLocal(ptr: Long, patternIdx: Int): Boolean
        @JvmStatic private external fun nativeIsPatternGuaranteedAtStep(ptr: Long, byteOffset: Int): Boolean
        @JvmStatic private external fun nativeCaptureNameForId(ptr: Long, id: Int): String?
        @JvmStatic private external fun nativeCaptureQuantifierForId(ptr: Long, patternIdx: Int, captureIdx: Int): Int
        @JvmStatic private external fun nativeStringValueForId(ptr: Long, id: Int): String?
        @JvmStatic private external fun nativeDisableCapture(ptr: Long, name: String)
        @JvmStatic private external fun nativeDisablePattern(ptr: Long, patternIdx: Int)
    }
}
