package app.daranotes.core

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals

class GitLocksTest {
    private val fs = FakeFileSystem()
    private val notes = "/notes".toPath()

    private fun file(path: String) {
        fs.createDirectories((notes / path).parent!!)
        fs.write(notes / path) { writeUtf8("x") }
    }

    private fun files() = fs.listRecursively(notes).filter { fs.metadata(it).isRegularFile }
        .map { it.relativeTo(notes).toString() }.toSet()

    private val locks = listOf(".git/index.lock", ".git/HEAD.lock", ".git/config.lock", ".git/refs/heads/main.lock")
    private val kept = listOf(".git/index", ".git/HEAD", ".git/refs/heads/main", "one.md", "flake.lock")

    @Test fun clearsOnlyGitsLocks() {
        (locks + kept).forEach(::file)
        GitLocks.clearLeftover(fs, notes, minAgeMillis = 0)
        assertEquals(kept.toSet(), files())
    }

    @Test fun leavesNewLocksAlone() {
        (locks + kept).forEach(::file)
        val made = fs.metadata(notes / ".git/index.lock").lastModifiedAtMillis!!
        GitLocks.clearLeftover(fs, notes, minAgeMillis = 600_000, now = made + 500_000)
        assertEquals((locks + kept).toSet(), files())
        GitLocks.clearLeftover(fs, notes, minAgeMillis = 600_000, now = made + 700_000)
        assertEquals(kept.toSet(), files())
    }

    @Test fun noRepositoryYet() = GitLocks.clearLeftover(fs, notes, minAgeMillis = 0)
}
