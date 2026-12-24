import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
}

group = "com.poe2themis"
version = "1.0.0"

val generateTestCatalog = tasks.register("generateTestCatalog") {
    val inputFile = layout.projectDirectory.file("src/wasmJsMain/resources/item_catalog.json")
    val outputDir = layout.buildDirectory.dir("generated/testCatalog/kotlin")
    inputs.file(inputFile)
    outputs.dir(outputDir)

    doLast {
        val raw = inputFile.asFile.readText(Charsets.UTF_8)
        val chunks = raw.chunked(16_000)
        val outFile = outputDir.get().file("com/poe2themis/domain/catalog/GeneratedTestCatalog.kt").asFile
        outFile.parentFile.mkdirs()
        val sb = StringBuilder()
        sb.appendLine("package com.poe2themis.domain.catalog")
        sb.appendLine()
        sb.appendLine("internal fun generatedTestCatalogJson(): String = buildString(${raw.length}) {")
        for (chunk in chunks) {
            val escaped = buildString(chunk.length + 64) {
                for (ch in chunk) {
                    when (ch) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        '$' -> append("\\$")
                        else -> append(ch)
                    }
                }
            }
            sb.append("    append(\"").append(escaped).appendLine("\")")
        }
        sb.appendLine("}")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
    }
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("poe2themis")
        browser {
            commonWebpackConfig {
                outputFileName = "poe2themis.js"
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.material3:material3:1.13.0")
            implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
            implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
            implementation("org.jetbrains.compose.ui:ui:1.13.0")

            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)

            implementation(libs.lifecycle.viewmodel)
            implementation(libs.lifecycle.viewmodel.compose)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
        }
        commonTest {
            kotlin.srcDir(generateTestCatalog)
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
            }
        }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
        }
    }
}
