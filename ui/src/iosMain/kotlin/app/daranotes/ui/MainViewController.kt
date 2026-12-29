package app.daranotes.ui

import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import app.daranotes.BackgroundSync
import app.daranotes.IosPlatform
import app.daranotes.MainViewModel
import app.daranotes.core.GitSync
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid
import platform.UIKit.UIDevice
import platform.UIKit.UIViewController

private val platform: IosPlatform by lazy {
    GitSync.clientName = "iOS"
    // Since iOS 16 this is the model ("iPhone", "iPad") rather than the name the owner gave
    // it; Settings can name it properly.
    GitSync.systemDeviceName = UIDevice.currentDevice.name
    // Only the app can reach its folder, so any lock found before a sync is a leftover.
    GitSync.leftoverLockAgeMillis = 0
    IosPlatform()
}

private val vm: MainViewModel by lazy { MainViewModel(platform) }

/**
 * The whole app as a UIKit view controller, for the Swift entry point (iosApp/).
 *
 * By default Compose slides the whole screen up to keep the focused text field above the
 * keyboard. The editor and Settings already make room for it themselves (imePadding), so
 * the two together pushed the top bar and formatting toolbar off the screen, and they stayed
 * off. With DoNothing, the screens' own padding is all that moves.
 */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController =
    ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) { App(vm) }

/**
 * Cmd+N with a hardware keyboard (a UIKeyCommand in iosApp/): the New note dialog. Named
 * shortcut... everywhere, not new...: Objective-C reserves that prefix (Kotlin exports doNew...).
 */
@Suppress("unused")
fun shortcutNewNote() = vm.shortcutNewNote()

/** Cmd+D with a hardware keyboard (a UIKeyCommand in iosApp/): today's daily note. */
@Suppress("unused")
fun shortcutToday() = vm.shortcutToday()

/** Cmd+[ with a hardware keyboard (a UIKeyCommand in iosApp/): Back, as the back arrow. */
@Suppress("unused")
fun shortcutBack() = vm.shortcutBack()

/** Call at launch (before it finishes): registers background sync and schedules the first. */
@Suppress("unused")
fun startBackgroundSync() {
    BackgroundSync.register { platform }
    BackgroundSync.schedule(platform.settings)
}

/** Call when the app comes to the foreground: pulls changes made elsewhere. */
@Suppress("unused")
fun onForeground() = vm.onForeground()

/**
 * Call when the app goes to the background: pushes edits not yet synced, and lets a sync
 * that's already running finish. iOS suspends the app soon after, so this asks for a little
 * background time (about 30 seconds).
 */
@Suppress("unused")
fun onBackground() {
    val app = UIApplication.sharedApplication
    var task = UIBackgroundTaskInvalid
    task = app.beginBackgroundTaskWithName("Sync") {
        // Out of time: iOS is about to suspend the app.
        app.endBackgroundTask(task)
        task = UIBackgroundTaskInvalid
    }
    MainScope().launch {
        vm.syncBeforeLeaving(timeoutMillis = 25_000)
        if (task != UIBackgroundTaskInvalid) {
            app.endBackgroundTask(task)
            task = UIBackgroundTaskInvalid
        }
    }
}
