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
#     This library is distributed in the hope that it will be useful,
#     but WITHOUT ANY WARRANTY; without even the implied warranty of
#     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
#     Lesser General Public License for more details.
#
#     You should have received a copy of the GNU Lesser General Public
#     License along with this library; if not, write to the Free Software
#     Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301
#     USA
#
#     Author: Raj Dave <154609380+LazyRaj@users.noreply.github.com>
#******************************************************************************/

cmake_minimum_required(VERSION 3.22)

project(sora_treesitter VERSION 0.27.3 LANGUAGES C CXX)

set(TREE_SITTER_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/tree-sitter/lib")

add_library(tree-sitter STATIC
    "${TREE_SITTER_ROOT}/src/lib.c"
)

target_include_directories(tree-sitter
    PUBLIC  "${TREE_SITTER_ROOT}/include"
    PRIVATE "${TREE_SITTER_ROOT}/src"
)

target_compile_definitions(tree-sitter
    PUBLIC TREE_SITTER_HIDE_SYMBOLS
)

set_target_properties(tree-sitter PROPERTIES
    C_STANDARD 11
    C_STANDARD_REQUIRED ON
    POSITION_INDEPENDENT_CODE ON
    C_VISIBILITY_PRESET hidden
)

set(SORA_TS_JNI_SOURCES
    jni/ts_jni_module.c
    jni/ts_jni_language.c
    jni/ts_jni_parser.c
    jni/ts_jni_tree.c
    jni/ts_jni_node.c
    jni/ts_jni_tree_cursor.c
    jni/ts_jni_query.c
    jni/ts_jni_query_cursor.c
    jni/ts_jni_lookahead.c
)

add_library(ts SHARED ${SORA_TS_JNI_SOURCES})

target_include_directories(ts PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/jni"
    "${TREE_SITTER_ROOT}/include"
)

target_compile_options(ts PRIVATE
    -Wall
    -Wextra
    -Wno-unused-parameter
    -Werror=incompatible-pointer-types
    -Werror=implicit-function-declaration
)

target_link_libraries(ts PRIVATE tree-sitter)

set_target_properties(ts PROPERTIES
    C_STANDARD 11
    C_STANDARD_REQUIRED ON
    C_VISIBILITY_PRESET hidden
)

if(ANDROID)
    # Required for 16 KB page size compatibility on Android 15+
    target_link_options(ts PRIVATE "-Wl,-z,max-page-size=16384")
endif()

# ------------------------------------------------------------------------------
# Auto-detect and build all grammars cloned into src/main/cpp/grammars/
# Supports both single-grammar repos (<repo>/src/parser.c) and multi-grammar
# repos (<repo>/<sublang>/src/parser.c, e.g. tree-sitter-typescript).
# ------------------------------------------------------------------------------
include("${CMAKE_CURRENT_SOURCE_DIR}/../../../cmake/AddTreeSitterGrammar.cmake")

function(_sora_register_auto_grammar _raw_name _src_dir)
    string(REGEX REPLACE "^tree-sitter-" "" _clean_name "${_raw_name}")
    string(TOLOWER "${_clean_name}" _clean_name)
    string(REGEX REPLACE "[^a-z0-9]+" "_" _id "${_clean_name}")
    string(REGEX REPLACE "^_+|_+$" "" _id "${_id}")
    string(REPLACE "_" "-" _lib_slug "${_id}")

    # Convert snake_case id to PascalCase class name: c_sharp -> TreeSitterCSharp
    set(_pascal "")
    string(REPLACE "_" ";" _parts "${_id}")
    foreach(_p IN LISTS _parts)
        string(SUBSTRING "${_p}" 0 1 _first)
        string(TOUPPER "${_first}" _first)
        string(SUBSTRING "${_p}" 1 -1 _rest)
        string(APPEND _pascal "${_first}${_rest}")
    endforeach()
    set(_class_name "TreeSitter${_pascal}")

    # Detect actual TSLanguage* factory symbol exported in parser.c (e.g. tree_sitter_java)
    # Match "TSLanguage *tree_sitter_<name>(void)" so we never match "*_external_scanner_create(void)".
    file(STRINGS "${_src_dir}/parser.c" _sym_line
         REGEX "TSLanguage[ ]*\\*[ ]*tree_sitter_[a-zA-Z0-9_]+[ ]*\\([ ]*(void)?[ ]*\\)"
         LIMIT_COUNT 1)
    if(_sym_line AND _sym_line MATCHES "TSLanguage[ ]*\\*[ ]*(tree_sitter_[a-zA-Z0-9_]+)[ ]*\\(")
        set(_c_sym "${CMAKE_MATCH_1}")
    else()
        set(_c_sym "tree_sitter_${_id}")
    endif()

    set(_cpp_flag "")
    if(EXISTS "${_src_dir}/scanner.cc")
        set(_cpp_flag HAS_CPP_SCANNER)
    endif()

    message(STATUS "Auto-detected tree-sitter grammar: ${_id} (${_c_sym}) -> ${_class_name} [libts-${_lib_slug}.so]")

    add_tree_sitter_grammar(
        NAME       "${_lib_slug}"
        SOURCE_DIR "${_src_dir}"
        JNI_CLASS  "io/github/rosemoe/sora/editor/ts/grammars/${_class_name}"
        C_SYMBOL   "${_c_sym}"
        ${_cpp_flag}
    )
endfunction()

set(SORA_TS_GRAMMARS_DIR "${CMAKE_CURRENT_SOURCE_DIR}/grammars")
if(EXISTS "${SORA_TS_GRAMMARS_DIR}")
    file(GLOB _grammar_entries LIST_DIRECTORIES true CONFIGURE_DEPENDS "${SORA_TS_GRAMMARS_DIR}/*")
    foreach(_entry IN LISTS _grammar_entries)
        if(NOT IS_DIRECTORY "${_entry}")
            continue()
        endif()
        get_filename_component(_entry_name "${_entry}" NAME)
        if(EXISTS "${_entry}/src/parser.c")
            _sora_register_auto_grammar("${_entry_name}" "${_entry}/src")
        else()
            file(GLOB _sub_entries LIST_DIRECTORIES true CONFIGURE_DEPENDS "${_entry}/*")
            foreach(_sub IN LISTS _sub_entries)
                if(IS_DIRECTORY "${_sub}" AND EXISTS "${_sub}/src/parser.c")
                    get_filename_component(_sub_name "${_sub}" NAME)
                    _sora_register_auto_grammar("${_sub_name}" "${_sub}/src")
                endif()
            endforeach()
        endif()
    endforeach()
endif()
