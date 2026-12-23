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
 *     Please contact Rosemoe by email 2073412493@qq.com if you need
 *     additional information or have any questions
 ******************************************************************************/

package io.github.rosemoe.sora.editor.ts

import io.github.rosemoe.sora.editor.ts.binding.TSLanguage
import io.github.rosemoe.sora.editor.ts.binding.TSQuery
import io.github.rosemoe.sora.editor.ts.binding.TSQueryError
import io.github.rosemoe.sora.editor.ts.predicate.Predicator
import io.github.rosemoe.sora.editor.ts.predicate.TsPredicate
import io.github.rosemoe.sora.editor.ts.predicate.builtin.MatchPredicate
import java.io.Closeable

/**
 * Language specification for tree-sitter highlighter.
 *
 * Be careful that this should be closed to avoid native memory leaks.
 *
 * @author Rosemoe
 */
open class TsLanguageSpec(
    val language: TSLanguage,
    highlightScmSource: String,
    codeBlocksScmSource: String = "",
    bracketsScmSource: String = "",
    localsScmSource: String = "",
    localsCaptureSpec: LocalsCaptureSpec = LocalsCaptureSpec.DEFAULT,
    val predicates: List<TsPredicate> = listOf(MatchPredicate)
) : Closeable {

    val querySource: String = localsScmSource + "\n" + highlightScmSource

    val highlightScmOffset: Int = localsScmSource.encodeToByteArray().size + 1

    val tsQuery: TSQuery

    val highlightPatternOffset: Int

    val localsDefinitionIndices = mutableListOf<Int>()
    val localsReferenceIndices = mutableListOf<Int>()
    val localsScopeIndices = mutableListOf<Int>()
    val localsMembersScopeIndices = mutableListOf<Int>()
    val localsDefinitionValueIndices = mutableListOf<Int>()

    val blocksQuery: TSQuery
    val bracketsQuery: TSQuery

    val queryPredicator: Predicator
    val blocksPredicator: Predicator
    val bracketsPredicator: Predicator

    var closed: Boolean = false
        private set

    init {
        for (ch in querySource) {
            if (ch.code > 0xFF) {
                throw IllegalArgumentException("use non-ASCII characters in scm source is unexpected")
            }
        }

        val compiledHighlight = try {
            TSQuery(language, querySource)
        } catch (e: TSQueryError) {
            val region = if (e.offset < highlightScmOffset) "locals" else "highlight"
            val offset = if (e.offset < highlightScmOffset) e.offset else e.offset - highlightScmOffset
            throw IllegalArgumentException(
                "bad scm sources: ${e.message} in $region range at offset $offset",
                e
            )
        }

        val compiledBlocks = try {
            TSQuery(language, codeBlocksScmSource)
        } catch (e: TSQueryError) {
            compiledHighlight.close()
            throw IllegalArgumentException("query(name:code-blocks) parsing failed: ${e.message}", e)
        }

        val compiledBrackets = try {
            TSQuery(language, bracketsScmSource)
        } catch (e: TSQueryError) {
            compiledHighlight.close()
            compiledBlocks.close()
            throw IllegalArgumentException("query(name:brackets) parsing failed: ${e.message}", e)
        }

        tsQuery = compiledHighlight
        blocksQuery = compiledBlocks
        bracketsQuery = compiledBrackets

        queryPredicator = Predicator(tsQuery)
        blocksPredicator = Predicator(blocksQuery)
        bracketsPredicator = Predicator(bracketsQuery)

        for (i in 0 until tsQuery.captureCount) {
            val name = tsQuery.captureNameForId(i)
            when {
                localsCaptureSpec.isDefinitionCapture(name) -> localsDefinitionIndices.add(i)
                localsCaptureSpec.isReferenceCapture(name) -> localsReferenceIndices.add(i)
                localsCaptureSpec.isScopeCapture(name) -> localsScopeIndices.add(i)
                localsCaptureSpec.isDefinitionValueCapture(name) -> localsDefinitionValueIndices.add(i)
                localsCaptureSpec.isMembersScopeCapture(name) -> localsMembersScopeIndices.add(i)
            }
        }

        var highlightOffset = 0
        for (i in 0 until tsQuery.patternCount) {
            if (tsQuery.startByteForPattern(i) < highlightScmOffset) {
                highlightOffset++
            }
        }
        highlightPatternOffset = highlightOffset
    }

    override fun close() {
        if (!closed) {
            tsQuery.close()
            blocksQuery.close()
            bracketsQuery.close()
            closed = true
        }
    }

}
