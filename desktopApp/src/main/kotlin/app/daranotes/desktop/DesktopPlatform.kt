package app.daranotes.desktop

import app.daranotes.AppPlatform
import app.daranotes.core.AppVersion
import app.daranotes.core.GitSync
import app.daranotes.core.LintConfig
import app.daranotes.core.LintResult
import app.daranotes.core.Settings
import app.daranotes.ui.DesktopLinter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.File

/** The desktop pieces the shared UI uses. Background sync runs on a timer while the app is open. */
class DesktopPlatform : AppPlatform {
    override val settings: Settings = DesktopSettings()
    override val fs: FileSystem = FileSystem.SYSTEM
    override val repoDir: Path = File(appDataDir(), "repo").toOkioPath()
    override val desktop = true

    /** From the app-version.properties that desktopApp/build.gradle.kts writes into the jar. */
    override val version: AppVersion by lazy {
        val props = java.util.Properties()
        javaClass.getResourceAsStream("/app-version.properties")?.use(props::load)
        AppVersion(props.getProperty("version", ""), props.getProperty("build")?.toLongOrNull())
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var periodic: Job? = null
    private var soon: Job? = null

    override fun scheduleSync() {
        periodic?.cancel()
        val minutes = settings.autoSyncMinutes
        if (minutes <= 0 || !settings.isConfigured) return
        periodic = scope.launch {
            while (isActive) {
                delay(minutes * 60_000L)
                GitSync.sync(repoDir, settings)
            }
        }
    }

    override fun takePendingSync(): Boolean {
        val pending = soon?.isActive == true
        soon?.cancel()
        soon = null
        return pending
    }

    /** Debounced: each call pushes the sync back by 30 seconds. */
    override fun syncSoon() {
        soon?.cancel()
        soon = scope.launch {
            delay(30_000)
            GitSync.sync(repoDir, settings)
        }
    }

    override suspend fun lint(text: String, config: LintConfig): LintResult = DesktopLinter.lint(text, config)

    override suspend fun fixAll(text: String, config: LintConfig): String = DesktopLinter.fixAll(text, config)
}

/**
 * Where the app keeps its data, following each platform's convention:
 * `~/Library/Application Support/Dara Notes`, `%APPDATA%\Dara Notes`,
 * `~/.local/share/dara-notes`.
 */
fun appDataDir(): File = dataDir(appName())

private fun dataDir(name: String): File {
    val home = System.getProperty("user.home")
    val os = System.getProperty("os.name").lowercase()
    return when {
        "mac" in os -> File(home, "Library/Application Support/$name")
        "win" in os -> File(System.getenv("APPDATA") ?: "$home/AppData/Roaming", name)
        else -> File(
            System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() } ?: "$home/.local/share",
            name.lowercase().replace(' ', '-'),
        )
    }
}

/** The app's name, used for its data folder and keychain entry. */
fun appName(): String = "Dara Notes"

/** The platform's name for commit messages: "macOS", "Windows" or "Linux". */
fun clientName(): String {
    val os = System.getProperty("os.name").lowercase()
    return when {
        "mac" in os -> "macOS"
        "win" in os -> "Windows"
        else -> "Linux"
    }
}

/**
 * The computer's name, for commit messages and merge conflict labels (Settings can override
 * it): the Mac's Computer Name ("Rodney's MacBook Air"), Windows' computer name, or the Linux
 * host name. Blank if none can be found.
 */
fun systemDeviceName(): String {
    val os = System.getProperty("os.name").lowercase()
    if ("mac" in os) {
        // The name in System Settings > General > About, spaces and apostrophes included.
        runCatching {
            val p = ProcessBuilder("/usr/sbin/scutil", "--get", "ComputerName").redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText().trim()
            if (p.waitFor(2, java.util.concurrent.TimeUnit.SECONDS) && p.exitValue() == 0 && out.isNotBlank()) return out
        }
    }
    if ("win" in os) System.getenv("COMPUTERNAME")?.takeIf { it.isNotBlank() }?.let { return it }
    val host = runCatching { File("/etc/hostname").readText().trim() }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull().orEmpty()
    // "Rodneys-MacBook-Air.local" -> "Rodneys-MacBook-Air"
    return host.substringBefore('.')
}
