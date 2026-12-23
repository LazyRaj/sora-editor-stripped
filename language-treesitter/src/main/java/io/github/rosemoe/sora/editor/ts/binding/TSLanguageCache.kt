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
 *     This library is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 *     Lesser General Public License for more details.
 *
 *     You should have received a copy of the GNU Lesser General Public
 *     License along with this library; if not, write to the Free Software
 *     Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301
 *     USA
 *
 *     Adapted from android-tree-sitter (LGPL-2.1) by Akash Yadav.
 *     Author: Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 ******************************************************************************/

package io.github.rosemoe.sora.editor.ts.binding

import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe cache for loaded [TSLanguage] instances, keyed by language name and native pointer.
 *
 * @author Akash Yadav
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
object TSLanguageCache {
    private val byName = ConcurrentHashMap<String, TSLanguage>()
    private val byPtr = ConcurrentHashMap<Long, TSLanguage>()

    fun cache(name: String, language: TSLanguage) {
        byName.putIfAbsent(name, language)
        byPtr[language.nativePtr] = language
    }

    fun get(name: String?): TSLanguage? = if (name == null) null else byName[name]

    fun get(pointer: Long): TSLanguage? = if (pointer == 0L) null else byPtr[pointer]

    internal fun remove(language: TSLanguage) {
        val name = language.name
        if (name != null) {
            byName.remove(name, language)
        } else {
            byName.entries.removeIf { it.value === language }
        }
        byPtr.remove(language.nativePtr, language)
    }
}
