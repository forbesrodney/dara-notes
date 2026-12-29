package app.daranotes

import android.app.Application
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.daranotes.core.GitSync
import app.daranotes.ui.App

class DaraNotesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // JGit reads ~/.gitconfig; give it a writable home inside app storage.
        System.setProperty("user.home", filesDir.absolutePath)
        // The name in the phone's Settings > About ("Rodney's Pixel"), else its model ("Pixel 9").
        GitSync.systemDeviceName = runCatching {
            android.provider.Settings.Global.getString(contentResolver, android.provider.Settings.Global.DEVICE_NAME)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: android.os.Build.MODEL.orEmpty()
        // Only the app can reach its storage, so any lock found before a sync is a leftover.
        GitSync.leftoverLockAgeMillis = 0
        SyncScheduler.schedulePeriodic(this, AndroidSettings(this))
    }
}

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(AndroidPlatform(application)) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App(vm) }
    }

    override fun onStart() {
        super.onStart()
        vm.onForeground()
    }

    /**
     * With a hardware keyboard, Ctrl+N for a new note and Ctrl+D for today's note, from any
     * screen, as in the desktop app. Seen here before any view, so they work wherever the
     * focus is. Meta (Cmd) works too where Android doesn't claim it for itself.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val command = event.isCtrlPressed != event.isMetaPressed && !event.isShiftPressed && !event.isAltPressed
        // Back, as on the desktop: Esc (which a text field would otherwise keep) and Ctrl+[.
        // Not Alt+Left, which Android's text fields use for the start of the line. Sent as the
        // system's Back, so Settings still asks about unsaved changes. Only when something in
        // the app takes Back (a screen to go back to, an open dialog or menu): on the note
        // list it would close the app, which the shortcuts don't do on the other platforms.
        // The back gesture and button still leave as usual.
        val back = {
            if (onBackPressedDispatcher.hasEnabledCallbacks()) onBackPressedDispatcher.onBackPressed()
        }
        val action: (() -> Unit)? = when {
            event.keyCode == KeyEvent.KEYCODE_ESCAPE && event.hasNoModifiers() -> back
            !command -> null
            event.keyCode == KeyEvent.KEYCODE_LEFT_BRACKET -> back
            event.keyCode == KeyEvent.KEYCODE_N -> vm::shortcutNewNote
            event.keyCode == KeyEvent.KEYCODE_D -> vm::shortcutToday
            else -> null
        }
        if (action == null) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) action()
        return true
    }

    /** Lists the shortcuts in Android's keyboard shortcuts screen (Meta+/). */
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data.add(
            KeyboardShortcutGroup(
                "Dara Notes",
                listOf(
                    KeyboardShortcutInfo("New note", KeyEvent.KEYCODE_N, KeyEvent.META_CTRL_ON),
                    KeyboardShortcutInfo("Today's note", KeyEvent.KEYCODE_D, KeyEvent.META_CTRL_ON),
                    KeyboardShortcutInfo("Back", KeyEvent.KEYCODE_LEFT_BRACKET, KeyEvent.META_CTRL_ON),
                ),
            ),
        )
    }
}
