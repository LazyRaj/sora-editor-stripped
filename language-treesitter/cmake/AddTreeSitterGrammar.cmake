#*******************************************************************************
#    sora-editor - the awesome code editor for Android
#    https://github.com/Rosemoe/sora-editor
#    Copyright (C) 2020-2024  Rosemoe
#
#     This library is free software; you can redistribute it and/or
#     modify it under the terms of the GNU Lesser General Public
#     License as published by the Free Software Foundation; either
#     version 2.1 of the License, or (at your option) any later version.
#
#     Author: Raj Dave <154609380+LazyRaj@users.noreply.github.com>
#******************************************************************************/
#
# Helper CMake function to integrate any tree-sitter grammar into an Android
# module using sora-editor's Kotlin-first tree-sitter bindings.
#
# Usage:
#   include("${SORA_TREESITTER_DIR}/cmake/AddTreeSitterGrammar.cmake")
#   add_tree_sitter_grammar(
#       NAME       java
#       SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/tree-sitter-java/src"
#       JNI_CLASS  "io/github/rosemoe/sora/editor/ts/grammars/TreeSitterJava"
#       # Optional:
#       # C_SYMBOL "tree_sitter_java"
#       # TARGET   "ts-java"
#       # HAS_CPP_SCANNER OFF
#   )

function(add_tree_sitter_grammar)
    cmake_parse_arguments(ARG
        "HAS_CPP_SCANNER"
        "NAME;SOURCE_DIR;JNI_CLASS;C_SYMBOL;TARGET"
        "EXTRA_SOURCES;INCLUDE_DIRS"
        ${ARGN}
    )

    if(NOT ARG_NAME)
        message(FATAL_ERROR "add_tree_sitter_grammar: NAME is required")
    endif()
    if(NOT ARG_SOURCE_DIR)
        message(FATAL_ERROR "add_tree_sitter_grammar: SOURCE_DIR is required")
    endif()
    if(NOT ARG_JNI_CLASS)
        message(FATAL_ERROR "add_tree_sitter_grammar: JNI_CLASS is required")
    endif()

    string(REPLACE "-" "_" _sym_suffix "${ARG_NAME}")
    if(NOT ARG_C_SYMBOL)
        set(ARG_C_SYMBOL "tree_sitter_${_sym_suffix}")
    endif()
    if(NOT ARG_TARGET)
        set(ARG_TARGET "ts-${ARG_NAME}")
    endif()

    # Only escape underscores that were part of the class/package name, not path separators
    string(REPLACE "_" "_1" _jni_tmp "${ARG_JNI_CLASS}")
    string(REPLACE "/" "_" _jni_fn "Java_${_jni_tmp}_nativeLanguage")

    set(_shim_dir "${CMAKE_CURRENT_BINARY_DIR}/ts_grammar_shims")
    file(MAKE_DIRECTORY "${_shim_dir}")
    set(_shim_c "${_shim_dir}/${ARG_TARGET}_jni.c")

    file(WRITE "${_shim_c}" "
#include <jni.h>
#include <stdint.h>

extern const void *${ARG_C_SYMBOL}(void);

JNIEXPORT jlong JNICALL ${_jni_fn}(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jlong)(uintptr_t)${ARG_C_SYMBOL}();
}
")

    set(_sources
        "${ARG_SOURCE_DIR}/parser.c"
        "${_shim_c}"
    )

    if(EXISTS "${ARG_SOURCE_DIR}/scanner.c")
        list(APPEND _sources "${ARG_SOURCE_DIR}/scanner.c")
    endif()

    if(ARG_HAS_CPP_SCANNER AND EXISTS "${ARG_SOURCE_DIR}/scanner.cc")
        list(APPEND _sources "${ARG_SOURCE_DIR}/scanner.cc")
    endif()

    if(ARG_EXTRA_SOURCES)
        list(APPEND _sources ${ARG_EXTRA_SOURCES})
    endif()

    add_library(${ARG_TARGET} SHARED ${_sources})

    target_include_directories(${ARG_TARGET} PRIVATE
        "${ARG_SOURCE_DIR}"
        ${ARG_INCLUDE_DIRS}
    )

    target_compile_definitions(${ARG_TARGET} PRIVATE
        TREE_SITTER_HIDE_SYMBOLS
    )

    set_target_properties(${ARG_TARGET} PROPERTIES
        C_STANDARD 11
        C_STANDARD_REQUIRED ON
        C_VISIBILITY_PRESET hidden
    )

    if(ANDROID)
        target_link_options(${ARG_TARGET} PRIVATE "-Wl,-z,max-page-size=16384")
    endif()
endfunction()
