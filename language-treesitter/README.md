# language-treesitter (Tree-sitter 0.27.3, Kotlin-first)

Self-contained, Kotlin-first Tree-sitter integration for `sora-editor` on Android.

## Highlights

- **Tree-sitter `v0.27.3` submodule** (`src/main/cpp/tree-sitter` → `https://github.com/tree-sitter/tree-sitter.git`).
- **1:1 non-WASM JNI bindings** (`143/150` C API functions in `api.h` — all non-WASM APIs except the UTF-8 convenience wrapper `ts_parser_parse_string`, superseded by `ts_parser_parse_string_encoding`).
- **Zero-config grammar auto-detection** — add any grammar repo under `src/main/cpp/grammars/` and both its native library (`libts-<name>.so`) and Kotlin binding (`TreeSitter<Name>`) are generated automatically.
- **Play Store compliant** — only bundled grammars shipped with the library or app are loaded via `System.loadLibrary()`; runtime `dlopen` from arbitrary file paths is intentionally excluded.
- **Kotlin-first performance & concurrency** — `TsAnalyzeManager` uses `CoroutineScope` + `Channel` with edit coalescing, cooperative cancellation via tree-sitter progress callbacks, zero-transcode UTF-16LE parsing (`GetStringChars`), primitive `TSNode` fields (no `IntArray` allocation per node), and batch `nextCapturesPacked` query reads.
- **Android 15+ ready** — all native shared libraries are linked with `-Wl,-z,max-page-size=16384` (16 KB page alignment).

---

## Architecture

```mermaid
flowchart TD
    A["App / CodeEditor"] --> B["TsLanguage & TsLanguageSpec"]
    B --> C["TsAnalyzeManager (Coroutines + Channel)"]
    C --> D["LineSpansGenerator / TsScopedVariables / TsBracketPairs"]
    C --> E["Kotlin Binding Layer (io.github.rosemoe.sora.editor.ts.binding.*)"]
    D --> E
    F["Auto-Generated Grammars (TSGrammars / TreeSitter*)"] --> E
    E --> G["JNI Layer (libts.so)"]
    G --> H["tree-sitter v0.27.3 C Core (git submodule)"]
    F --> I["Grammar .so (libts-*.so)"]
```

### Module Layout

```text
language-treesitter/
├── build.gradle.kts                      # Includes generateTreeSitterGrammars task
├── cmake/
│   └── AddTreeSitterGrammar.cmake        # Reusable CMake macro for grammar JNI shims
├── src/main/cpp/
│   ├── CMakeLists.txt                    # Builds tree-sitter + sora-treesitter + auto-detected grammars
│   ├── tree-sitter/                      # Git submodule (tree-sitter v0.27.3)
│   ├── grammars/                         # Drop grammar repos here for auto-detection
│   └── jni/                              # 1:1 non-WASM JNI bindings (9 C files + common header)
└── src/main/java/io/github/rosemoe/sora/editor/ts/
    ├── binding/                          # TSLanguage, TSParser, TSTree, TSNode, TSTreeCursor, TSQuery,
    │                                     # TSQueryCursor, TSLookaheadIterator, TSLanguageCache, TSGrammar
    ├── predicate/                        # Query predicates (Predicator, MatchPredicate, SetCapturePredicate)
    ├── spans/                            # TsSpanFactory, DefaultSpanFactory
    ├── multilang/                        # Injectable language specs & helpers
    ├── TsAnalyzeManager.kt               # Coroutine + Channel analyzer with edit coalescing
    ├── TsLanguage.kt / TsLanguageSpec.kt # High-level sora-editor language integration
    ├── LineSpansGenerator.kt             # LRU-cached span generator
    ├── TsScopedVariables.kt              # Local scope & variable reference resolution
    ├── TsBracketPairs.kt                 # Query-driven bracket matching
    ├── SafeTsTree.kt                     # ReentrantLock-guarded tree accessor
    └── TsTheme.kt                        # Tree-sitter capture -> sora TextStyle theme builder
```

---

## Adding New Grammars (Auto-Detected)

Add any tree-sitter grammar repository into `language-treesitter/src/main/cpp/grammars/` — recommended as a git submodule so GitHub links to the upstream grammar repo:

```bash
# Single-grammar repo (e.g. Java)
git submodule add https://github.com/tree-sitter/tree-sitter-java.git \
    language-treesitter/src/main/cpp/grammars/tree-sitter-java

# Single-grammar repo (e.g. Kotlin)
git clone --depth 1 https://github.com/fwcd/tree-sitter-kotlin.git \
    language-treesitter/src/main/cpp/grammars/tree-sitter-kotlin

# Multi-grammar repo (e.g. TypeScript + TSX)
git submodule add https://github.com/tree-sitter/tree-sitter-typescript.git \
    language-treesitter/src/main/cpp/grammars/tree-sitter-typescript
```

On the next build:
1. **CMake** automatically scans `src/main/cpp/grammars/` for both:
   - Single-grammar repos: `<repo>/src/parser.c`
   - Multi-grammar repos: `<repo>/<sublang>/src/parser.c`
   It detects `scanner.c` or `scanner.cc`, extracts the exact `tree_sitter_<lang>()` C symbol from `parser.c`, generates a tiny JNI shim, and builds `libts-<slug>.so`.
2. **Gradle (`generateTreeSitterGrammars`)** runs before `preBuild` and generates into `build/generated/source/tsGrammars/kotlin/`:
   - `io.github.rosemoe.sora.editor.ts.grammars.TreeSitter<PascalName>` (e.g. `TreeSitterJava`, `TreeSitterTypescript`, `TreeSitterTsx`, `TreeSitterCSharp`)
   - `io.github.rosemoe.sora.editor.ts.grammars.TSGrammars` registry (`TSGrammars.byName("java")`, `TSGrammars.all`).

### Manual Grammar Integration (Optional)

If a grammar lives in a separate Android module, include `cmake/AddTreeSitterGrammar.cmake` directly:

```cmake
include("${SORA_TREESITTER_DIR}/cmake/AddTreeSitterGrammar.cmake")

add_tree_sitter_grammar(
    NAME       java
    SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/tree-sitter-java/src"
    JNI_CLASS  "io/github/rosemoe/sora/editor/ts/grammars/TreeSitterJava"
    # Optional:
    # C_SYMBOL        "tree_sitter_java"
    # TARGET          "ts-java"
    # HAS_CPP_SCANNER
)
```

---

## Usage

### With `sora-editor`

```kotlin
import io.github.rosemoe.sora.editor.ts.TsLanguage
import io.github.rosemoe.sora.editor.ts.TsLanguageSpec
import io.github.rosemoe.sora.editor.ts.binding.TSLanguageCache
import io.github.rosemoe.sora.editor.ts.grammars.TreeSitterJava
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

val language = TSLanguageCache.get("java")
    ?: TreeSitterJava.createLanguage().also { TSLanguageCache.cache("java", it) }

val spec = TsLanguageSpec(
    language = language,
    highlightScmSource = highlightsScm,
    codeBlocksScmSource = codeBlocksScm,
    bracketsScmSource = bracketsScm,
    localsScmSource = localsScm
)

val javaLanguage = TsLanguage(spec) {
    TextStyle.makeStyle(EditorColorScheme.KEYWORD) applyTo "keyword"
    TextStyle.makeStyle(EditorColorScheme.COMMENT) applyTo "comment"
    TextStyle.makeStyle(EditorColorScheme.LITERAL) applyTo "string"
    TextStyle.makeStyle(EditorColorScheme.FUNCTION_NAME) applyTo "function"
}

editor.setEditorLanguage(javaLanguage)
```

### Direct Low-Level Binding API

```kotlin
import io.github.rosemoe.sora.editor.ts.binding.TSParser
import io.github.rosemoe.sora.editor.ts.binding.TSQuery
import io.github.rosemoe.sora.editor.ts.binding.TSQueryCursor
import io.github.rosemoe.sora.editor.ts.grammars.TreeSitterJava

TSParser().use { parser ->
    val language = TreeSitterJava.createLanguage()
    parser.language = language

    val source = "class Hello { int x = 1; }"
    parser.parseStringUtf16(source)?.use { tree ->
        val root = tree.rootNode
        println(root.toSexp())

        TSQuery(language, "(identifier) @id").use { query ->
            TSQueryCursor().use { cursor ->
                cursor.exec(query, root)

                // Idiomatic Kotlin Sequence / Iterable
                for (match in cursor) {
                    val cap = match.getCapture(0)
                    println("${cap.node.type} [${cap.node.startByte / 2}, ${cap.node.endByte / 2})")
                }
            }
        }
    }
}
```

### High-Performance Batch Capture Reads

For hot syntax-highlighting loops, use `nextCapturesPacked` to read up to `N` captures per JNI crossing without allocating `TSNode`, `TSQueryCapture`, or `TSQueryMatch` objects:

```kotlin
val buf = IntArray(256 * 4) // [startByte, endByte, captureIndex, patternIndex]
val count = cursor.nextCapturesPacked(buf)
for (i in 0 until count) {
    val base = i * 4
    val startChar = buf[base] / 2
    val endChar = buf[base + 1] / 2
    val captureIndex = buf[base + 2]
    val patternIndex = buf[base + 3]
}
```

---

## Requirements

- Android NDK `30.0.16248370`
- CMake `4.1.2`
- `minSdk` 30+ / `compileSdk` 37.2 (configured by root `build.gradle.kts`)
- Kotlin Coroutines (`kotlinx-coroutines-android`)

When cloning the repository, initialize submodules:

```bash
git submodule update --init --recursive
```

---

## License & Thanks To

This module is licensed under the **GNU Lesser General Public License v2.1 (LGPL-2.1)**, matching `sora-editor`.
New files and refactors are authored by **Raj Dave `<154609380+LazyRaj@users.noreply.github.com>`**.

Thanks to:
- **[sora-editor](https://github.com/Rosemoe/sora-editor)** by **Rosemoe** — original Android code editor and `language-treesitter` architecture.
- **[tree-sitter](https://github.com/tree-sitter/tree-sitter)** by **Max Brunsfeld & contributors** — the incremental parsing library (`v0.27.3`, MIT License).
- **[android-tree-sitter](https://github.com/AndroidIDEOfficial/android-tree-sitter)** by **Akash Yadav** — inspiration for `TSLanguageCache` and ergonomic query cursor iteration (LGPL-2.1).
- **[kotlin-tree-sitter](https://github.com/tree-sitter/kotlin-tree-sitter)** by the **tree-sitter community** — reference for Kotlin/JNI binding design and grammar generation ideas.
