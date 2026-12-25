/*******************************************************************************
 *    sora-editor - the awesome code editor for Android
 *    https://github.com/Rosemoe/sora-editor
 *    Copyright (C) 2020-2025  Rosemoe
 *    Modified by Raj Dave (aka LazyRaj)
 *
 *     This library is free software; you can redistribute it and/or
 *     modify it under the terms of the GNU Lesser General Public
 *     License as published by the Free Software Foundation; either
 *     version 2.1 of the License, or (at your option) any later version.
 ******************************************************************************/

package io.github.rosemoe.sora.lsp.events.codelens

import io.github.rosemoe.sora.lsp.editor.LspEditor
import io.github.rosemoe.sora.lsp.events.AsyncEventListener
import io.github.rosemoe.sora.lsp.events.EventContext
import io.github.rosemoe.sora.lsp.events.EventType
import io.github.rosemoe.sora.lsp.events.getByClass
import io.github.rosemoe.sora.lsp.utils.createTextDocumentIdentifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.eclipse.lsp4j.CodeLens
import org.eclipse.lsp4j.CodeLensParams
import java.util.concurrent.CompletableFuture

/**
 * Fetches and resolves LSP CodeLens items (e.g. "1 usage", "Run", "Implementations") and
 * displays them inline via [LspEditor.showCodeLenses].
 */
class CodeLensEvent : AsyncEventListener() {

    override val eventName: String = EventType.codeLens

    @Volatile
    private var activeFuture: CompletableFuture<List<CodeLens>>? = null

    override suspend fun doHandleAsync(context: EventContext) = withContext(Dispatchers.IO) {
        val editor = context.getByClass<LspEditor>() ?: return@withContext
        val requestManager = editor.requestManager

        val params = CodeLensParams(editor.uri.createTextDocumentIdentifier())
        val future = requestManager.codeLens(params) ?: return@withContext
        activeFuture?.cancel(true)
        activeFuture = future

        val rawLenses = try {
            withTimeout(CODELENS_TIMEOUT_MS) {
                future.await()
            }
        } catch (e: Exception) {
            onException(context, e)
            return@withContext
        }

        if (rawLenses.isNullOrEmpty()) {
            editor.showCodeLenses(null)
            return@withContext
        }

        val resolved = ArrayList<CodeLens>(rawLenses.size.coerceAtMost(MAX_CODELENSES))
        for (lens in rawLenses) {
            if (resolved.size >= MAX_CODELENSES) break
            if (lens.command != null && !lens.command.title.isNullOrBlank()) {
                resolved.add(lens)
                continue
            }
            val resolveFuture = requestManager.resolveCodeLens(lens) ?: continue
            val resolvedLens = try {
                withTimeout(CODELENS_RESOLVE_TIMEOUT_MS) {
                    resolveFuture.await()
                }
            } catch (_: Exception) {
                null
            }
            if (resolvedLens?.command != null && !resolvedLens.command.title.isNullOrBlank()) {
                resolved.add(resolvedLens)
            }
        }

        editor.showCodeLenses(resolved.ifEmpty { null })
    }

    override fun dispose() {
        activeFuture?.cancel(true)
        activeFuture = null
    }

    private companion object {
        const val CODELENS_TIMEOUT_MS = 4_000L
        const val CODELENS_RESOLVE_TIMEOUT_MS = 2_000L
        const val MAX_CODELENSES = 40
    }
}

val EventType.codeLens: String
    get() = "textDocument/codeLens"
