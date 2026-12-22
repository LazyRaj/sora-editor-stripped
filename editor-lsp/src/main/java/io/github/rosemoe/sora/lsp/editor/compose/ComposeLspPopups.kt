/*******************************************************************************
 *    sora-editor - the awesome code editor for Android
 *    https://github.com/Rosemoe/sora-editor
 *    Copyright (C) 2020-2026  Rosemoe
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
 ******************************************************************************/

package io.github.rosemoe.sora.lsp.editor.compose

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.rosemoe.sora.lsp.editor.codeaction.CodeActionItem
import io.github.rosemoe.sora.lsp.editor.codeaction.CodeActionLayout
import io.github.rosemoe.sora.lsp.editor.codeaction.CodeActionWindow
import io.github.rosemoe.sora.lsp.editor.hover.HoverLayout
import io.github.rosemoe.sora.lsp.editor.hover.HoverWindow
import io.github.rosemoe.sora.lsp.editor.signature.SignatureHelpLayout
import io.github.rosemoe.sora.lsp.editor.signature.SignatureHelpWindow
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import org.eclipse.lsp4j.Hover
import org.eclipse.lsp4j.SignatureHelp
import java.lang.ref.WeakReference

private fun Context.findLifecycleOwner(): LifecycleOwner? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is LifecycleOwner) return current
        current = current.baseContext
    }
    return current as? LifecycleOwner
}

private fun Context.findSavedStateRegistryOwner(): SavedStateRegistryOwner? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is SavedStateRegistryOwner) return current
        current = current.baseContext
    }
    return current as? SavedStateRegistryOwner
}

private fun View.clearLspViewTreeOwners() {
    setViewTreeLifecycleOwner(null)
    setViewTreeSavedStateRegistryOwner(null)
    rootView?.takeIf { it !== this }?.let { root ->
        root.setViewTreeLifecycleOwner(null)
        root.setViewTreeSavedStateRegistryOwner(null)
    }
}

private fun View.attachLspViewTreeOwnersFrom(anchor: View?) {
    val anchorRef = WeakReference(anchor)

    fun apply(target: View) {
        val currentAnchor = anchorRef.get()
        val lifecycleOwner = currentAnchor?.findViewTreeLifecycleOwner()
            ?: currentAnchor?.context?.findLifecycleOwner()
            ?: target.context.findLifecycleOwner()
        val savedStateOwner = currentAnchor?.findViewTreeSavedStateRegistryOwner()
            ?: currentAnchor?.context?.findSavedStateRegistryOwner()
            ?: target.context.findSavedStateRegistryOwner()
        val root = target.rootView?.takeIf { it !== target }
        if (lifecycleOwner != null) {
            if (target.findViewTreeLifecycleOwner() !== lifecycleOwner) {
                target.setViewTreeLifecycleOwner(lifecycleOwner)
            }
            if (root != null && root.findViewTreeLifecycleOwner() !== lifecycleOwner) {
                root.setViewTreeLifecycleOwner(lifecycleOwner)
            }
        }
        if (savedStateOwner != null) {
            if (target.findViewTreeSavedStateRegistryOwner() !== savedStateOwner) {
                target.setViewTreeSavedStateRegistryOwner(savedStateOwner)
            }
            if (root != null && root.findViewTreeSavedStateRegistryOwner() !== savedStateOwner) {
                root.setViewTreeSavedStateRegistryOwner(savedStateOwner)
            }
        }
    }

    apply(this)

    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            apply(v)
        }

        override fun onViewDetachedFromWindow(v: View) {}
    })
}

private fun createPopupComposeView(
    context: Context,
    anchor: View?,
    parentCompositionContext: CompositionContext?,
    content: @Composable () -> Unit,
): ComposeView = ComposeView(context).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    if (parentCompositionContext != null) {
        setParentCompositionContext(parentCompositionContext)
    }
    attachLspViewTreeOwnersFrom(anchor)
    setContent(content)
}

/** Scope passed to a Compose-rendered LSP hover popup. */
interface LspHoverScope {
    val editor: CodeEditor
    val hover: Hover?
    val editorTextSizePx: Float
    fun dismiss()
}

/**
 * Compose-first implementation of [HoverLayout].
 *
 * Keeps [HoverWindow] lifecycle, positioning, and LSP triggering intact while delegating
 * rendering completely to Jetpack Compose.
 */
class ComposeHoverLayout(
    private var parentCompositionContext: CompositionContext? = null,
    content: @Composable (LspHoverScope) -> Unit,
) : HoverLayout {

    private var hostWindow: HoverWindow? = null
    private var composeView: ComposeView? = null
    private var currentHover by mutableStateOf<Hover?>(null)
    private var editorTextSizePx by mutableStateOf(0f)
    private var contentState by mutableStateOf(content)

    var content: @Composable (LspHoverScope) -> Unit
        get() = contentState
        set(value) {
            contentState = value
        }

    override fun attach(window: HoverWindow) {
        hostWindow = window
        editorTextSizePx = window.editor.textSizePx
    }

    override fun createView(inflater: LayoutInflater): View {
        val view = createPopupComposeView(
            context = inflater.context,
            anchor = hostWindow?.editor,
            parentCompositionContext = parentCompositionContext,
        ) {
            val scope = object : LspHoverScope {
                override val editor: CodeEditor get() = requireNotNull(hostWindow).editor
                override val hover: Hover? get() = currentHover
                override val editorTextSizePx: Float get() = this@ComposeHoverLayout.editorTextSizePx
                override fun dismiss() {
                    hostWindow?.dismiss()
                }
            }
            contentState(scope)
        }
        composeView = view
        return view
    }

    /** Drops Activity-scoped Compose and ViewTree references when the popup window detaches. */
    fun release() {
        composeView?.disposeComposition()
        composeView?.clearLspViewTreeOwners()
        composeView = null
        hostWindow = null
        parentCompositionContext = null
    }

    override fun applyColorScheme(colorScheme: EditorColorScheme, typeface: Typeface) {
        // Compose renders reactively from MaterialTheme / CompositionLocals.
    }

    override fun renderHover(hover: Hover) {
        currentHover = hover
    }

    override fun onTextSizeChanged(oldSize: Float, newSize: Float) {
        editorTextSizePx = newSize
    }
}

/** Scope passed to a Compose-rendered LSP signature help popup. */
interface LspSignatureHelpScope {
    val editor: CodeEditor
    val signatureHelp: SignatureHelp?
    val editorTextSizePx: Float
    fun dismiss()
}

/**
 * Compose-first implementation of [SignatureHelpLayout].
 */
class ComposeSignatureHelpLayout(
    private var parentCompositionContext: CompositionContext? = null,
    content: @Composable (LspSignatureHelpScope) -> Unit,
) : SignatureHelpLayout {

    private var hostWindow: SignatureHelpWindow? = null
    private var composeView: ComposeView? = null
    private var currentSignatureHelp by mutableStateOf<SignatureHelp?>(null)
    private var editorTextSizePx by mutableStateOf(0f)
    private var contentState by mutableStateOf(content)

    var content: @Composable (LspSignatureHelpScope) -> Unit
        get() = contentState
        set(value) {
            contentState = value
        }

    override fun attach(window: SignatureHelpWindow) {
        hostWindow = window
        editorTextSizePx = window.editor.textSizePx
    }

    override fun createView(inflater: LayoutInflater): View {
        val view = createPopupComposeView(
            context = inflater.context,
            anchor = hostWindow?.editor,
            parentCompositionContext = parentCompositionContext,
        ) {
            val scope = object : LspSignatureHelpScope {
                override val editor: CodeEditor get() = requireNotNull(hostWindow).editor
                override val signatureHelp: SignatureHelp? get() = currentSignatureHelp
                override val editorTextSizePx: Float get() = this@ComposeSignatureHelpLayout.editorTextSizePx
                override fun dismiss() {
                    hostWindow?.dismiss()
                }
            }
            contentState(scope)
        }
        composeView = view
        return view
    }

    /** Drops Activity-scoped Compose and ViewTree references when the popup window detaches. */
    fun release() {
        composeView?.disposeComposition()
        composeView?.clearLspViewTreeOwners()
        composeView = null
        hostWindow = null
        parentCompositionContext = null
    }

    override fun applyColorScheme(colorScheme: EditorColorScheme, typeface: Typeface) {
        // Compose renders reactively from MaterialTheme / CompositionLocals.
    }

    override fun renderSignatures(signatureHelp: SignatureHelp) {
        currentSignatureHelp = signatureHelp
    }

    override fun onTextSizeChanged(oldSize: Float, newSize: Float) {
        editorTextSizePx = newSize
    }
}

/** Scope passed to a Compose-rendered LSP code action popup. */
interface LspCodeActionScope {
    val editor: CodeEditor
    val actions: List<CodeActionItem>
    val editorTextSizePx: Float
    fun selectAction(item: CodeActionItem)
    fun dismiss()
}

/**
 * Compose-first implementation of [CodeActionLayout].
 */
class ComposeCodeActionLayout(
    private var parentCompositionContext: CompositionContext? = null,
    content: @Composable (LspCodeActionScope) -> Unit,
) : CodeActionLayout {

    private var hostWindow: CodeActionWindow? = null
    private var composeView: ComposeView? = null
    private var currentActions by mutableStateOf<List<CodeActionItem>>(emptyList())
    private var editorTextSizePx by mutableStateOf(0f)
    private var contentState by mutableStateOf(content)

    var content: @Composable (LspCodeActionScope) -> Unit
        get() = contentState
        set(value) {
            contentState = value
        }

    override fun attach(window: CodeActionWindow) {
        hostWindow = window
        editorTextSizePx = window.editor.textSizePx
    }

    override fun createView(inflater: LayoutInflater): View {
        val view = createPopupComposeView(
            context = inflater.context,
            anchor = hostWindow?.editor,
            parentCompositionContext = parentCompositionContext,
        ) {
            val scope = object : LspCodeActionScope {
                override val editor: CodeEditor get() = requireNotNull(hostWindow).editor
                override val actions: List<CodeActionItem> get() = currentActions
                override val editorTextSizePx: Float get() = this@ComposeCodeActionLayout.editorTextSizePx
                override fun selectAction(item: CodeActionItem) {
                    hostWindow?.onActionSelected(item)
                }

                override fun dismiss() {
                    hostWindow?.dismiss()
                }
            }
            contentState(scope)
        }
        composeView = view
        return view
    }

    /** Drops Activity-scoped Compose and ViewTree references when the popup window detaches. */
    fun release() {
        composeView?.disposeComposition()
        composeView?.clearLspViewTreeOwners()
        composeView = null
        hostWindow = null
        parentCompositionContext = null
    }

    override fun applyColorScheme(colorScheme: EditorColorScheme, typeface: Typeface) {
        // Compose renders reactively from MaterialTheme / CompositionLocals.
    }

    override fun renderActions(actions: List<CodeActionItem>) {
        currentActions = actions
    }

    override fun onTextSizeChanged(oldSize: Float, newSize: Float) {
        editorTextSizePx = newSize
    }
}
