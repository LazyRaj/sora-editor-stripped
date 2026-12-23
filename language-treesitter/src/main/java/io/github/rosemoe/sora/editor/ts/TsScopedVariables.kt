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

import io.github.rosemoe.sora.editor.ts.binding.TSNode
import io.github.rosemoe.sora.editor.ts.binding.TSQueryCapture
import io.github.rosemoe.sora.editor.ts.binding.TSQueryCursor
import io.github.rosemoe.sora.editor.ts.binding.TSTree
import java.util.ArrayDeque

/**
 * Class for storing tree-sitter variables. Tracks positions and scopes of variables
 * and finds definitions.
 *
 * @author Rosemoe
 */
class TsScopedVariables(
    tree: TSTree,
    text: CharSequence,
    val spec: TsLanguageSpec,
    cancellationToken: CancellationToken = CancellationToken.NoCancellation
) {

    fun interface CancellationToken {
        companion object {
            val NoCancellation = CancellationToken { false }
        }

        fun isCanceled(): Boolean
    }

    class AnalysisCanceledException : RuntimeException()

    private val rootScope: Scope = Scope(0, tree.rootNode.endByte / 2)

    init {
        if (spec.localsDefinitionIndices.isNotEmpty() && !spec.closed) {
            TSQueryCursor().use { cursor ->
                cursor.exec(spec.tsQuery, tree.rootNode) {
                    cancellationToken.isCanceled()
                }
                var match = cursor.nextMatch()
                val captures = ArrayList<TSQueryCapture>()
                while (match != null && !cancellationToken.isCanceled()) {
                    if (spec.queryPredicator.doPredicate(spec.predicates, text, match)) {
                        captures.addAll(match.captures)
                    }
                    match = cursor.nextMatch()
                }
                captures.sortBy { it.node.startByte }
                val scopeStack = ArrayDeque<Scope>()
                var lastAddedVariableNode: TSNode? = null
                scopeStack.addLast(rootScope)
                for (capture in captures) {
                    if (cancellationToken.isCanceled()) {
                        break
                    }
                    val startIndex = capture.node.startByte / 2
                    val endIndex = capture.node.endByte / 2
                    while (scopeStack.size > 1 && startIndex >= scopeStack.last().endIndex) {
                        scopeStack.removeLast()
                    }
                    val pattern = capture.index
                    when {
                        pattern in spec.localsScopeIndices -> {
                            val newScope = Scope(startIndex, endIndex)
                            scopeStack.last().childScopes.add(newScope)
                            scopeStack.addLast(newScope)
                        }

                        pattern in spec.localsMembersScopeIndices -> {
                            val newScope = Scope(startIndex, endIndex, true)
                            scopeStack.last().childScopes.add(newScope)
                            scopeStack.addLast(newScope)
                        }

                        pattern in spec.localsDefinitionIndices -> {
                            val scope = scopeStack.last()
                            val safeStart = startIndex.coerceIn(0, text.length)
                            val safeEnd = endIndex.coerceIn(safeStart, text.length)
                            val name = text.subSequence(safeStart, safeEnd).toString()
                            val scopedVar = ScopedVariable(
                                name,
                                if (scope.forMembers) scope.startIndex else startIndex,
                                scope.endIndex
                            )
                            scope.variables.add(scopedVar)
                            lastAddedVariableNode = capture.node
                        }

                        pattern !in spec.localsDefinitionValueIndices &&
                            pattern !in spec.localsReferenceIndices &&
                            lastAddedVariableNode != null -> {
                            val topVariables = scopeStack.last().variables
                            if (topVariables.isNotEmpty()) {
                                val topVariable = topVariables.last()
                                if (lastAddedVariableNode.startByte / 2 == startIndex &&
                                    lastAddedVariableNode.endByte / 2 == endIndex &&
                                    topVariable.matchedHighlightPattern == -1
                                ) {
                                    topVariable.matchedHighlightPattern = pattern
                                }
                            }
                        }
                    }
                }
            }
        }
        if (cancellationToken.isCanceled()) {
            throw AnalysisCanceledException()
        }
    }

    data class Scope(
        val startIndex: Int,
        val endIndex: Int,
        val forMembers: Boolean = false,
        val variables: MutableList<ScopedVariable> = mutableListOf(),
        val childScopes: MutableList<Scope> = mutableListOf()
    )

    data class ScopedVariable(
        var name: String,
        var scopeStartIndex: Int,
        var scopeEndIndex: Int,
        var matchedHighlightPattern: Int = -1
    )

    fun findDefinition(startIndex: Int, endIndex: Int, name: String): ScopedVariable? {
        var definition: ScopedVariable? = null
        var currentScope: Scope? = rootScope
        while (currentScope != null) {
            for (variable in currentScope.variables) {
                if (variable.scopeStartIndex > startIndex) {
                    break
                }
                if (variable.scopeStartIndex <= startIndex &&
                    variable.scopeEndIndex >= endIndex &&
                    variable.name == name
                ) {
                    definition = variable
                }
            }
            currentScope = currentScope.childScopes.firstOrNull { scope ->
                scope.startIndex <= startIndex && scope.endIndex >= endIndex
            }
        }
        return definition
    }

}
