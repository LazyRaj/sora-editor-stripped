/*******************************************************************************
 *    sora-editor - the awesome code editor for Android
 *    https://github.com/Rosemoe/sora-editor
 *    Copyright (C) 2020-2023  Rosemoe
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
 *
 *     Modified by Raj Dave (aka LazyRaj)
 ******************************************************************************/

package io.github.rosemoe.sora.lsp.editor

import android.os.Bundle
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.completion.CompletionCancelledException
import io.github.rosemoe.sora.lang.completion.CompletionItem
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.completion.createCompletionItemComparator
import io.github.rosemoe.sora.lang.completion.filterCompletionItems
import io.github.rosemoe.sora.lang.format.Formatter
import io.github.rosemoe.sora.lang.smartEnter.NewlineHandler
import io.github.rosemoe.sora.lsp.editor.completion.CompletionItemProvider
import io.github.rosemoe.sora.lsp.editor.completion.LspCompletionItem
import io.github.rosemoe.sora.lsp.editor.format.LspFormatter
import io.github.rosemoe.sora.lsp.events.EventType
import io.github.rosemoe.sora.lsp.events.completion.completion
import io.github.rosemoe.sora.lsp.events.document.DocumentChangeEvent
import io.github.rosemoe.sora.lsp.requests.Timeout
import io.github.rosemoe.sora.lsp.requests.Timeouts
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.widget.SymbolPairMatch
import kotlinx.coroutines.future.future
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds


class LspLanguage(var editor: LspEditor) : Language {

    private var _formatter: Formatter? = null

    var wrapperLanguage: Language? = null
    var completionItemProvider: CompletionItemProvider<*>

    init {
        _formatter = LspFormatter(this)
        completionItemProvider =
            CompletionItemProvider { completionItem, eventManager, prefixLength ->
                LspCompletionItem(
                    completionItem,
                    eventManager,
                    prefixLength
                )
            }
    }

    override val analyzeManager: AnalyzeManager
        get() = wrapperLanguage?.analyzeManager ?: EmptyLanguage.EmptyAnalyzeManager.INSTANCE

    override val interruptionLevel: Int
        get() = wrapperLanguage?.interruptionLevel ?: 0

    override fun requireAutoComplete(
        content: ContentReference,
        position: CharPosition,
        publisher: CompletionPublisher,
        extraArguments: Bundle
    ) {

        /* if (getEditor().hitTrigger(line)) {
            publisher.cancel();
            return;
        }*/

        if (!editor.isConnected) {
            return
        }

        val prefix = computePrefix(content, position)

        val prefixLength = prefix.length

        if (editor.eventManager.getEventListener<DocumentChangeEvent>() == null) return

        val completionList = ArrayList<CompletionItem>()

        val syncTimeoutMs = Timeout[Timeouts.WILLSAVE, editor].toLong()
        val serverResultCompletionItems =
            editor.coroutineScope.future {
                // Ensure the latest keystroke's didChange finishes before requesting completion.
                val pendingJob = editor.pendingDidChangeJob
                if (pendingJob != null && !pendingJob.isCompleted) {
                    withTimeoutOrNull(syncTimeoutMs.milliseconds) {
                        pendingJob.join()
                    }
                }
                editor.eventManager.emitAsync(EventType.completion, position)
                    .getOrNull<List<org.eclipse.lsp4j.CompletionItem>>("completion-items")
                    ?: emptyList()
            }

        try {
            serverResultCompletionItems
                .thenAccept { completions ->
                    completionList.ensureCapacity(completions.size)
                    completions.forEach { completionItem: org.eclipse.lsp4j.CompletionItem ->
                        completionList.add(
                            completionItemProvider.createCompletionItem(
                                completionItem,
                                editor.eventManager,
                                prefixLength
                            )
                        )
                    }
                }.exceptionally { throwable: Throwable ->
                    publisher.cancel()
                    throw CompletionCancelledException(throwable.message)
                }.get(Timeout[Timeouts.COMPLETION, editor].toLong(), TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            serverResultCompletionItems.cancel(true)
            throw CompletionCancelledException(e.message)
        }

        filterCompletionItems(content, position, completionList).let { filteredList ->
            publisher.updateThreshold = Int.MAX_VALUE
            publisher.setComparator(createCompletionItemComparator(filteredList))
            publisher.addItems(filteredList)
        }
    }

    // Stop at any non-identifier char so directives (#include), quotes, and operators filter cleanly.
    private fun computePrefix(text: ContentReference, position: CharPosition): String {
        val line = text.getLine(position.line)
        val end = position.column.coerceIn(0, line.length)
        var start = end
        while (start > 0) {
            val ch = line[start - 1]
            if (!(ch.isLetterOrDigit() || ch == '_')) {
                break
            }
            start--
        }
        return if (start < end) line.subSequence(start, end).toString() else ""
    }

    override fun getIndentAdvance(content: ContentReference, line: Int, column: Int): Int {
        return wrapperLanguage?.getIndentAdvance(content, line, column) ?: 0
    }

    override fun getIndentAdvance(
        content: ContentReference,
        line: Int,
        column: Int,
        spaceCountOnLine: Int,
        tabCountOnLine: Int,
    ): Int {
        return wrapperLanguage?.getIndentAdvance(
            content,
            line,
            column,
            spaceCountOnLine,
            tabCountOnLine,
        ) ?: 0
    }

    override fun useTab(): Boolean {
        return wrapperLanguage?.useTab() == true
    }

    override var formatter: Formatter
        get() = _formatter ?: wrapperLanguage?.formatter ?: EmptyLanguage.EmptyFormatter.INSTANCE
        set(value) {
            this._formatter = value
        }

    override val symbolPairs: SymbolPairMatch
        get() = wrapperLanguage?.symbolPairs ?: EmptyLanguage.EMPTY_SYMBOL_PAIRS

    override val newlineHandlers: Array<NewlineHandler>?
        get() = wrapperLanguage?.newlineHandlers ?: emptyArray()

    override fun destroy() {
        formatter.destroy()
        wrapperLanguage?.destroy()
    }


}

