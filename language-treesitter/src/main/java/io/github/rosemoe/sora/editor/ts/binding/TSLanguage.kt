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
 * Wrapper around a native `TSLanguage*` (tree-sitter 0.27.3).
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSLanguage private constructor(
    @JvmField internal val nativePtr: Long,
    private val ownsPointer: Boolean
) : AutoCloseable {

    private val closed = AtomicBoolean(false)

    val isClosed: Boolean get() = closed.get()

    private fun checkOpen(): Long {
        check(!closed.get()) { "TSLanguage is closed" }
        return nativePtr
    }

    val abiVersion: Int get() = nativeAbiVersion(checkOpen())
    val symbolCount: Int get() = nativeSymbolCount(checkOpen())
    val stateCount: Int get() = nativeStateCount(checkOpen())
    val fieldCount: Int get() = nativeFieldCount(checkOpen())
    val name: String? get() = nativeName(checkOpen())
    val metadata: TSMetadata? get() = nativeMetadata(checkOpen())
    val supertypes: IntArray get() = nativeSupertypes(checkOpen())
    val isParseable: Boolean get() = nativeIsParseable(checkOpen())
    val isWasm: Boolean get() = nativeIsWasm(checkOpen())

    val isCompatible: Boolean
        get() {
            val v = abiVersion
            return v in TreeSitterNative.minCompatibleLanguageVersion..TreeSitterNative.languageVersion
        }

    fun copy(): TSLanguage = TSLanguage(nativeCopy(checkOpen()), ownsPointer = true)

    fun subtypes(supertype: Int): IntArray = nativeSubtypes(checkOpen(), supertype)
    fun symbolName(symbol: Int): String? = nativeSymbolName(checkOpen(), symbol)
    fun symbolForName(name: String, isNamed: Boolean): Int = nativeSymbolForName(checkOpen(), name, isNamed)
    fun symbolType(symbol: Int): TSSymbolType = TSSymbolType.fromValue(nativeSymbolType(checkOpen(), symbol))
    fun fieldNameForId(id: Int): String? = nativeFieldNameForId(checkOpen(), id)
    fun fieldIdForName(name: String): Int = nativeFieldIdForName(checkOpen(), name)
    fun nextState(state: Int, symbol: Int): Int = nativeNextState(checkOpen(), state, symbol)

    override fun close() {
        if (ownsPointer && closed.compareAndSet(false, true)) {
            nativeDelete(nativePtr)
            TSLanguageCache.remove(this)
        }
    }

    override fun equals(other: Any?): Boolean = other is TSLanguage && other.nativePtr == nativePtr
    override fun hashCode(): Int = nativePtr.hashCode()

    companion object {
        init {
            TreeSitterNative.ensureLoaded()
        }

        /** Wrap a native `const TSLanguage*` pointer returned by a grammar function (non-owning). */
        @JvmStatic
        fun fromNative(ptr: Long): TSLanguage {
            require(ptr != 0L) { "TSLanguage native pointer must not be 0" }
            return TSLanguage(ptr, ownsPointer = false)
        }

        /** Wrap an owned `const TSLanguage*` pointer that will be deleted on [close]. */
        @JvmStatic
        fun fromOwnedNative(ptr: Long): TSLanguage {
            require(ptr != 0L) { "TSLanguage native pointer must not be 0" }
            return TSLanguage(ptr, ownsPointer = true)
        }

        @JvmStatic private external fun nativeCopy(ptr: Long): Long
        @JvmStatic private external fun nativeDelete(ptr: Long)
        @JvmStatic private external fun nativeAbiVersion(ptr: Long): Int
        @JvmStatic private external fun nativeSymbolCount(ptr: Long): Int
        @JvmStatic private external fun nativeStateCount(ptr: Long): Int
        @JvmStatic private external fun nativeFieldCount(ptr: Long): Int
        @JvmStatic private external fun nativeName(ptr: Long): String?
        @JvmStatic private external fun nativeMetadata(ptr: Long): TSMetadata?
        @JvmStatic private external fun nativeSupertypes(ptr: Long): IntArray
        @JvmStatic private external fun nativeSubtypes(ptr: Long, supertype: Int): IntArray
        @JvmStatic private external fun nativeSymbolName(ptr: Long, symbol: Int): String?
        @JvmStatic private external fun nativeSymbolForName(ptr: Long, name: String, isNamed: Boolean): Int
        @JvmStatic private external fun nativeSymbolType(ptr: Long, symbol: Int): Int
        @JvmStatic private external fun nativeFieldNameForId(ptr: Long, id: Int): String?
        @JvmStatic private external fun nativeFieldIdForName(ptr: Long, name: String): Int
        @JvmStatic private external fun nativeNextState(ptr: Long, state: Int, symbol: Int): Int
        @JvmStatic private external fun nativeIsParseable(ptr: Long): Boolean
        @JvmStatic private external fun nativeIsWasm(ptr: Long): Boolean
    }
}
