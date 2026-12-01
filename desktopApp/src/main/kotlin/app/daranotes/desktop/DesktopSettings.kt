package app.daranotes.desktop

import app.daranotes.core.Settings
import java.util.prefs.Preferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Settings in Java preferences, with the access token in the system keychain. Where Java
 * keeps them:
 * - macOS: under app/daranotes in ~/Library/Preferences/com.apple.java.util.prefs.plist,
 *   a file shared with other Java apps (Java gives a node its own file only from three
 *   levels deep). The Mac App Store version has the same file in its container,
 *   ~/Library/Containers/app.daranotes/Data/Library/Preferences/.
 * - Windows: the registry, HKEY_CURRENT_USER\Software\JavaSoft\Prefs\app\daranotes.
 * - Linux: ~/.java/.userPrefs/app/daranotes/prefs.xml.
 * See docs/getting-started.md, "Where things are kept".
 */
class DesktopSettings : Settings {
    private val prefs: Preferences = Preferences.userRoot().node("app/daranotes")

    override var remoteUrl by StringPref("remote_url", "")
    override var branch by StringPref("branch", "main")
    override var username by StringPref("username", "")
    override var token: String
        get() = Token.get()
        set(value) = Token.set(value)
    override var authorName by StringPref("author_name", "")
    override var authorEmail by StringPref("author_email", "")
    override var deviceName by StringPref("device_name", "")

    override var linkFromIndex by BoolPref("link_from_index", false)
    override var indexFile by StringPref("index_file", "Index.md")
    override var indexDailyNotes by BoolPref("index_daily_notes", false)

    override var bullet by StringPref("bullet", "-")

    override var strikeCompleted by BoolPref("strike_completed", false)
    override var dateOnComplete by BoolPref("date_on_complete", false)
    override var dateOrder by StringPref("date_order", "locale")
    override var dateSeparator by StringPref("date_separator", "locale")

    override var lintEnabled by BoolPref("lint_enabled", false)
    override var spellEnabled by BoolPref("spell_enabled", false)

    override var notesView by StringPref("notes_view", "flat")

    override var graphTags by BoolPref("graph_tags", true)
    override var graphPlaceholders by BoolPref("graph_placeholders", true)

    override var newNoteDir by StringPref("new_note_dir", "")

    override var dailyDirOverride by StringPref("daily_dir", "")

    override var autoSyncMinutes by IntPref("auto_sync_minutes", 15)
    override var syncAfterEdit by BoolPref("sync_after_edit", true)

    override var cloned by BoolPref("cloned", false)

    private inner class StringPref(val key: String, val def: String) : ReadWriteProperty<Any, String> {
        override fun getValue(thisRef: Any, property: KProperty<*>): String = prefs.get(key, def)
        override fun setValue(thisRef: Any, property: KProperty<*>, value: String) { prefs.put(key, value); prefs.flush() }
    }

    private inner class BoolPref(val key: String, val def: Boolean) : ReadWriteProperty<Any, Boolean> {
        override fun getValue(thisRef: Any, property: KProperty<*>): Boolean = prefs.getBoolean(key, def)
        override fun setValue(thisRef: Any, property: KProperty<*>, value: Boolean) { prefs.putBoolean(key, value); prefs.flush() }
    }

    private inner class IntPref(val key: String, val def: Int) : ReadWriteProperty<Any, Int> {
        override fun getValue(thisRef: Any, property: KProperty<*>): Int = prefs.getInt(key, def)
        override fun setValue(thisRef: Any, property: KProperty<*>, value: Int) { prefs.putInt(key, value); prefs.flush() }
    }

    /**
     * The access token in the system keychain, under the app's name ("Dara Notes"), read
     * once and then kept in memory.
     */
    private object Token {
        private val SERVICE = appName()
        private const val ACCOUNT = "git-access-token"
        @Volatile private var cached: String? = null

        // One read at a time: the first sync and the settings screen can ask at once at startup,
        // and each read before the first finishes would be another Keychain prompt.
        fun get(): String = cached ?: synchronized(this) { cached ?: (load() ?: "").also { cached = it } }

        private val secrets = Secrets.system()

        private fun load(): String? = runCatching { secrets.get(SERVICE, ACCOUNT) }.getOrNull()

        fun set(value: String) {
            if (value == cached) return
            runCatching {
                if (value.isEmpty()) secrets.delete(SERVICE, ACCOUNT) else secrets.set(SERVICE, ACCOUNT, value)
            }.onFailure { System.err.println("Couldn't save the access token in the keychain: ${it.message}") }
            cached = value
        }
    }
}
