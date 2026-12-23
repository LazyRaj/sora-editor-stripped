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

import io.github.rosemoe.sora.lang.completion.CompletionHelper
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.completion.SimpleSnippetCompletionItem
import io.github.rosemoe.sora.lang.completion.SnippetDescription
import io.github.rosemoe.sora.lang.completion.snippet.CodeSnippet
import io.github.rosemoe.sora.lang.completion.snippet.parser.CodeSnippetParser
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.widget.SymbolPairMatch

/**
 * Built-in brackets/symbol pairs and code snippets for Python, Rust, C, and C++.
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
object BuiltinTsConfig {

    data class SnippetEntry(
        val label: String,
        val description: String,
        val template: String
    ) {
        val parsed: CodeSnippet by lazy { CodeSnippetParser.parse(template) }
    }

    fun symbolPairsFor(id: String): SymbolPairMatch = SymbolPairMatch.DefaultSymbolPairs().apply {
        when (id) {
            "python" -> {
                putPair("\"\"\"", SymbolPairMatch.SymbolPair("\"\"\"", "\"\"\""))
                putPair("'''", SymbolPairMatch.SymbolPair("'''", "'''"))
            }

            "rust", "cpp" -> {
                putPair("<", SymbolPairMatch.SymbolPair("<", ">"))
                putPair("/*", SymbolPairMatch.SymbolPair("/*", "*/"))
            }

            "c" -> {
                putPair("/*", SymbolPairMatch.SymbolPair("/*", "*/"))
            }
        }
    }

    fun snippetsFor(id: String): List<SnippetEntry> = when (id) {
        "python" -> pythonSnippets
        "rust" -> rustSnippets
        "c" -> cSnippets
        "cpp" -> cppSnippets
        else -> emptyList()
    }

    fun publishSnippets(
        snippets: List<SnippetEntry>,
        content: ContentReference,
        position: CharPosition,
        publisher: CompletionPublisher
    ) {
        if (snippets.isEmpty()) return
        val prefix = CompletionHelper.computePrefix(content, position) { ch ->
            ch.isLetterOrDigit() || ch == '_'
        }
        for (entry in snippets) {
            if (prefix.isEmpty() || entry.label.startsWith(prefix, ignoreCase = true)) {
                publisher.addItem(
                    SimpleSnippetCompletionItem(
                        entry.label,
                        entry.description,
                        SnippetDescription(prefix.length, entry.parsed)
                    )
                )
            }
        }
    }

    val pythonSnippets = listOf(
        SnippetEntry("def", "Function definition", "def \${1:name}(\${2:args}):\n    \${0:pass}"),
        SnippetEntry("class", "Class definition", "class \${1:Name}:\n    def __init__(self\${2:, args}):\n        \${0:pass}"),
        SnippetEntry("if", "If statement", "if \${1:condition}:\n    \${0:pass}"),
        SnippetEntry("ifelse", "If/else statement", "if \${1:condition}:\n    \${2:pass}\nelse:\n    \${0:pass}"),
        SnippetEntry("for", "For loop", "for \${1:item} in \${2:iterable}:\n    \${0:pass}"),
        SnippetEntry("while", "While loop", "while \${1:condition}:\n    \${0:pass}"),
        SnippetEntry("try", "Try/except block", "try:\n    \${1:pass}\nexcept \${2:Exception} as \${3:e}:\n    \${0:pass}"),
        SnippetEntry("with", "Context manager", "with \${1:expr} as \${2:var}:\n    \${0:pass}"),
        SnippetEntry("main", "Entrypoint guard", "if __name__ == \"__main__\":\n    \${0:main()}")
    )

    val rustSnippets = listOf(
        SnippetEntry("fn", "Function definition", "fn \${1:name}(\${2:args}) -> \${3:()} {\n    \${0}\n}"),
        SnippetEntry("main", "Main function", "fn main() {\n    \${0}\n}"),
        SnippetEntry("struct", "Struct definition", "struct \${1:Name} {\n    \${0}\n}"),
        SnippetEntry("enum", "Enum definition", "enum \${1:Name} {\n    \${0}\n}"),
        SnippetEntry("impl", "Impl block", "impl \${1:Type} {\n    \${0}\n}"),
        SnippetEntry("match", "Match expression", "match \${1:value} {\n    \${2:_} => \${0:()},\n}"),
        SnippetEntry("for", "For loop", "for \${1:item} in \${2:iter} {\n    \${0}\n}"),
        SnippetEntry("if", "If statement", "if \${1:condition} {\n    \${0}\n}"),
        SnippetEntry("println", "Print line macro", "println!(\"\${1:{}}\", \${0});"),
        SnippetEntry("test", "Unit test function", "#[test]\nfn \${1:test_name}() {\n    \${0}\n}")
    )

    val cSnippets = listOf(
        SnippetEntry("main", "Main function", "int main(int argc, char **argv) {\n    \${0}\n    return 0;\n}"),
        SnippetEntry("include", "Include header", "#include <\${1:stdio.h}>\$0"),
        SnippetEntry("struct", "Struct definition", "typedef struct {\n    \${0}\n} \${1:Name};"),
        SnippetEntry("for", "For loop", "for (int \${1:i} = 0; \${1:i} < \${2:n}; ++\${1:i}) {\n    \${0}\n}"),
        SnippetEntry("if", "If statement", "if (\${1:condition}) {\n    \${0}\n}"),
        SnippetEntry("ifelse", "If/else statement", "if (\${1:condition}) {\n    \${2}\n} else {\n    \${0}\n}"),
        SnippetEntry("while", "While loop", "while (\${1:condition}) {\n    \${0}\n}"),
        SnippetEntry("switch", "Switch statement", "switch (\${1:expr}) {\n    case \${2:val}:\n        \${0}\n        break;\n    default:\n        break;\n}"),
        SnippetEntry("printf", "Print formatted", "printf(\"\${1:%s}\\n\", \${0});")
    )

    val cppSnippets = listOf(
        SnippetEntry("main", "Main function", "int main(int argc, char **argv) {\n    \${0}\n    return 0;\n}"),
        SnippetEntry("include", "Include header", "#include <\${1:iostream}>\$0"),
        SnippetEntry("class", "Class definition", "class \${1:Name} {\npublic:\n    \${1:Name}() = default;\n    \${0}\n};"),
        SnippetEntry("struct", "Struct definition", "struct \${1:Name} {\n    \${0}\n};"),
        SnippetEntry("ns", "Namespace block", "namespace \${1:name} {\n\${0}\n} // namespace \${1:name}"),
        SnippetEntry("for", "For loop", "for (size_t \${1:i} = 0; \${1:i} < \${2:n}; ++\${1:i}) {\n    \${0}\n}"),
        SnippetEntry("forr", "Range-based for loop", "for (const auto &\${1:item} : \${2:container}) {\n    \${0}\n}"),
        SnippetEntry("if", "If statement", "if (\${1:condition}) {\n    \${0}\n}"),
        SnippetEntry("ifelse", "If/else statement", "if (\${1:condition}) {\n    \${2}\n} else {\n    \${0}\n}"),
        SnippetEntry("cout", "Print to stdout", "std::cout << \${1:value} << '\\n';\$0")
    )
}
