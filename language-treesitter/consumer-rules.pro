# Keep tree-sitter JNI classes, callbacks, and fields accessed by native code
-keep class io.github.rosemoe.sora.editor.ts.binding.** { *; }

# Keep auto-generated grammar wrappers whose C shims bind via Java_*_nativeLanguage
-keep class io.github.rosemoe.sora.editor.ts.grammars.** { *; }

