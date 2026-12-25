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

package io.github.rosemoe.sora.lsp.editor.event

import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.EventReceiver
import io.github.rosemoe.sora.event.Unsubscribe
import io.github.rosemoe.sora.lsp.editor.LspEditor
import io.github.rosemoe.sora.lsp.editor.requestCodeLens
import io.github.rosemoe.sora.lsp.editor.requestDocumentColor
import io.github.rosemoe.sora.lsp.editor.requestInlayHint
import io.github.rosemoe.sora.lsp.events.EventType
import io.github.rosemoe.sora.lsp.events.diagnostics.queryDocumentDiagnostics
import io.github.rosemoe.sora.lsp.events.document.documentChange
import io.github.rosemoe.sora.lsp.events.highlight.DocumentHighlightEvent
import io.github.rosemoe.sora.lsp.events.highlight.documentHighlight
import io.github.rosemoe.sora.lsp.events.hover.hover
import io.github.rosemoe.sora.lsp.events.signature.signatureHelp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.eclipse.lsp4j.DocumentDiagnosticReport
import java.util.concurrent.atomic.AtomicLong

private const val DIAGNOSTIC_QUERY_SOURCE = "sora.lsp.query"


class LspEditorContentChangeEvent(private val editor: LspEditor) :
    EventReceiver<ContentChangeEvent> {

    @Volatile
    private var pendingDidChangeJob: Job? = null
    @Volatile
    private var pendingDiagnosticsJob: Job? = null
    @Volatile
    private var pendingVisualJob: Job? = null
    private val changeSequence = AtomicLong(0L)

    override fun onReceive(event: ContentChangeEvent, unsubscribe: Unsubscribe) {
        if (!editor.isConnected) {
            return
        }

        val editStart = minOf(event.changeStart.index, event.changeEnd.index)
        val editEnd = maxOf(event.changeStart.index, event.changeEnd.index)
        editor.uiDelegate.clearDiagnosticsInRange(editStart, editEnd)

        // Strictly serialize ONLY textDocument/didChange in FIFO keystroke order so slow
        // follow-up queries (hover, inlay hints, diagnostics) never block subsequent edits
        // or completion requests.
        val previousDidChange = pendingDidChangeJob
        val seq = changeSequence.incrementAndGet()
        val didChangeJob = editor.coroutineScope.launch(Dispatchers.IO) {
            previousDidChange?.join()
            editor.eventManager.emitAsync(EventType.documentChange, event)
        }
        pendingDidChangeJob = didChangeJob
        editor.pendingDidChangeJob = didChangeJob

        // Cancel stale pending timers so rapid typing doesn't pile up suspended coroutines.
        pendingDiagnosticsJob?.cancel()
        pendingDiagnosticsJob = editor.coroutineScope.launch(Dispatchers.IO) {
            didChangeJob.join()
            delay(60L)
            if (changeSequence.get() != seq) {
                return@launch
            }

            val diagnostics =
                editor.eventManager.emitAsync(EventType.queryDocumentDiagnostics)
                    .getOrNull<DocumentDiagnosticReport>("diagnostics") ?: return@launch

            if (diagnostics.isRelatedUnchangedDocumentDiagnosticReport) {
                return@launch
            }

            if (changeSequence.get() != seq) {
                return@launch
            }

            if (diagnostics.isRelatedFullDocumentDiagnosticReport) {
                val diagnosticsContainer = editor.project.diagnosticsContainer
                val fileUri = editor.uri
                diagnosticsContainer.setDiagnostics(fileUri, diagnostics.left.items)
                editor.onDiagnosticsUpdate()
            }
        }

        pendingVisualJob?.cancel()
        pendingVisualJob = editor.coroutineScope.launch(Dispatchers.IO) {
            didChangeJob.join()
            if (changeSequence.get() != seq) {
                return@launch
            }

            if (editor.hitReTrigger(event.changedText)) {
                editor.showSignatureHelp(null)
            } else {
                editor.eventManager.emitAsync(EventType.signatureHelp, event.changeStart)
            }

            // Debounce heavier visual queries so fast typing doesn't spam content-modified errors.
            delay(100L)
            if (changeSequence.get() != seq) {
                return@launch
            }

            editor.eventManager.emitAsync(EventType.hover, event.changeStart)

            editor.eventManager.emitAsync(EventType.documentHighlight) {
                put(
                    DocumentHighlightEvent.DocumentHighlightRequest(event.changeStart)
                )
            }

            // request inlay hint
            editor.requestInlayHint(event.changeStart)
            editor.requestCodeLens()
            editor.requestDocumentColor()
        }
    }
}

