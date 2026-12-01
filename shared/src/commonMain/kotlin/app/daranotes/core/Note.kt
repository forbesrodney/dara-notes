package app.daranotes.core

data class Note(
    /** Path relative to the repository root, using '/' separators. */
    val path: String,
    val title: String,
    val modified: Long,
    /** The note has merge conflict markers a sync left in it (see [Conflicts]). */
    val conflicted: Boolean = false,
) {
    /** Foam identifier: file name without extension. */
    val id: String get() = path.substringAfterLast('/').removeSuffix(".md")
}

/** Repository name from a clone URL: `https://github.com/me/dev-notes.git` → `dev-notes`. */
internal fun repoName(url: String): String? =
    url.trim().trimEnd('/').substringAfterLast('/').substringAfterLast(':').removeSuffix(".git").ifBlank { null }
