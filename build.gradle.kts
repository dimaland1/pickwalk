import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    kotlin("multiplatform") version "2.5.0"
}

repositories {
    mavenCentral()
}

// The simulator is written once, in commonMain. It runs on Java for the terminal, and in the browser for the page.
kotlin {
    jvmToolchain(21)

    jvm {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        binaries {
            executable {
                mainClass = "warehouse.MainKt"
            }
        }
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        nodejs()
        binaries.library()
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Kotlin 2.5.0 leaves an old pickwalk.mjs there, without the functions exported since then.
tasks.named("compileProductionLibraryKotlinWasmJsOptimize") {
    val optimized = layout.buildDirectory.dir("compileSync/wasmJs/main/productionLibrary/optimized")
    doFirst { optimized.get().asFile.listFiles()?.forEach { it.delete() } }
}

val page = tasks.register<Sync>("page") {
    group = "build"
    description = "Puts the page and the simulator together in build/page"
    from("web") { exclude("*.test.js") }
    from(tasks.named("wasmJsNodeProductionLibraryDistribution")) {
        into("engine")
        include("*.mjs", "*.wasm")
    }
    into(layout.buildDirectory.dir("page"))
}

tasks.register<JavaExec>("view") {
    group = "run"
    description = "Opens the 3D view at http://localhost:8000"
    val main = kotlin.jvm().compilations["main"]
    classpath(main.output.allOutputs, main.runtimeDependencyFiles)
    mainClass = "warehouse.ViewKt"
    argumentProviders.add { listOf(page.get().destinationDir.path) }
    dependsOn(page)
}
