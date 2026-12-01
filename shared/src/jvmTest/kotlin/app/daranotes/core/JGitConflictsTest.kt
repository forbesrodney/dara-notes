package app.daranotes.core

import okio.Path.Companion.toOkioPath
import org.eclipse.jgit.api.Git
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Two "devices" syncing through a local bare repository, with JGit. */
class JGitConflictsTest {
    private val root: File = Files.createTempDirectory("dara-conflicts").toFile()
    private val remote = File(root, "remote.git")
    private val a = File(root, "a")
    private val b = File(root, "b")

    @After fun cleanUp() {
        root.deleteRecursively()
    }

    private fun settings(device: String) = object : Settings {
        override var remoteUrl = remote.toURI().toString()
        override var branch = "main"
        override var username = ""
        override var token = ""
        override var authorName = device
        override var authorEmail = "test@example.com"
        override var deviceName = device
        override var linkFromIndex = false
        override var indexFile = "Index.md"
        override var indexDailyNotes = false
        override var bullet = "-"
        override var strikeCompleted = false
        override var dateOnComplete = false
        override var dateOrder = "ymd"
        override var dateSeparator = "-"
        override var lintEnabled = false
        override var spellEnabled = false
        override var notesView = "flat"
        override var graphTags = true
        override var graphPlaceholders = true
        override var newNoteDir = ""
        override var dailyDirOverride = ""
        override var autoSyncMinutes = 0
        override var syncAfterEdit = false
        override var cloned = true
    }

    private fun write(dir: File, name: String, text: String) = File(dir, name).writeText(text)
    private fun read(dir: File, name: String) = File(dir, name).readText()

    @Test fun conflictSidesAreNamedAfterTheirDevices() {
        Git.init().setBare(true).setDirectory(remote).setInitialBranch("main").call().close()
        val phone = settings("Pixel 9")
        val mac = settings("MacBook Air")

        write(a.apply { mkdirs() }, "blah.md", "# Blah\n\nfirst\n")
        JGitEngine.sync(a.toOkioPath(), phone)
        JGitEngine.cloneFresh(b.toOkioPath(), mac)

        // Both change the same line; the Mac syncs second, so it merges.
        write(a, "blah.md", "# Blah\n\nfrom the phone\n")
        JGitEngine.sync(a.toOkioPath(), phone)
        write(b, "blah.md", "# Blah\n\nfrom the Mac\n")
        val r = JGitEngine.sync(b.toOkioPath(), mac)
        assertEquals(listOf("blah.md"), r.conflicts)

        val merged = read(b, "blah.md")
        val c = Conflicts.find(merged).single()
        assertEquals("MacBook Air" to "Pixel 9", c.ours.label to c.theirs.label)
        assertEquals("from the Mac\n", c.ours.text)
        assertEquals("from the phone\n", c.theirs.text)

        // The phone gets the same labels: they're in the note, not worked out per device.
        JGitEngine.sync(a.toOkioPath(), phone)
        assertEquals(merged, read(a, "blah.md"))

        // Commits say which device made them.
        Git.open(b).use { git ->
            val messages = git.log().call().map { it.fullMessage }
            assertTrue(messages.toString(), messages.any { it.startsWith("Update blah.md from MacBook Air\n\nDevice: MacBook Air") })
            assertTrue(messages.toString(), messages.any { it.startsWith("Merge with conflicts") && "Device: MacBook Air" in it })
        }
    }

    @Test fun aSideFromElsewhereIsAnotherDevice() {
        Git.init().setBare(true).setDirectory(remote).setInitialBranch("main").call().close()
        val mac = settings("MacBook Air")
        write(a.apply { mkdirs() }, "note.md", "start\n")
        JGitEngine.sync(a.toOkioPath(), mac)

        // Someone edits the note in VS Code and pushes with a message of their own.
        Git.cloneRepository().setURI(remote.toURI().toString()).setDirectory(b).setBranch("main").call().use { git ->
            write(b, "note.md", "from VS Code\n")
            git.add().addFilepattern(".").call()
            git.commit().setMessage("Reword the note").setAuthor("Me", "me@example.com").setSign(false).call()
            git.push().call()
        }
        write(a, "note.md", "from the Mac\n")
        JGitEngine.sync(a.toOkioPath(), mac)

        val c = Conflicts.find(read(a, "note.md")).single()
        assertEquals("MacBook Air" to Conflicts.UNKNOWN_DEVICE, c.ours.label to c.theirs.label)
    }
}
