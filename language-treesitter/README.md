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
2. **Gradle (`generateTreeSitterGrammars`)** runs before compilation and generates into `build/generated/source/tsGrammars/kotlin/` (never into `src/main/java/`):
   - `io.github.rosemoe.sora.editor.ts.grammars.TreeSitter<PascalName>` (e.g. `TreeSitterJava`, `TreeSitterTypescript`, `TreeSitterTsx`, `TreeSitterCSharp`)
   - `io.github.rosemoe.sora.editor.ts.grammars.TSGrammars` registry with:
     - `TSGrammars.names: Set<String>` — inspect bundled IDs without loading any `.so`
     - `TSGrammars.byName("java")` — lazy `when` dispatch that loads **only** the requested grammar's `.so`
     - `TSGrammars.all: Map<String, TSGrammar>` — lazy map of all bundled grammars (avoid in startup paths)

`CMakeLists.txt` uses `CONFIGURE_DEPENDS` on `file(GLOB ...)` so adding or removing a grammar directory automatically triggers CMake reconfiguration.

### Currently Bundled Grammars

| Language ID | Submodule | Native Library | Extensions / Filenames |
| :--- | :--- | :--- | :--- |
| `python` | `tree-sitter-python` | `libts-python.so` | `py`, `pyi`, `pyw` |
| `rust` | `tree-sitter-rust` | `libts-rust.so` | `rs` |
| `c` | `tree-sitter-c` | `libts-c.so` | `c`, `h` |
| `cpp` | `tree-sitter-cpp` | `libts-cpp.so` | `cpp`, `cc`, `cxx`, `hpp`, `hh`, `hxx` |
| `toml` | `tree-sitter-toml` | `libts-toml.so` | `toml` |
| `markdown` | `tree-sitter-markdown` | `libts-markdown.so` (+ `libts-markdown-inline.so`) | `md`, `markdown` |
| `cmake` | `tree-sitter-cmake` | `libts-cmake.so` | `cmake`, `CMakeLists.txt`, `CMakeCache.txt` |
| `json` | `tree-sitter-json` | `libts-json.so` | `json`, `jsonc` |
| `make` | `tree-sitter-make` | `libts-make.so` | `mk`, `make`, `makefile`, `Makefile*`, `GNUmakefile` |
| `yaml` | `tree-sitter-yaml` | `libts-yaml.so` | `yaml`, `yml` |
| `kotlin` | `tree-sitter-kotlin` | `libts-kotlin.so` | `kt`, `kts`, `ktm`, `kotlin` |
| `java` | `tree-sitter-java` | `libts-java.so` | `java`, `jav` |
| `javascript` | `tree-sitter-javascript` | `libts-javascript.so` | `js`, `mjs`, `cjs`, `jsx`, `javascript` |
| `typescript` | `tree-sitter-typescript` | `libts-typescript.so` | `ts`, `mts`, `cts`, `typescript` |
| `tsx` | `tree-sitter-typescript` | `libts-tsx.so` | `tsx` |
| `bash` | `tree-sitter-bash` | `libts-bash.so` | `sh`, `bash`, `zsh`, `ksh`, `shell`, `.bashrc`, `.bash_profile`, `.zshrc`, `.profile`, `.shrc` |
| `html` | `tree-sitter-html` | `libts-html.so` | `html`, `htm`, `xhtml`, `shtml` |
| `css` | `tree-sitter-css` | `libts-css.so` | `css`, `scss`, `less` |
| `go` | `tree-sitter-go` | `libts-go.so` | `go`, `golang` |
| `sql` | `tree-sitter-sql` (`gh-pages`) | `libts-sql.so` | `sql`, `ddl`, `dml`, `pgsql`, `mysql`, `sqlite` |
| `xml` | `tree-sitter-xml` | `libts-xml.so` | `xml`, `xsd`, `xsl`, `xslt`, `svg`, `plist` |
| `dtd` | `tree-sitter-xml` | `libts-dtd.so` | `dtd` |
| `ini` | `tree-sitter-ini` | `libts-ini.so` | `ini`, `cfg`, `conf`, `config`, `properties`, `env`, `.gitconfig`, `.editorconfig`, `.npmrc`, `.pypirc`, `.env*` |

### Complete Checklist: What Code to Add/Change for a New Grammar

Even though CMake and Gradle auto-generate the `.so` and `TreeSitter*` bindings, exposing a new language through `BuiltinTsLanguages` takes these steps:

1. **Add the grammar repository as a git submodule** under `src/main/cpp/grammars/`:
   ```bash
   git submodule add --depth 1 https://github.com/<org>/tree-sitter-<lang>.git \
       language-treesitter/src/main/cpp/grammars/tree-sitter-<lang>
   ```
   Nothing needs to be edited in `CMakeLists.txt` or `build.gradle.kts` — both auto-detect `src/parser.c` (and `<sublang>/src/parser.c` for multi-grammar repos) and generate `libts-<slug>.so` + `TreeSitter<PascalName>`.

2. **Add `.scm` query assets** under `src/main/assets/treesitter/<id>/`:
   - `highlights.scm` *(required for syntax highlighting)* — usually copied from `<grammar-repo>/queries/highlights.scm`
   - `blocks.scm` *(optional, for code folding & indent guides)* — nodes tagged `@fold`
   - `brackets.scm` *(optional, for bracket matching)* — pairs tagged `@editor.brackets.open` / `@editor.brackets.close`
   - `locals.scm` *(optional, for scope/reference tracking)*
   > **Note:** Keep `.scm` files ASCII-only (`TsLanguageSpec` rejects characters `> 0xFF`).

3. **Map any new highlight capture names** (only if the grammar's `highlights.scm` uses captures not already covered):
   - File: `src/main/java/io/github/rosemoe/sora/editor/ts/languages/DefaultTsTheme.kt`
   - Add the new capture name (e.g. `"text.title"`, `"string.special.key"`) to the matching `EditorColorScheme.*` rule array.

4. **Register the language and its extensions** in `BuiltinTsLanguages`:
   - File: `src/main/java/io/github/rosemoe/sora/editor/ts/languages/BuiltinTsLanguages.kt`
   - Add `"<id>"` to `supportedLanguages`.
   - Add its file extension(s) to `supportedExtensions` and `supportedExtensionMap` (lowercase, without leading dot).
   - If the language uses special filenames without unique extensions (like `CMakeLists.txt` or `Makefile`), add a branch in `languageIdForFileName(fileName)`.
   - Optionally add a convenience helper `create<Lang>(context, themeDescription)`.

5. **Add symbol pairs / snippets (optional):**
   - File: `src/main/java/io/github/rosemoe/sora/editor/ts/languages/BuiltinTsSnippets.kt` (`BuiltinTsConfig`)
   - Add custom bracket/comment pairs in `symbolPairsFor(id)` and snippet templates in `snippetsFor(id)`.

6. **Rebuild cleanly once** so CMake compiles and packages the new `libts-<slug>.so` into the APK:
   ```bash
   ../gradlew :editor:language-treesitter:clean :app:assembleDebug
   ```
   (From the app side, `BuiltinTsLanguages.forFileName(context, file.name)` will now automatically pick up the new language — no app-code changes needed.)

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
