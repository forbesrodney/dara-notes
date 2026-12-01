package app.daranotes.core

/**
 * Git's merge conflicts in a note: finding them, resolving one, and naming each side after
 * the device it came from.
 *
 * When two devices change the same lines between syncs, the merge keeps both versions in the
 * note between marker lines:
 *
 *     <<<<<<< Pixel 9
 *     The line as the Pixel had it.
 *     =======
 *     The line as the MacBook had it.
 *     >>>>>>> MacBook Air
 *
 * Git labels the sides "HEAD" and the remote branch; the merging device relabels them with
 * device names ([relabel]) before committing, so the note makes sense on every device, not
 * just the one that merged.
 */
object Conflicts {
    /** One side of a conflict: the label after its marker, and its lines (each ending in \n). */
    data class Side(val label: String, val text: String)

    /**
     * A conflict block. [start] and [end] are character offsets of the whole block, from the
     * start of its first marker line to just after its last marker line's line break. [line] is
     * the 1-based line of the first marker. [base] is the common ancestor's text, present only
     * in diff3-style conflicts (a "|||||||" section).
     */
    data class Conflict(
        val start: Int,
        val end: Int,
        val line: Int,
        val ours: Side,
        val theirs: Side,
        val base: String? = null,
    )

    enum class Keep { OURS, THEIRS, BOTH }

    private const val OURS = "<<<<<<<"
    private const val BASE = "|||||||"
    private const val SPLIT = "======="
    private const val THEIRS = ">>>>>>>"

    /** The marker on a line, and the label after it, or null if the line isn't one. */
    private fun marker(line: String, marker: String): String? {
        val l = line.removeSuffix("\r")
        if (!l.startsWith(marker)) return null
        if (l.length == marker.length) return ""
        if (l[marker.length] != ' ') return null
        return l.substring(marker.length + 1).trim()
    }

    /** The note's conflicts, in order. Incomplete blocks (a marker missing) are ignored. */
    fun find(text: String): List<Conflict> {
        if (!text.contains(OURS)) return emptyList()
        val found = mutableListOf<Conflict>()
        // Each line with its start offset and the offset after its line break.
        val lines = mutableListOf<Triple<String, Int, Int>>()
        var at = 0
        while (at < text.length) {
            val nl = text.indexOf('\n', at)
            val end = if (nl < 0) text.length else nl + 1
            lines += Triple(text.substring(at, if (nl < 0) text.length else nl), at, end)
            at = end
        }
        var i = 0
        while (i < lines.size) {
            val oursLabel = marker(lines[i].first, OURS)
            if (oursLabel == null) { i++; continue }
            // Collect up to the closing marker; give up on this block at another opening one.
            var baseAt = -1
            var splitAt = -1
            var closeAt = -1
            var j = i + 1
            while (j < lines.size) {
                val l = lines[j].first
                when {
                    marker(l, OURS) != null -> break
                    splitAt < 0 && baseAt < 0 && marker(l, BASE) != null -> baseAt = j
                    splitAt < 0 && l.removeSuffix("\r") == SPLIT -> splitAt = j
                    splitAt >= 0 && marker(l, THEIRS) != null -> { closeAt = j; break }
                }
                j++
            }
            if (splitAt < 0 || closeAt < 0) { i = maxOf(j, i + 1); continue }
            fun body(from: Int, to: Int) =
                if (from >= to) "" else text.substring(lines[from].second, lines[to - 1].third)
            val oursEnd = if (baseAt >= 0) baseAt else splitAt
            found += Conflict(
                start = lines[i].second,
                end = lines[closeAt].third,
                line = i + 1,
                ours = Side(oursLabel, body(i + 1, oursEnd)),
                theirs = Side(marker(lines[closeAt].first, THEIRS)!!, body(splitAt + 1, closeAt)),
                base = if (baseAt >= 0) body(baseAt + 1, splitAt) else null,
            )
            i = closeAt + 1
        }
        return found
    }

    /** Whether [text] has a complete conflict block. */
    fun has(text: String): Boolean = find(text).isNotEmpty()

    /**
     * [text] with [conflict] replaced by the side(s) to [keep]. Both keeps the first side,
     * then the second. The conflict must have come from [find] on this same text.
     */
    fun resolve(text: String, conflict: Conflict, keep: Keep): String {
        val kept = when (keep) {
            Keep.OURS -> conflict.ours.text
            Keep.THEIRS -> conflict.theirs.text
            Keep.BOTH -> conflict.ours.text + conflict.theirs.text
        }
        // A block at the very end with no line break after its last marker: don't leave the
        // kept text's own final line break dangling where the note had none.
        val trimmed = if (conflict.end == text.length && !text.endsWith('\n')) kept.removeSuffix("\n") else kept
        return text.substring(0, conflict.start) + trimmed + text.substring(conflict.end)
    }

    /**
     * Renames the sides Git labeled [fromOurs] and [fromTheirs] to [toOurs] and [toTheirs].
     * Only marker lines with exactly those labels change, so an older conflict that was never
     * resolved keeps the names it already has.
     */
    fun relabel(text: String, fromOurs: String, fromTheirs: String, toOurs: String, toTheirs: String): String {
        if (!text.contains(OURS)) return text
        return text.split('\n').joinToString("\n") { line ->
            val cr = if (line.endsWith('\r')) "\r" else ""
            when {
                marker(line, OURS) == fromOurs -> "$OURS $toOurs$cr"
                marker(line, THEIRS) == fromTheirs -> "$THEIRS $toTheirs$cr"
                else -> line
            }
        }
    }

    /** The label for the other side when no commit says which device it came from. */
    const val UNKNOWN_DEVICE = "another device"
}

/** Device names: in commit messages, and as the labels of merge conflicts. */
object DeviceNames {
    /** At most this many characters, so a label stays readable on a phone. */
    private const val MAX = 40

    /**
     * [name] made safe for a commit message and a conflict label: one line, single spaces,
     * no leading or trailing space, and not too long. Blank if nothing usable is left.
     */
    fun clean(name: String): String =
        name.replace(Regex("\\s+"), " ").trim().take(MAX).trim()

    /**
     * The device a commit came from: its "Device:" trailer, else the name at the end of the
     * app's older "Update ... from Android" subject. Null for commits made elsewhere.
     */
    fun fromCommitMessage(message: String): String? {
        val lines = message.trimEnd().lines()
        lines.asReversed().firstOrNull { it.startsWith(TRAILER) }
            ?.let { return clean(it.removePrefix(TRAILER)).ifBlank { null } }
        val subject = lines.firstOrNull().orEmpty()
        if (subject.startsWith("Update ") && subject.contains(" from ")) {
            return clean(subject.substringAfterLast(" from ")).ifBlank { null }
        }
        return null
    }

    /** A commit message with [subject] and the "Device:" trailer naming [device]. */
    fun commitMessage(subject: String, device: String): String = "$subject\n\n$TRAILER$device\n"

    private const val TRAILER = "Device: "
}
