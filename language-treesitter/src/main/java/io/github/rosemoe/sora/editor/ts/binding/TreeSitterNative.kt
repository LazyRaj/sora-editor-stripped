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

/**
 * Entry point to the bundled tree-sitter 0.27.3 native library (`libts.so`).
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
object TreeSitterNative {
    private const val LIBRARY_NAME = "ts"

    @Volatile
    private var loaded = false

    fun ensureLoaded() {
        if (loaded) return
        synchronized(this) {
            if (!loaded) {
                System.loadLibrary(LIBRARY_NAME)
                loaded = true
            }
        }
    }

    init {
        ensureLoaded()
    }

    /** Latest ABI version supported by this tree-sitter runtime. */
    val languageVersion: Int
        get() = nativeLanguageVersion()

    /** Earliest ABI version supported by this tree-sitter runtime. */
    val minCompatibleLanguageVersion: Int
        get() = nativeMinCompatibleLanguageVersion()

    /** Edit a point and its byte offset in place according to [edit], returning the updated triple. */
    fun editPoint(row: Int, column: Int, byteOffset: Int, edit: TSInputEdit): Triple<Int, Int, Int> {
        val out = nativeEditPoint(row, column, byteOffset, edit)
        return Triple(out[0], out[1], out[2])
    }

    /** Edit a [TSRange] according to [edit]. */
    fun editRange(range: TSRange, edit: TSInputEdit): TSRange = nativeEditRange(range, edit)

    @JvmStatic
    private external fun nativeLanguageVersion(): Int

    @JvmStatic
    private external fun nativeMinCompatibleLanguageVersion(): Int

    @JvmStatic
    private external fun nativeEditPoint(row: Int, column: Int, byteOffset: Int, edit: TSInputEdit): IntArray

    @JvmStatic
    private external fun nativeEditRange(range: TSRange, edit: TSInputEdit): TSRange
}

/**
 * Simple contract for external tree-sitter grammar libraries built with
 * `cmake/AddTreeSitterGrammar.cmake` or any custom JNI shim.
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
interface TSGrammar {
    val name: String
    fun createLanguage(): TSLanguage
}
