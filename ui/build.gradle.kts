// The app's screens and their state, shared by every platform: Compose Multiplatform UI on top
// of :shared. The few platform pieces (WebViews for the preview and graph, colors, background
// sync, markdownlint) come from AppPlatform or expect/actual declarations, implemented in
// androidMain, jvmMain (the desktop app) and iosMain.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

val javafxVersion = "21.0.13"

/** JavaFX has native code, so its jars are per platform; build on the platform you package for. */
val javafxPlatform: String = run {
    val os = System.getProperty("os.name").lowercase()
    val arm = System.getProperty("os.arch") in setOf("aarch64", "arm64")
    when {
        "mac" in os -> if (arm) "mac-aarch64" else "mac"
        "win" in os -> "win"
        else -> if (arm) "linux-aarch64" else "linux"
    }
}

/**
 * The help pages, the Markdown files in docs/ and PRIVACY.md, compiled into the app as
 * HelpPages.kt, so every platform shows the help that matches its version, offline, with no
 * resource handling. Each page is keyed by its file name without .md, in lowercase (so
 * PRIVACY.md is "privacy").
 */
val generateHelpPages by tasks.registering {
    val docs = rootProject.layout.projectDirectory.dir("docs")
    val privacy = rootProject.layout.projectDirectory.file("PRIVACY.md")
    val out = layout.buildDirectory.dir("generated/help/kotlin")
    inputs.dir(docs)
    inputs.file(privacy)
    outputs.dir(out)
    doLast {
        fun literal(text: String): String = text.replace("\r\n", "\n").chunked(8000).joinToString(", ") { chunk ->
            "\"" + chunk.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
                .replace("\n", "\\n").replace("\t", "\\t") + "\""
        }
        val files = docs.asFile.listFiles { f -> f.isFile && f.name.endsWith(".md") }.orEmpty().sortedBy { it.name } +
            privacy.asFile
        val code = buildString {
            appendLine("// Generated from docs/*.md and PRIVACY.md by :ui:generateHelpPages. Don't edit.")
            appendLine("package app.daranotes.ui")
            appendLine()
            appendLine("internal object HelpPages {")
            appendLine("    val pages: Map<String, String> = mapOf(")
            for (f in files) {
                val key = f.name.removeSuffix(".md").lowercase()
                appendLine("        \"$key\" to listOf(${literal(f.readText())}).joinToString(\"\"),")
            }
            appendLine("    )")
            appendLine("}")
        }
        val target = out.get().file("app/daranotes/ui/HelpPages.kt").asFile
        target.parentFile.mkdirs()
        target.writeText(code)
    }
}

/**
 * The app icon's artwork, art/dara_icon.svg (made by scripts/app-icons.py), compiled into the
 * app as AppIconArt.kt for the About box, so it always matches the icon. The SVG is a rounded
 * square (rect) and one even-odd path; this takes their sizes, colors and path data.
 */
val generateAppIconArt by tasks.registering {
    val svg = rootProject.layout.projectDirectory.file("art/dara_icon.svg")
    val out = layout.buildDirectory.dir("generated/appicon/kotlin")
    inputs.file(svg)
    outputs.dir(out)
    doLast {
        val text = svg.asFile.readText()
        fun attr(tag: String, name: String): String =
            Regex("<$tag\\b[^>]*?\\s$name=\"([^\"]*)\"").find(text)?.groupValues?.get(1)
                ?: error("art/dara_icon.svg: no $name on <$tag>")
        val pathData = attr("path", "d")
        val code = buildString {
            appendLine("// Generated from art/dara_icon.svg by :ui:generateAppIconArt. Don't edit.")
            appendLine("package app.daranotes.ui")
            appendLine()
            appendLine("internal object AppIconArt {")
            appendLine("    const val SIZE = ${attr("svg", "width")}f")
            appendLine("    const val CORNER = ${attr("rect", "rx")}f")
            appendLine("    const val BACKGROUND = 0xFF${attr("rect", "fill").removePrefix("#")}")
            appendLine("    const val FOREGROUND = 0xFF${attr("path", "fill").removePrefix("#")}")
            appendLine("    val path: String = listOf(" + pathData.chunked(8000).joinToString(", ") { "\"$it\"" } + ").joinToString(\"\")")
            appendLine("}")
        }
        val target = out.get().file("app/daranotes/ui/AppIconArt.kt").asFile
        target.parentFile.mkdirs()
        target.writeText(code)
    }
}

kotlin {
    android {
        namespace = "app.daranotes.ui"
        compileSdk = 37
        minSdk = 26
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // iOS: built as the DaraUI framework that the Xcode project (iosApp/) links.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "DaraUI"
            isStatic = true
        }
    }

    compilerOptions {
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
        optIn.add("kotlin.time.ExperimentalTime")
        // expect/actual objects (PlatformDates); stable in practice, still labeled Beta.
        freeCompilerArgs.add("-Xexpect-actual-classes")
        // BackHandler in Compose Multiplatform.
        optIn.add("androidx.compose.ui.ExperimentalComposeUiApi")
    }

    sourceSets {
        // Calling Apple's C and Objective-C APIs.
        matching { s -> listOf("apple", "ios", "macos", "native").any(s.name::startsWith) }.configureEach { languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi") }
        commonMain {
            kotlin.srcDir(generateHelpPages)
            kotlin.srcDir(generateAppIconArt)
        }
        commonMain.dependencies {
            api(project(":shared"))
            api("org.jetbrains.compose.runtime:runtime:1.12.2")
            api("org.jetbrains.compose.foundation:foundation:1.12.2")
            api("org.jetbrains.compose.ui:ui:1.12.2")
            implementation("org.jetbrains.compose.ui:ui-backhandler:1.12.2")
            // Sending Back from a keyboard shortcut or mouse button, as the Esc key does.
            implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0")
            api("org.jetbrains.compose.material3:material3:1.9.0")
            implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")
            api("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.compose.ui:ui-test:1.12.2")
            implementation(compose.desktop.currentOs)
        }
        androidMain.dependencies {
            implementation("androidx.webkit:webkit:1.12.1")
        }
        jvmMain.dependencies {
            // JavaFX's WebView shows the preview and graph in the desktop app.
            for (module in listOf("base", "graphics", "controls", "media", "web", "swing")) {
                implementation("org.openjfx:javafx-$module:$javafxVersion:$javafxPlatform")
            }
        }
    }
}
