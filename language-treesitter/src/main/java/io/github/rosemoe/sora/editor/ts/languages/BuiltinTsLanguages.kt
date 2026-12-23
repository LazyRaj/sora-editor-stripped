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
 *     Author: Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 ******************************************************************************/

package io.github.rosemoe.sora.editor.ts.languages

import android.content.Context
import android.os.Bundle
import io.github.rosemoe.sora.editor.ts.TsLanguage
import io.github.rosemoe.sora.editor.ts.TsLanguageSpec
import io.github.rosemoe.sora.editor.ts.TsThemeBuilder
import io.github.rosemoe.sora.editor.ts.binding.TSLanguageCache
import io.github.rosemoe.sora.editor.ts.grammars.TSGrammars
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.widget.SymbolPairMatch

/**
 * Factory for the default bundled tree-sitter languages shipped with `language-treesitter`:
 * **Python**, **Rust**, **C**, and **C++**.
 *
 * Each language includes `highlights.scm`, `blocks.scm`, and `brackets.scm` in
 * `assets/treesitter/<id>/` and enables auto-closing symbol pairs.
 *
 * Works seamlessly alongside `editor-lsp`:
 * ```kotlin
 * val tsLang = BuiltinTsLanguages.createRust(context)
 * lspEditor.wrapperLanguage = tsLang
 * ```
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
object BuiltinTsLanguages {

    /** Canonical IDs of all default languages bundled with `language-treesitter`. */
    val supportedLanguages: Array<String> = arrayOf(
        "python", "rust", "c", "cpp",
        "toml", "markdown", "cmake", "json", "make", "yaml",
        "kotlin", "java", "javascript", "typescript", "tsx",
        "bash", "html", "css", "go", "sql", "xml", "dtd", "ini"
    )

    /** Extension-to-language-ID mapping for all default bundled languages and their alternate names. */
    val supportedExtensionMap: Map<String, String> = mapOf(
        // Python
        "py" to "python",
        "pyi" to "python",
        "pyw" to "python",
        "python" to "python",
        // Rust
        "rs" to "rust",
        "rust" to "rust",
        // C
        "c" to "c",
        "h" to "c",
        // C++
        "cpp" to "cpp",
        "cc" to "cpp",
        "cxx" to "cpp",
        "hpp" to "cpp",
        "hh" to "cpp",
        "hxx" to "cpp",
        "c++" to "cpp",
        "h++" to "cpp",
        // TOML
        "toml" to "toml",
        // Markdown
        "md" to "markdown",
        "markdown" to "markdown",
        "mdown" to "markdown",
        "mkd" to "markdown",
        // CMake
        "cmake" to "cmake",
        // JSON
        "json" to "json",
        "jsonc" to "json",
        "json5" to "json",
        // Make
        "mk" to "make",
        "makefile" to "make",
        "make" to "make",
        "mak" to "make",
        // YAML
        "yaml" to "yaml",
        "yml" to "yaml",
        // Kotlin
        "kt" to "kotlin",
        "kts" to "kotlin",
        "ktm" to "kotlin",
        "kotlin" to "kotlin",
        // Java
        "java" to "java",
        "jav" to "java",
        // JavaScript
        "js" to "javascript",
        "mjs" to "javascript",
        "cjs" to "javascript",
        "jsx" to "javascript",
        "javascript" to "javascript",
        // TypeScript & TSX
        "ts" to "typescript",
        "mts" to "typescript",
        "cts" to "typescript",
        "typescript" to "typescript",
        "tsx" to "tsx",
        // Bash / Shell
        "sh" to "bash",
        "bash" to "bash",
        "zsh" to "bash",
        "ksh" to "bash",
        "shell" to "bash",
        // HTML
        "html" to "html",
        "htm" to "html",
        "xhtml" to "html",
        "shtml" to "html",
        // CSS
        "css" to "css",
        "scss" to "css",
        "less" to "css",
        // Go
        "go" to "go",
        "golang" to "go",
        // SQL
        "sql" to "sql",
        "ddl" to "sql",
        "dml" to "sql",
        "pgsql" to "sql",
        "mysql" to "sql",
        "sqlite" to "sql",
        // XML & DTD
        "xml" to "xml",
        "xsd" to "xml",
        "xsl" to "xml",
        "xslt" to "xml",
        "svg" to "xml",
        "plist" to "xml",
        "dtd" to "dtd",
        // INI / Config
        "ini" to "ini",
        "cfg" to "ini",
        "conf" to "ini",
        "config" to "ini",
        "properties" to "ini",
        "env" to "ini"
    )

    /** All file extensions handled by [supportedLanguages] (without leading dot). */
    val supportedExtensions: Array<String> = supportedExtensionMap.keys.toTypedArray()

    /** Returns `true` if [id] is one of [supportedLanguages]. */
    fun supportsLanguage(id: String): Boolean =
        id.lowercase().replace('-', '_') in supportedLanguages

    /** Returns `true` if [extension] (with or without leading dot) maps to a bundled language. */
    fun supportsExtension(extension: String): Boolean =
        extension.trimStart('.').lowercase() in supportedExtensionMap

    /** Resolves a language ID from a file name (handling special names like `CMakeLists.txt`, `Makefile`, `.bashrc`, `.gitconfig`). */
    fun languageIdForFileName(fileName: String): String? {
        if (fileName.equals("CMakeLists.txt", ignoreCase = true) ||
            fileName.equals("CMakeCache.txt", ignoreCase = true)
        ) {
            return "cmake"
        }
        if ((fileName.startsWith("Makefile", ignoreCase = true) &&
                    !fileName.endsWith("cmake", ignoreCase = true)) ||
            fileName.equals("GNUmakefile", ignoreCase = true)
        ) {
            return "make"
        }
        when (fileName.lowercase()) {
            ".bashrc", ".bash_profile", ".bash_logout", ".bash_aliases",
            ".zshrc", ".zprofile", ".profile", ".shrc" -> return "bash"
            ".gitconfig", ".editorconfig", ".npmrc", ".pypirc" -> return "ini"
            ".env", ".env.local", ".env.development", ".env.production" -> return "ini"
        }
        val dot = fileName.lastIndexOf('.')
        if (dot >= 0 && dot < fileName.length - 1) {
            return supportedExtensionMap[fileName.substring(dot + 1).lowercase()]
        }
        return null
    }

    private fun readAssetOrEmpty(context: Context, path: String): String =
        runCatching {
            context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")

    fun create(
        context: Context,
        id: String,
        useTab: Boolean = false,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage {
        val normalized = id.lowercase().replace('-', '_')
        val grammar = TSGrammars.byName(normalized)
            ?: throw IllegalArgumentException("Grammar '$id' is not bundled in TSGrammars")

        val language = TSLanguageCache.get(normalized)
            ?: grammar.createLanguage().also { TSLanguageCache.cache(normalized, it) }

        val assetDir = "treesitter/$normalized"
        val spec = TsLanguageSpec(
            language = language,
            highlightScmSource = readAssetOrEmpty(context, "$assetDir/highlights.scm"),
            codeBlocksScmSource = readAssetOrEmpty(context, "$assetDir/blocks.scm"),
            bracketsScmSource = readAssetOrEmpty(context, "$assetDir/brackets.scm"),
            localsScmSource = readAssetOrEmpty(context, "$assetDir/locals.scm")
        )

        val pairs = BuiltinTsConfig.symbolPairsFor(normalized)
        val snippets = BuiltinTsConfig.snippetsFor(normalized)

        return object : TsLanguage(spec, tab = useTab, themeDescription = themeDescription) {
            override val symbolPairs: SymbolPairMatch = pairs

            override fun requireAutoComplete(
                content: ContentReference,
                position: CharPosition,
                publisher: CompletionPublisher,
                extraArguments: Bundle
            ) {
                BuiltinTsConfig.publishSnippets(snippets, content, position, publisher)
            }
        }
    }

    fun createPython(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "python", useTab = false, themeDescription = themeDescription)

    fun createRust(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "rust", useTab = false, themeDescription = themeDescription)

    fun createC(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "c", useTab = false, themeDescription = themeDescription)

    fun createCpp(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "cpp", useTab = false, themeDescription = themeDescription)

    fun createToml(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "toml", useTab = false, themeDescription = themeDescription)

    fun createMarkdown(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "markdown", useTab = false, themeDescription = themeDescription)

    fun createCMake(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "cmake", useTab = false, themeDescription = themeDescription)

    fun createJson(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "json", useTab = false, themeDescription = themeDescription)

    fun createMake(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "make", useTab = true, themeDescription = themeDescription)

    fun createYaml(
        context: Context,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage = create(context, "yaml", useTab = false, themeDescription = themeDescription)

    /**
     * Create a bundled [TsLanguage] by file name (handles `CMakeLists.txt`, `Makefile`, etc.
     * as well as standard extensions), or return `null` if unsupported.
     */
    fun forFileName(
        context: Context,
        fileName: String,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage? {
        val id = languageIdForFileName(fileName) ?: return null
        return create(context, id, useTab = (id == "make"), themeDescription = themeDescription)
    }

    /**
     * Create a bundled [TsLanguage] by file extension (e.g. `"py"`, `"rs"`, `"c"`, `"cpp"`),
     * or return `null` if the extension is not one of the default bundled languages.
     */
    fun forFileExtension(
        context: Context,
        extension: String,
        themeDescription: TsThemeBuilder.() -> Unit = { applyDefaultTheme() }
    ): TsLanguage? {
        val id = supportedExtensionMap[extension.trimStart('.').lowercase()] ?: return null
        return create(context, id, useTab = (id == "make"), themeDescription = themeDescription)
    }
}
