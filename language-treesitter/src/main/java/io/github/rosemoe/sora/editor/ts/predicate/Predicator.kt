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

package io.github.rosemoe.sora.editor.ts.predicate

import io.github.rosemoe.sora.editor.ts.binding.TSQuery
import io.github.rosemoe.sora.editor.ts.binding.TSQueryMatch
import io.github.rosemoe.sora.editor.ts.binding.TSQueryPredicateStepType

/**
 * Predicate runner for tree-sitter
 *
 * @author Rosemoe
 */
class Predicator(private val query: TSQuery) {

    /**
     * Predicates for patterns
     */
    private val patternPredicates = List(query.patternCount) { i ->
        query.predicatesForPattern(i).map {
            when (it.type) {
                TSQueryPredicateStepType.STRING -> TsClientPredicateStep(
                    it.type,
                    query.stringValueForId(it.valueId)
                )

                TSQueryPredicateStepType.CAPTURE -> TsClientPredicateStep(
                    it.type,
                    query.captureNameForId(it.valueId)
                )

                else -> TsClientPredicateStep(it.type, "")
            }
        }
    }

    fun doPredicate(
        predicates: List<TsPredicate>,
        text: CharSequence,
        match: TSQueryMatch,
        syntheticCaptureContainer: TsSyntheticCaptureContainer = TsSyntheticCaptureContainer.EMPTY_IMMUTABLE_CONTAINER
    ): Boolean {
        val description = patternPredicates[match.patternIndex]
        if (description.isEmpty()) return true
        var tail = 0
        for (i in description.indices) {
            if (description[i].predicateType == TSQueryPredicateStepType.DONE) {
                val subPredicateStep =
                    if (tail == 0 && i + 1 == description.size) description else description.subList(
                        tail,
                        i + 1
                    )
                for (j in predicates.indices) {
                    val predicate = predicates[j]
                    when (predicate.doPredicate(query, text, match, subPredicateStep, syntheticCaptureContainer)) {
                        PredicateResult.ACCEPT -> break
                        PredicateResult.REJECT -> return false
                        else -> {}
                    }
                }
                tail = i + 1
            }
        }

        return true
    }

}