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
 ******************************************************************************/
/* Modified by Raj Dave (aka LazyRaj) */
package io.github.rosemoe.sora.lsp.utils

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticDetail
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticRegion
import io.github.rosemoe.sora.lsp.editor.LspEditor
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.TextRange
import io.github.rosemoe.sora.widget.CodeEditor
import org.eclipse.lsp4j.CompletionContext
import org.eclipse.lsp4j.CompletionParams
import org.eclipse.lsp4j.CompletionTriggerKind
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DiagnosticSeverity
import org.eclipse.lsp4j.DidChangeTextDocumentParams
import org.eclipse.lsp4j.DidCloseTextDocumentParams
import org.eclipse.lsp4j.DidOpenTextDocumentParams
import org.eclipse.lsp4j.DidSaveTextDocumentParams
import org.eclipse.lsp4j.DocumentDiagnosticParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.ServerCapabilities
import org.eclipse.lsp4j.TextDocumentContentChangeEvent
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.eclipse.lsp4j.TextDocumentItem
import org.eclipse.lsp4j.VersionedTextDocumentIdentifier
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private val versionMap = ConcurrentHashMap<FileUri, AtomicInteger>()
private val lastDiagnosticVersionMap = ConcurrentHashMap<FileUri, Int>()

fun FileUri.createDidCloseTextDocumentParams(): DidCloseTextDocumentParams {
    val params = DidCloseTextDocumentParams()
    params.textDocument = this.createTextDocumentIdentifier()
    return params
}

fun FileUri.createTextDocumentIdentifier(): TextDocumentIdentifier {
    val identifier = TextDocumentIdentifier()
    identifier.uri = this.toFileUri()
    return identifier
}

fun FileUri.createDidChangeTextDocumentParams(
    events: List<TextDocumentContentChangeEvent>
): DidChangeTextDocumentParams {
    val params = DidChangeTextDocumentParams()
    params.contentChanges = events
    params.textDocument = VersionedTextDocumentIdentifier(this.toFileUri(), getVersion(this))
    return params
}

fun FileUri.createTextDocumentContentChangeEvent(
    range: Range, text: String
): TextDocumentContentChangeEvent {
    return TextDocumentContentChangeEvent(range, text)
}

fun FileUri.createTextDocumentContentChangeEvent(
    text: String
): TextDocumentContentChangeEvent {
    return TextDocumentContentChangeEvent(text)
}

fun createRange(start: Position, end: Position): Range {
    return Range(start, end)
}

fun createRange(start: CharPosition, end: CharPosition): Range {
    return createRange(start.asLspPosition(), end.asLspPosition())
}

fun createPosition(line: Int, character: Int): Position {
    return Position(line, character)
}

val CharPosition.lspPosition: Position
    get() = Position(line, column)

fun CharPosition.asLspPosition(): Position = lspPosition

val Position.charPosition: CharPosition
    get() = CharPosition(line, character)

fun Position.asCharPosition(): CharPosition = charPosition

val TextRange.lspRange: Range
    get() = Range(start.asLspPosition(), end.asLspPosition())

fun TextRange.asLspRange(): Range = lspRange

val Range.textRange: TextRange
    get() = TextRange(start.asCharPosition(), end.asCharPosition())

fun Range.asTextRange(): TextRange = textRange

fun LspEditor.createDidOpenTextDocumentParams(): DidOpenTextDocumentParams {
    lastDiagnosticVersionMap.remove(this.uri)
    val snapshot = captureContentSnapshot()
    val params = DidOpenTextDocumentParams()
    params.textDocument = TextDocumentItem(
        this.uri.toFileUri(),
        this.languageId ?: this.fileExt,
        getVersion(this.uri),
        snapshot?.first ?: editorContent,
    )
    syncedContentVersion = snapshot?.second ?: captureDocumentVersion() ?: -1L
    return params
}

fun FileUri.createDocumentDiagnosticParams(): DocumentDiagnosticParams {
    return DocumentDiagnosticParams(this.createTextDocumentIdentifier())
}

fun FileUri.createCompletionParams(
    position: Position, context: CompletionContext
): CompletionParams {
    val params = CompletionParams()
    params.textDocument = this.createTextDocumentIdentifier()
    params.position = position
    params.context = context
    if (context.triggerKind == null) {
        context.triggerKind = if (context.triggerCharacter != null) {
            CompletionTriggerKind.TriggerCharacter
        } else {
            CompletionTriggerKind.Invoked
        }
    }
    return params
}


fun LspEditor.createDidSaveTextDocumentParams(): DidSaveTextDocumentParams {
    val params = DidSaveTextDocumentParams()
    params.textDocument = uri.createTextDocumentIdentifier()
    params.text = captureContentSnapshot()?.first ?: editorContent
    return params
}

fun Position.getIndex(editor: CodeEditor): Int {
    val maxLine = (editor.lineCount - 1).coerceAtLeast(0)
    val safeLine = line.coerceIn(0, maxLine)
    val maxCol = editor.text.getColumnCount(safeLine).coerceAtLeast(0)
    return editor.text.getCharIndex(safeLine, character.coerceIn(0, maxCol))
}

private fun Position.getValidIndexOrNull(editor: CodeEditor): Int? {
    if (line < 0 || line >= editor.lineCount) return null
    val columnCount = editor.text.getColumnCount(line)
    if (character < 0 || character > columnCount) return null
    return editor.text.getCharIndex(line, character)
}

internal fun List<Diagnostic>.transformToEditorDiagnostics(editor: CodeEditor): List<DiagnosticRegion> {
    val result = ArrayList<DiagnosticRegion>(size)
    var id = 0L
    for (diagnosticSource in this) {
        val range = diagnosticSource.range ?: continue
        val start = range.start ?: continue
        val end = range.end ?: continue
        val startIdx = start.getValidIndexOrNull(editor) ?: continue
        val endIdx = end.getValidIndexOrNull(editor) ?: continue
        if (endIdx < startIdx) continue
        val rawMessage = diagnosticSource.message
        val message = when {
            rawMessage == null -> ""
            rawMessage.isLeft -> rawMessage.left.orEmpty()
            else -> rawMessage.right?.value.orEmpty()
        }
        val severity = diagnosticSource.severity ?: DiagnosticSeverity.Error
        val diagnostic = DiagnosticRegion(
            startIdx,
            endIdx,
            severity.toEditorLevel(),
            id++,
            DiagnosticDetail(
                severity.name, message, null, diagnosticSource
            )
        )
        result.add(diagnostic)
    }
    return result
}

fun DiagnosticSeverity.toEditorLevel(): Short {
    return when (this) {
        DiagnosticSeverity.Hint, DiagnosticSeverity.Information -> DiagnosticRegion.SEVERITY_TYPO
        DiagnosticSeverity.Error -> DiagnosticRegion.SEVERITY_ERROR
        DiagnosticSeverity.Warning -> DiagnosticRegion.SEVERITY_WARNING
    }
}

private fun getVersion(fileUri: FileUri): Int {
    return versionMap.computeIfAbsent(fileUri) { AtomicInteger(0) }.incrementAndGet()
}

internal fun getCurrentVersion(fileUri: FileUri): Int {
    return versionMap[fileUri]?.get() ?: 0
}

internal fun LspEditor.captureContentSnapshot(): Pair<String, Long>? {
    val content = editor?.text ?: return null
    content.lock(false)
    try {
        val version = content.documentVersion
        val builder = StringBuilder(content.length)
        content.appendToStringBuilder(builder)
        return builder.toString() to version
    } finally {
        content.unlock(false)
    }
}

internal fun LspEditor.captureDocumentVersion(): Long? {
    val content = editor?.text ?: return null
    content.lock(false)
    return try {
        content.documentVersion
    } finally {
        content.unlock(false)
    }
}

internal fun getLastDiagnosticVersion(fileUri: FileUri): Int {
    return lastDiagnosticVersionMap[fileUri] ?: 0
}

internal fun recordDiagnosticVersion(fileUri: FileUri, version: Int) {
    lastDiagnosticVersionMap.merge(fileUri, version) { prev, next -> maxOf(prev, next) }
}

fun clearVersions(func: (FileUri) -> Boolean) {
    versionMap.keys.removeIf(func)
    lastDiagnosticVersionMap.keys.removeIf(func)
}

fun blendARGB(
    @ColorInt color1: Int, @ColorInt color2: Int,
    @FloatRange(from = 0.0, to = 1.0) ratio: Float
): Int {
    val inverseRatio = 1 - ratio
    val a = Color.alpha(color1) * inverseRatio + Color.alpha(color2) * ratio
    val r = Color.red(color1) * inverseRatio + Color.red(color2) * ratio
    val g = Color.green(color1) * inverseRatio + Color.green(color2) * ratio
    val b = Color.blue(color1) * inverseRatio + Color.blue(color2) * ratio
    return Color.argb(a.toInt(), r.toInt(), g.toInt(), b.toInt())
}

private inline fun <T> ServerCapabilities.setIfMissing(
    getter: ServerCapabilities.() -> T?,
    setter: ServerCapabilities.(T) -> Unit,
    value: T?
) {
    if (getter() == null && value != null) {
        setter(value)
    }
}

private inline fun <T> ServerCapabilities.setIfPresent(
    setter: ServerCapabilities.(T) -> Unit,
    value: T?
) {
    if (value != null) {
        setter(value)
    }
}

fun ServerCapabilities.merge(other: ServerCapabilities?) {
    if (other == null) {
        return
    }
    setIfMissing(ServerCapabilities::getPositionEncoding, ServerCapabilities::setPositionEncoding, other.getPositionEncoding())
    setIfMissing(ServerCapabilities::getTextDocumentSync, ServerCapabilities::setTextDocumentSync, other.getTextDocumentSync())
    setIfMissing(ServerCapabilities::getNotebookDocumentSync, ServerCapabilities::setNotebookDocumentSync, other.getNotebookDocumentSync())
    setIfMissing(ServerCapabilities::getHoverProvider, ServerCapabilities::setHoverProvider, other.getHoverProvider())
    setIfMissing(ServerCapabilities::getCompletionProvider, ServerCapabilities::setCompletionProvider, other.getCompletionProvider())
    setIfMissing(ServerCapabilities::getSignatureHelpProvider, ServerCapabilities::setSignatureHelpProvider, other.getSignatureHelpProvider())
    setIfMissing(ServerCapabilities::getDefinitionProvider, ServerCapabilities::setDefinitionProvider, other.getDefinitionProvider())
    setIfMissing(ServerCapabilities::getTypeDefinitionProvider, ServerCapabilities::setTypeDefinitionProvider, other.getTypeDefinitionProvider())
    setIfMissing(ServerCapabilities::getImplementationProvider, ServerCapabilities::setImplementationProvider, other.getImplementationProvider())
    setIfMissing(ServerCapabilities::getReferencesProvider, ServerCapabilities::setReferencesProvider, other.getReferencesProvider())
    setIfMissing(ServerCapabilities::getDocumentHighlightProvider, ServerCapabilities::setDocumentHighlightProvider, other.getDocumentHighlightProvider())
    setIfMissing(ServerCapabilities::getDocumentSymbolProvider, ServerCapabilities::setDocumentSymbolProvider, other.getDocumentSymbolProvider())
    setIfMissing(ServerCapabilities::getWorkspaceSymbolProvider, ServerCapabilities::setWorkspaceSymbolProvider, other.getWorkspaceSymbolProvider())
    setIfMissing(ServerCapabilities::getCodeActionProvider, ServerCapabilities::setCodeActionProvider, other.getCodeActionProvider())
    setIfMissing(ServerCapabilities::getCodeLensProvider, ServerCapabilities::setCodeLensProvider, other.getCodeLensProvider())
    setIfMissing(ServerCapabilities::getDocumentFormattingProvider, ServerCapabilities::setDocumentFormattingProvider, other.getDocumentFormattingProvider())
    setIfMissing(ServerCapabilities::getDocumentRangeFormattingProvider, ServerCapabilities::setDocumentRangeFormattingProvider, other.getDocumentRangeFormattingProvider())
    setIfMissing(ServerCapabilities::getDocumentOnTypeFormattingProvider, ServerCapabilities::setDocumentOnTypeFormattingProvider, other.getDocumentOnTypeFormattingProvider())
    setIfMissing(ServerCapabilities::getRenameProvider, ServerCapabilities::setRenameProvider, other.getRenameProvider())
    setIfMissing(ServerCapabilities::getDocumentLinkProvider, ServerCapabilities::setDocumentLinkProvider, other.getDocumentLinkProvider())
    setIfMissing(ServerCapabilities::getColorProvider, ServerCapabilities::setColorProvider, other.getColorProvider())
    setIfMissing(ServerCapabilities::getFoldingRangeProvider, ServerCapabilities::setFoldingRangeProvider, other.getFoldingRangeProvider())
    setIfMissing(ServerCapabilities::getDeclarationProvider, ServerCapabilities::setDeclarationProvider, other.getDeclarationProvider())
    setIfMissing(ServerCapabilities::getExecuteCommandProvider, ServerCapabilities::setExecuteCommandProvider, other.getExecuteCommandProvider())
    setIfMissing(ServerCapabilities::getWorkspace, ServerCapabilities::setWorkspace, other.getWorkspace())
    setIfMissing(ServerCapabilities::getTypeHierarchyProvider, ServerCapabilities::setTypeHierarchyProvider, other.getTypeHierarchyProvider())
    setIfMissing(ServerCapabilities::getCallHierarchyProvider, ServerCapabilities::setCallHierarchyProvider, other.getCallHierarchyProvider())
    setIfMissing(ServerCapabilities::getSelectionRangeProvider, ServerCapabilities::setSelectionRangeProvider, other.getSelectionRangeProvider())
    setIfMissing(ServerCapabilities::getLinkedEditingRangeProvider, ServerCapabilities::setLinkedEditingRangeProvider, other.getLinkedEditingRangeProvider())
    setIfMissing(ServerCapabilities::getSemanticTokensProvider, ServerCapabilities::setSemanticTokensProvider, other.getSemanticTokensProvider())
    setIfMissing(ServerCapabilities::getMonikerProvider, ServerCapabilities::setMonikerProvider, other.getMonikerProvider())
    setIfMissing(ServerCapabilities::getInlayHintProvider, ServerCapabilities::setInlayHintProvider, other.getInlayHintProvider())
    setIfMissing(ServerCapabilities::getInlineValueProvider, ServerCapabilities::setInlineValueProvider, other.getInlineValueProvider())
    setIfMissing(ServerCapabilities::getDiagnosticProvider, ServerCapabilities::setDiagnosticProvider, other.getDiagnosticProvider())
    setIfMissing(ServerCapabilities::getExperimental, ServerCapabilities::setExperimental, other.getExperimental())
}

fun ServerCapabilities.override(other: ServerCapabilities?) {
    if (other == null) {
        return
    }
    setIfPresent(ServerCapabilities::setPositionEncoding, other.getPositionEncoding())
    setIfPresent(ServerCapabilities::setTextDocumentSync, other.getTextDocumentSync())
    setIfPresent(ServerCapabilities::setNotebookDocumentSync, other.getNotebookDocumentSync())
    setIfPresent(ServerCapabilities::setHoverProvider, other.getHoverProvider())
    setIfPresent(ServerCapabilities::setCompletionProvider, other.getCompletionProvider())
    setIfPresent(ServerCapabilities::setSignatureHelpProvider, other.getSignatureHelpProvider())
    setIfPresent(ServerCapabilities::setDefinitionProvider, other.getDefinitionProvider())
    setIfPresent(ServerCapabilities::setTypeDefinitionProvider, other.getTypeDefinitionProvider())
    setIfPresent(ServerCapabilities::setImplementationProvider, other.getImplementationProvider())
    setIfPresent(ServerCapabilities::setReferencesProvider, other.getReferencesProvider())
    setIfPresent(ServerCapabilities::setDocumentHighlightProvider, other.getDocumentHighlightProvider())
    setIfPresent(ServerCapabilities::setDocumentSymbolProvider, other.getDocumentSymbolProvider())
    setIfPresent(ServerCapabilities::setWorkspaceSymbolProvider, other.getWorkspaceSymbolProvider())
    setIfPresent(ServerCapabilities::setCodeActionProvider, other.getCodeActionProvider())
    setIfPresent(ServerCapabilities::setCodeLensProvider, other.getCodeLensProvider())
    setIfPresent(ServerCapabilities::setDocumentFormattingProvider, other.getDocumentFormattingProvider())
    setIfPresent(ServerCapabilities::setDocumentRangeFormattingProvider, other.getDocumentRangeFormattingProvider())
    setIfPresent(ServerCapabilities::setDocumentOnTypeFormattingProvider, other.getDocumentOnTypeFormattingProvider())
    setIfPresent(ServerCapabilities::setRenameProvider, other.getRenameProvider())
    setIfPresent(ServerCapabilities::setDocumentLinkProvider, other.getDocumentLinkProvider())
    setIfPresent(ServerCapabilities::setColorProvider, other.getColorProvider())
    setIfPresent(ServerCapabilities::setFoldingRangeProvider, other.getFoldingRangeProvider())
    setIfPresent(ServerCapabilities::setDeclarationProvider, other.getDeclarationProvider())
    setIfPresent(ServerCapabilities::setExecuteCommandProvider, other.getExecuteCommandProvider())
    setIfPresent(ServerCapabilities::setWorkspace, other.getWorkspace())
    setIfPresent(ServerCapabilities::setTypeHierarchyProvider, other.getTypeHierarchyProvider())
    setIfPresent(ServerCapabilities::setCallHierarchyProvider, other.getCallHierarchyProvider())
    setIfPresent(ServerCapabilities::setSelectionRangeProvider, other.getSelectionRangeProvider())
    setIfPresent(ServerCapabilities::setLinkedEditingRangeProvider, other.getLinkedEditingRangeProvider())
    setIfPresent(ServerCapabilities::setSemanticTokensProvider, other.getSemanticTokensProvider())
    setIfPresent(ServerCapabilities::setMonikerProvider, other.getMonikerProvider())
    setIfPresent(ServerCapabilities::setInlayHintProvider, other.getInlayHintProvider())
    setIfPresent(ServerCapabilities::setInlineValueProvider, other.getInlineValueProvider())
    setIfPresent(ServerCapabilities::setDiagnosticProvider, other.getDiagnosticProvider())
    setIfPresent(ServerCapabilities::setExperimental, other.getExperimental())
}
