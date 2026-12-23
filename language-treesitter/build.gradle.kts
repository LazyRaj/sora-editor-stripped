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
 *
 *     Grammar auto-detection by Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 ******************************************************************************/

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

plugins {
    alias(libs.plugins.android.library)
}

abstract class GenerateTreeSitterGrammarsTask : DefaultTask() {

    @get:Optional
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val grammarsDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val outRoot = outputDir.get().asFile
        val pkgDir = outRoot.resolve("io/github/rosemoe/sora/editor/ts/grammars")
        if (pkgDir.exists()) pkgDir.deleteRecursively()
        pkgDir.mkdirs()

        val root = grammarsDir.orNull?.asFile
        val grammars = if (root != null && root.exists() && root.isDirectory) {
            val found = mutableListOf<Triple<String, String, String>>()
            fun addGrammar(rawName: String) {
                val clean = rawName.removePrefix("tree-sitter-").lowercase()
                val id = clean.replace(Regex("[^a-z0-9]+"), "_").trim('_')
                val libSlug = id.replace('_', '-')
                val pascal = id.split('_')
                    .filter { it.isNotEmpty() }
                    .joinToString("") { part -> part.replaceFirstChar { it.uppercaseChar() } }
                found += Triple(id, libSlug, "TreeSitter$pascal")
            }
            root.listFiles()?.sortedBy { it.name }?.forEach { entry ->
                if (!entry.isDirectory) return@forEach
                if (entry.resolve("src/parser.c").isFile) {
                    addGrammar(entry.name)
                } else {
                    entry.listFiles()?.sortedBy { it.name }?.forEach { sub ->
                        if (sub.isDirectory && sub.resolve("src/parser.c").isFile) {
                            addGrammar(sub.name)
                        }
                    }
                }
            }
            found
        } else {
            emptyList()
        }

        for ((id, libSlug, className) in grammars) {
            pkgDir.resolve("$className.kt").writeText(
                """
                |package io.github.rosemoe.sora.editor.ts.grammars
                |
                |import io.github.rosemoe.sora.editor.ts.binding.TSGrammar
                |import io.github.rosemoe.sora.editor.ts.binding.TSLanguage
                |
                |/**
                | * Auto-generated binding for tree-sitter grammar `$id`.
                | * Native library: `libts-$libSlug.so`.
                | */
                |object $className : TSGrammar {
                |    override val name: String = "$id"
                |
                |    init {
                |        System.loadLibrary("ts-$libSlug")
                |    }
                |
                |    override fun createLanguage(): TSLanguage = TSLanguage.fromNative(nativeLanguage())
                |
                |    @JvmStatic
                |    external fun nativeLanguage(): Long
                |}
                |""".trimMargin()
            )
        }

        val namesEntries = grammars.joinToString(", ") { (id, _, _) -> "\"$id\"" }
        val whenEntries = grammars.joinToString("\n") { (id, _, className) ->
            "        \"$id\" -> $className"
        }
        val mapEntries = grammars.joinToString(",\n") { (id, _, className) ->
            "            \"$id\" to $className"
        }
        val mapBody = if (mapEntries.isEmpty()) "emptyMap()" else "mapOf(\n$mapEntries\n        )"
        val byNameBody = if (whenEntries.isEmpty()) {
            "null"
        } else {
            "when (name.lowercase().replace('-', '_')) {\n$whenEntries\n        else -> null\n    }"
        }
        pkgDir.resolve("TSGrammars.kt").writeText(
            """
            |package io.github.rosemoe.sora.editor.ts.grammars
            |
            |import io.github.rosemoe.sora.editor.ts.binding.TSGrammar
            |
            |/**
            | * Auto-generated registry of all grammars detected under `src/main/cpp/grammars/`.
            | */
            |object TSGrammars {
            |    /** Grammar IDs bundled in this build without eagerly loading native libraries. */
            |    val names: Set<String> = setOf($namesEntries)
            |
            |    /** Lazily loads and returns all bundled grammars. Prefer [byName] to avoid loading unused `.so` files. */
            |    val all: Map<String, TSGrammar> by lazy {
            |        $mapBody
            |    }
            |
            |    /** Lazily loads only the native library for the requested grammar. */
            |    fun byName(name: String): TSGrammar? = $byNameBody
            |}
            |""".trimMargin()
        )
    }
}

val generateTreeSitterGrammars = tasks.register<GenerateTreeSitterGrammarsTask>("generateTreeSitterGrammars") {
    group = "build"
    description = "Auto-generate Kotlin TSGrammar bindings for grammars in src/main/cpp/grammars/"
    val dir: File = project.layout.projectDirectory.dir("src/main/cpp/grammars").asFile
    if (dir.exists()) {
        grammarsDir.set(dir)
    }
    outputDir.set(project.layout.buildDirectory.dir("generated/source/tsGrammars/kotlin"))
}

android {
    namespace = "io.github.rosemoe.sora.ts"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    ndkVersion = "30.0.16248370"

    externalNativeBuild {
        cmake {
            path = project.file("src/main/cpp/CMakeLists.txt")
            version = "4.1.2"
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.kotlin?.addGeneratedSourceDirectory(
            generateTreeSitterGrammars,
            GenerateTreeSitterGrammarsTask::outputDir
        )
    }
}

dependencies {
    compileOnly(project(":editor:editor"))
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
