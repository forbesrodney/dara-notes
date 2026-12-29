package app.daranotes.core

import okio.FileSystem
import okio.Path

/**
 * Git's lock files. Git makes one (`index.lock`, say) while it changes a file and removes it
 * after, but an app that crashes or is stopped in between leaves it behind, and every later
 * sync then fails until it's deleted. Deleting one loses no notes: it holds only Git's
 * half-written copy of its own file, and each sync stages everything again.
 */
internal object GitLocks {
    /** Deletes the lock files in the repository at [dir] that are at least [minAgeMillis] old. */
    fun clearLeftover(fs: FileSystem, dir: Path, minAgeMillis: Long, now: Long = Dates.nowMillis()) {
        val git = dir / ".git"
        val refs = git / "refs"
        val candidates = fs.listOrNull(git).orEmpty() +
            if (fs.exists(refs)) fs.listRecursively(refs).toList() else emptyList()
        for (file in candidates) {
            // Git doesn't allow a branch or tag name to end in ".lock", so these are all locks.
            if (!file.name.endsWith(".lock")) continue
            // If a lock can't be read or deleted, leave it; the sync then says what's wrong.
            runCatching {
                val meta = fs.metadata(file)
                val age = meta.lastModifiedAtMillis?.let { now - it }
                val oldEnough = minAgeMillis <= 0 || (age != null && age >= minAgeMillis)
                if (meta.isRegularFile && oldEnough) fs.delete(file)
            }
        }
    }
}
