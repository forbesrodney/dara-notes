package app.daranotes.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConflictsTest {
    private val note = """
        # Groceries

        <<<<<<< Pixel 9
        - milk
        - eggs
        =======
        - oat milk
        >>>>>>> MacBook Air

        Done.

    """.trimIndent()

    @Test fun findsAConflictWithItsSidesAndLine() {
        val c = Conflicts.find(note).single()
        assertEquals(3, c.line)
        assertEquals(Conflicts.Side("Pixel 9", "- milk\n- eggs\n"), c.ours)
        assertEquals(Conflicts.Side("MacBook Air", "- oat milk\n"), c.theirs)
        assertNull(c.base)
        assertTrue(note.substring(c.start, c.end).startsWith("<<<<<<< Pixel 9\n"))
        assertTrue(note.substring(c.start, c.end).endsWith(">>>>>>> MacBook Air\n"))
    }

    @Test fun keepsEitherSideOrBoth() {
        val c = Conflicts.find(note).single()
        assertEquals("# Groceries\n\n- milk\n- eggs\n\nDone.\n", Conflicts.resolve(note, c, Conflicts.Keep.OURS))
        assertEquals("# Groceries\n\n- oat milk\n\nDone.\n", Conflicts.resolve(note, c, Conflicts.Keep.THEIRS))
        assertEquals(
            "# Groceries\n\n- milk\n- eggs\n- oat milk\n\nDone.\n",
            Conflicts.resolve(note, c, Conflicts.Keep.BOTH),
        )
    }

    @Test fun findsSeveralAndLineNumbersFollowEarlierFixes() {
        val text = "a\n<<<<<<< X\n1\n=======\n2\n>>>>>>> Y\nb\n<<<<<<< X\n3\n=======\n4\n>>>>>>> Y\n"
        val both = Conflicts.find(text)
        assertEquals(listOf(2, 8), both.map { it.line })
        val after = Conflicts.resolve(text, both[0], Conflicts.Keep.THEIRS)
        assertEquals(listOf(4), Conflicts.find(after).map { it.line })
        assertEquals("a\n2\nb\n4\n", Conflicts.resolve(after, Conflicts.find(after)[0], Conflicts.Keep.THEIRS))
    }

    @Test fun emptySidesAndDiff3Base() {
        val text = "<<<<<<< A\n=======\nkept\n>>>>>>> B\n"
        val c = Conflicts.find(text).single()
        assertEquals("", c.ours.text)
        assertEquals("", Conflicts.resolve(text, c, Conflicts.Keep.OURS))

        val diff3 = "<<<<<<< A\nmine\n||||||| base\nold\n=======\ntheirs\n>>>>>>> B\n"
        val d = Conflicts.find(diff3).single()
        assertEquals("mine\n", d.ours.text)
        assertEquals("old\n", d.base)
        assertEquals("theirs\n", d.theirs.text)
    }

    @Test fun ignoresLookalikesAndIncompleteBlocks() {
        assertTrue(Conflicts.find("<<<<<<<< eight\n=======\n>>>>>>> B\n").isEmpty())
        assertTrue(Conflicts.find("<<<<<<< A\nno split\n>>>>>>> B\n").isEmpty())
        assertTrue(Conflicts.find("<<<<<<< A\nx\n=======\ny\n").isEmpty())
        // A heading underline is "=======" too, but outside a block it means nothing.
        assertTrue(Conflicts.find("Title\n=======\n").isEmpty())
        // An unfinished block before a complete one doesn't hide it.
        val text = "<<<<<<< A\nx\n<<<<<<< C\ny\n=======\nz\n>>>>>>> D\n"
        assertEquals("C", Conflicts.find(text).single().ours.label)
    }

    @Test fun windowsLineEndings() {
        val text = "<<<<<<< A\r\nx\r\n=======\r\ny\r\n>>>>>>> B\r\nafter\r\n"
        val c = Conflicts.find(text).single()
        assertEquals("A", c.ours.label)
        assertEquals("x\r\n", c.ours.text)
        assertEquals("y\r\nafter\r\n", Conflicts.resolve(text, c, Conflicts.Keep.THEIRS))
    }

    @Test fun noLineBreakAfterTheLastMarker() {
        val text = "a\n<<<<<<< A\nx\n=======\ny\n>>>>>>> B"
        val c = Conflicts.find(text).single()
        assertEquals("a\ny", Conflicts.resolve(text, c, Conflicts.Keep.THEIRS))
    }

    @Test fun relabelsOnlyGitsOwnLabels() {
        val text = "<<<<<<< HEAD\nx\n=======\ny\n>>>>>>> refs/remotes/origin/main\n" +
            "<<<<<<< Old Phone\np\n=======\nq\n>>>>>>> Old Mac\n"
        val labeled = Conflicts.relabel(text, "HEAD", "refs/remotes/origin/main", "Pixel 9", "MacBook Air")
        assertEquals(
            listOf("Pixel 9" to "MacBook Air", "Old Phone" to "Old Mac"),
            Conflicts.find(labeled).map { it.ours.label to it.theirs.label },
        )
        assertEquals("plain\n", Conflicts.relabel("plain\n", "HEAD", "x", "a", "b"))
    }

    @Test fun deviceNames() {
        assertEquals("Rodney's Pixel", DeviceNames.clean("  Rodney's\n  Pixel  "))
        assertEquals(40, DeviceNames.clean("x".repeat(100)).length)
        val message = DeviceNames.commitMessage("Update blah.md from Pixel 9", "Pixel 9")
        assertEquals("Update blah.md from Pixel 9\n\nDevice: Pixel 9\n", message)
        assertEquals("Pixel 9", DeviceNames.fromCommitMessage(message))
        // Commits from before the trailer: the name at the end of the subject.
        assertEquals("macOS", DeviceNames.fromCommitMessage("Update a.md, b.md from macOS"))
        // Made elsewhere, such as in VS Code.
        assertNull(DeviceNames.fromCommitMessage("Fix typo in groceries"))
    }

    @Test fun deviceNameComesFromSettingsThenSystemThenPlatform() {
        val s = TestSettingsForConflicts()
        val saved = GitSync.systemDeviceName
        try {
            GitSync.systemDeviceName = "  Pixel 9 "
            assertEquals("Pixel 9", GitSync.deviceName(s))
            s.deviceName = "Work phone"
            assertEquals("Work phone", GitSync.deviceName(s))
            s.deviceName = ""
            GitSync.systemDeviceName = ""
            assertEquals(GitSync.clientName, GitSync.deviceName(s))
        } finally {
            GitSync.systemDeviceName = saved
        }
    }
}

private class TestSettingsForConflicts : Settings {
    override var remoteUrl = ""
    override var branch = "main"
    override var username = ""
    override var token = ""
    override var authorName = ""
    override var authorEmail = ""
    override var deviceName = ""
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
