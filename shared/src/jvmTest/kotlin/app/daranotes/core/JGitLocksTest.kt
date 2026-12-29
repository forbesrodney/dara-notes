package app.daranotes.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Lock files left behind by a sync that was cut off, with JGit. */
class JGitLocksTest {
    private val root: File = Files.createTempDirectory("dara-locks").toFile()
    private val notes = File(root, "notes")
    private val lock = File(notes, ".git/index.lock")

    @After fun cleanUp() {
        root.deleteRecursively()
    }

    private val settings = object : Settings {
        override var remoteUrl = ""
        override var branch = "main"
        override var username = ""
        override var token = ""
        override var authorName = "Me"
        override var authorEmail = "me@example.com"
        override var deviceName = "Mac"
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

    private fun sync() = runBlocking { GitSync.sync(notes.toOkioPath(), settings) }

    private fun startNotesWithLock(ageMinutes: Long) {
        notes.mkdirs()
        File(notes, "one.md").writeText("one\n")
        assertEquals("Committed 1 file(s) locally", sync().getOrThrow())
        File(notes, "one.md").writeText("one, edited\n")
        lock.writeText("half-written")
        lock.setLastModified(System.currentTimeMillis() - ageMinutes * 60_000)
    }

    @Test fun anOldLockIsClearedAndTheNotesSync() {
        startNotesWithLock(ageMinutes = 11)
        assertEquals("Committed 1 file(s) locally", sync().getOrThrow())
        assertEquals("one, edited\n", File(notes, "one.md").readText())
        assertFalse(lock.exists())
    }

    @Test fun aNewLockIsLeftAlone() {
        startNotesWithLock(ageMinutes = 1)
        assertEquals(GitErrors.LOCKED, GitErrors.hint(sync().exceptionOrNull()!!))
        assertTrue(lock.exists())
        assertEquals("one, edited\n", File(notes, "one.md").readText())
    }

    @Test fun leavingWaitsForARunningSync() = runBlocking {
        val saved = GitSync.engine
        val started = CountDownLatch(1)
        val finish = CountDownLatch(1)
        GitSync.engine = object : GitEngine {
            override fun cloneFresh(dir: Path, s: Settings) = Unit
            override fun sync(dir: Path, s: Settings): SyncResult {
                started.countDown()
                finish.await(10, TimeUnit.SECONDS)
                return SyncResult("done")
            }
        }
        try {
            val running = async(Dispatchers.IO) { GitSync.sync(notes.toOkioPath(), settings) }
            assertTrue(started.await(10, TimeUnit.SECONDS))
            // Still running: waiting for it gives up at the time limit, without stopping it.
            assertNull(withTimeoutOrNull(200) { GitSync.awaitRunning() })
            finish.countDown()
            withTimeout(10_000) { GitSync.awaitRunning() }
            assertEquals("done", running.await().getOrThrow())
        } finally {
            finish.countDown()
            GitSync.engine = saved
        }
    }
}
