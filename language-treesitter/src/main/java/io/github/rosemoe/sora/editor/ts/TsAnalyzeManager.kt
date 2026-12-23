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
 *
 *     Coroutines/Channel refactor by Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 ******************************************************************************/

package io.github.rosemoe.sora.editor.ts

import android.util.Log
import io.github.rosemoe.sora.editor.ts.binding.TSInputEdit
import io.github.rosemoe.sora.editor.ts.binding.TSParser
import io.github.rosemoe.sora.editor.ts.binding.TSQueryCursor
import io.github.rosemoe.sora.editor.ts.binding.TSTree
import io.github.rosemoe.sora.editor.ts.spans.DefaultSpanFactory
import io.github.rosemoe.sora.editor.ts.spans.TsSpanFactory
import io.github.rosemoe.sora.lang.analysis.StyleReceiver
import io.github.rosemoe.sora.lang.styling.CodeBlock
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.util.BaseAnalyzeManager
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.ContentReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coroutine- and Channel-based incremental tree-sitter analyze manager.
 *
 * Improvements over upstream `TsAnalyzeManager`:
 * - Uses structured concurrency ([CoroutineScope] + [Channel]) instead of raw `Thread` / `LinkedBlockingQueue` / `android.os.Message`.
 * - Coalesces bursts of queued edits before invoking native re-parsing for significantly better typing/paste performance.
 * - Supports cooperative cancellation via tree-sitter progress callbacks during long parses and queries.
 * - Uses UTF-16LE parsing directly from JVM/Kotlin strings with zero UTF-8 transcoding.
 *
 * @author Rosemoe
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
open class TsAnalyzeManager(
    val languageSpec: TsLanguageSpec,
    var theme: TsTheme,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)
) : BaseAnalyzeManager() {

    val currentReceiver: StyleReceiver?
        get() = receiver
    val reference: ContentReference?
        get() = contentRef

    var spanFactory: TsSpanFactory = DefaultSpanFactory()

    open var styles = Styles()

    private var scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher)
    private var workerJob: Job? = null
    private var eventChannel: Channel<AnalysisEvent>? = null

    private fun ensureScope(): CoroutineScope {
        val current = scope
        if (current.isActive) return current
        return CoroutineScope(SupervisorJob() + dispatcher).also { scope = it }
    }

    fun updateTheme(theme: TsTheme) {
        this.theme = theme
        val spans = styles.spans
        if (spans is LineSpansGenerator) {
            spans.theme = theme
        }
    }

    override fun insert(start: CharPosition, end: CharPosition, insertedContent: CharSequence) {
        val edit = newTSInputEdit(start, start, end)
        eventChannel?.trySend(
            AnalysisEvent.Modify(
                start = start.index,
                end = end.index,
                tsEdit = edit,
                insertedText = insertedContent.toString()
            )
        )
        (styles.spans as? LineSpansGenerator)?.apply {
            reference?.let { lineCount = it.lineCount }
            safeTree.accessTreeIfAvailable {
                it.edit(edit)
            }
        }
    }

    override fun delete(start: CharPosition, end: CharPosition, deletedContent: CharSequence) {
        val edit = newTSInputEdit(start, end, start)
        eventChannel?.trySend(
            AnalysisEvent.Modify(
                start = start.index,
                end = end.index,
                tsEdit = edit,
                insertedText = null
            )
        )
        (styles.spans as? LineSpansGenerator)?.apply {
            reference?.let { lineCount = it.lineCount }
            safeTree.accessTreeIfAvailable {
                it.edit(edit)
            }
        }
    }

    override fun rerun() {
        destroyPreviousRes()
        styles = Styles()
        val initText = reference?.reference?.toString() ?: ""
        val channel = Channel<AnalysisEvent>(Channel.UNLIMITED)
        eventChannel = channel
        channel.trySend(AnalysisEvent.Init(initText))
        workerJob = ensureScope().launch {
            runWorker(channel)
        }
    }

    override fun destroy() {
        destroyPreviousRes()
        scope.cancel()
        spanFactory.close()
        super.destroy()
    }

    protected fun destroyPreviousRes() {
        eventChannel?.close()
        eventChannel = null
        workerJob?.cancel()
        workerJob = null

        val spans = styles.spans
        styles.spans = null
        if (spans is LineSpansGenerator) {
            spans.safeTree.close()
        }
    }

    private suspend fun CoroutineScope.runWorker(channel: Channel<AnalysisEvent>) {
        val parser = TSParser()
        val localText = StringBuilder()
        var tree: TSTree? = null
        var stylesRef = styles

        try {
            parser.language = languageSpec.language

            for (firstEvent in channel) {
                if (!isActive || languageSpec.closed) break

                when (firstEvent) {
                    is AnalysisEvent.Init -> {
                        localText.setLength(0)
                        localText.append(firstEvent.text)
                        val oldTree = tree
                        tree = parser.parseStringUtf16(localText.toString(), oldTree = null)
                        oldTree?.close()
                    }

                    is AnalysisEvent.Modify -> {
                        applyEdit(firstEvent, localText, tree)
                        // Coalesce any additional edits already buffered in the channel
                        while (true) {
                            val next = channel.tryReceive().getOrNull() ?: break
                            when (next) {
                                is AnalysisEvent.Init -> {
                                    localText.setLength(0)
                                    localText.append(next.text)
                                    tree?.close()
                                    tree = null
                                }

                                is AnalysisEvent.Modify -> {
                                    applyEdit(next, localText, tree)
                                }
                            }
                        }
                        if (!isActive || languageSpec.closed) break
                        val oldTree = tree
                        tree = parser.parseStringUtf16(localText.toString(), oldTree = oldTree)
                        oldTree?.close()
                    }
                }

                val currentTree = tree ?: continue
                if (!isActive || languageSpec.closed) break

                stylesRef = updateStyles(
                    currentTree = currentTree,
                    localText = localText,
                    previousStyles = stylesRef,
                    isCanceled = { !isActive || languageSpec.closed }
                )
            }
        } catch (_: CancellationException) {
            // Normal cancellation
        } catch (_: TsScopedVariables.AnalysisCanceledException) {
            // Cooperative query cancellation
        } catch (e: Exception) {
            Log.w(TAG, "Tree-sitter worker exited with an error", e)
        } finally {
            tree?.close()
            parser.close()
        }
    }

    private fun applyEdit(event: AnalysisEvent.Modify, localText: StringBuilder, tree: TSTree?) {
        tree?.edit(event.tsEdit)
        val newText = event.insertedText
        if (newText == null) {
            val safeStart = event.start.coerceIn(0, localText.length)
            val safeEnd = event.end.coerceIn(safeStart, localText.length)
            localText.delete(safeStart, safeEnd)
        } else {
            val safeStart = event.start.coerceIn(0, localText.length)
            if (safeStart == localText.length) {
                localText.append(newText)
            } else {
                localText.insert(safeStart, newText)
            }
        }
    }

    private fun updateStyles(
        currentTree: TSTree,
        localText: CharSequence,
        previousStyles: Styles,
        isCanceled: () -> Boolean
    ): Styles {
        val ref = reference ?: return previousStyles
        val scopedVariables = TsScopedVariables(
            tree = currentTree,
            text = localText,
            spec = languageSpec,
            cancellationToken = isCanceled
        )
        if (isCanceled()) return previousStyles

        val copiedTree = currentTree.copy()
        val safeTree = SafeTsTree(copiedTree)
        val oldSpans = previousStyles.spans
        val newStyles = Styles()
        newStyles.spans = LineSpansGenerator(
            safeTree = safeTree,
            lineCount = ref.lineCount,
            content = ref.reference,
            theme = theme,
            languageSpec = languageSpec,
            scopedVariables = scopedVariables,
            spanFactory = spanFactory
        )

        updateCodeBlocks(currentTree, localText, newStyles, isCanceled)
        if (isCanceled()) {
            safeTree.close()
            return previousStyles
        }

        styles = newStyles
        currentReceiver?.setStyles(this, newStyles)
        currentReceiver?.updateBracketProvider(this, TsBracketPairs(safeTree, languageSpec))

        if (oldSpans is LineSpansGenerator) {
            oldSpans.safeTree.close()
        }
        return newStyles
    }

    private fun updateCodeBlocks(
        tree: TSTree,
        localText: CharSequence,
        targetStyles: Styles,
        isCanceled: () -> Boolean
    ) {
        val blocksQuery = languageSpec.blocksQuery
        if (blocksQuery.isClosed || blocksQuery.patternCount == 0) {
            return
        }
        val blocks = LinkedHashSet<CodeBlock>()
        TSQueryCursor().use { cursor ->
            cursor.exec(blocksQuery, tree.rootNode) { isCanceled() }
            var match = cursor.nextMatch()
            while (match != null && !isCanceled()) {
                if (languageSpec.blocksPredicator.doPredicate(
                        languageSpec.predicates,
                        localText,
                        match
                    )
                ) {
                    for (capture in match.captures) {
                        var node = capture.node
                        val start = node.startPoint
                        val end = if (blocksQuery.captureNameForId(capture.index).endsWith(".marked")) {
                            while (node.childCount > 0) {
                                node = node.getChild(node.childCount - 1) ?: break
                            }
                            node.startPoint
                        } else {
                            node.endPoint
                        }
                        if (end.row - start.row > 1) {
                            blocks.add(
                                CodeBlock().apply {
                                    startLine = start.row
                                    startColumn = start.column / 2
                                    endLine = end.row
                                    endColumn = end.column / 2
                                }
                            )
                        }
                    }
                }
                match = cursor.nextMatch()
            }
        }
        targetStyles.blocks = ArrayList(blocks)
        targetStyles.finishBuilding()
    }

    sealed class AnalysisEvent {
        class Init(val text: String) : AnalysisEvent()
        class Modify(
            val start: Int,
            val end: Int,
            val tsEdit: TSInputEdit,
            /** null for deletion */
            val insertedText: String?
        ) : AnalysisEvent()
    }

    companion object {
        private const val TAG = "TsAnalyzeManager"
    }
}
