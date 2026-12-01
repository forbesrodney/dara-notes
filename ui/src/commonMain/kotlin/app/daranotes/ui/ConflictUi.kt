package app.daranotes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.daranotes.core.Conflicts

/** Material "merge_type" icon (two paths joining), for merge conflicts. */
val MergeIcon: ImageVector by lazy {
    menuIcon(
        "Merge",
        "M17,20.41L18.41,19 15,15.59 13.59,17 17,20.41zM7.5,8H11v5.59L5.59,19 7,20.41l6,-6V8h3.5L12,3.5 7.5,8z",
    )
}

/** The chip under the toolbar with the note's merge conflicts; tap for the list. */
@Composable
fun ConflictChip(count: Int, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(if (count == 1) "1 merge conflict" else "$count merge conflicts") },
        leadingIcon = { Icon(MergeIcon, null, Modifier.size(18.dp)) },
    )
}

/**
 * The names to show for a conflict's two sides. Two devices can have the same name (two
 * phones both called "iPhone"); then they're told apart by order, as the note shows them.
 */
fun sideNames(c: Conflicts.Conflict): Pair<String, String> {
    // Conflicts from before sides were named after devices (or merged by other Git tools)
    // carry Git's own labels, "HEAD" and a branch or commit, which mean nothing to most people.
    fun gitLabel(label: String) = label.isBlank() || label == "HEAD" || label.startsWith("refs/") ||
        label.matches(Regex("[0-9a-f]{7,40}"))
    if (gitLabel(c.ours.label) || gitLabel(c.theirs.label)) return "first version" to "second version"
    val first = c.ours.label
    val second = c.theirs.label
    return if (first.equals(second, ignoreCase = true)) "$first (first)" to "$second (second)" else first to second
}

/**
 * The note's merge conflicts. Each shows the start of both versions, named after the device
 * each came from, with buttons to keep one or both. The list follows the note: after a fix,
 * the rest move up, and the dialog closes when none are left.
 */
@Composable
fun ConflictsDialog(
    conflicts: List<Conflicts.Conflict>,
    onDismiss: () -> Unit,
    onJump: (Conflicts.Conflict) -> Unit,
    onKeep: (Conflicts.Conflict, Conflicts.Keep) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Merge conflicts") },
        text = {
            Column {
                Text(
                    "Two devices changed the same lines before they synced, so the note has both " +
                        "versions. Keep one, or both, one after the other. To combine them by hand, " +
                        "go to the conflict and edit it: delete the version you don't want and the " +
                        "marker lines (<<<<<<<, ======= and >>>>>>>).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(Modifier.heightIn(max = 460.dp).padding(top = 8.dp)) {
                    itemsIndexed(conflicts, key = { _, c -> "${c.start}:${c.line}" }) { i, c ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        ConflictEntry(c, onJump = { onJump(c) }, onKeep = { keep -> onKeep(c, keep) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun ConflictEntry(c: Conflicts.Conflict, onJump: () -> Unit, onKeep: (Conflicts.Keep) -> Unit) {
    val (first, second) = sideNames(c)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Merge conflict around line ${c.line}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onJump).padding(vertical = 4.dp),
        )
        SidePreview(first, c.ours.text)
        OutlinedButton(onClick = { onKeep(Conflicts.Keep.OURS) }, modifier = Modifier.fillMaxWidth()) {
            Text("Keep $first", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(2.dp))
        SidePreview(second, c.theirs.text)
        OutlinedButton(onClick = { onKeep(Conflicts.Keep.THEIRS) }, modifier = Modifier.fillMaxWidth()) {
            Text("Keep $second", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(onClick = { onKeep(Conflicts.Keep.BOTH) }, modifier = Modifier.fillMaxWidth()) {
            Text("Keep both", maxLines = 1)
        }
    }
}

/** One side's device name and the start of its text, so sides can be told apart by content. */
@Composable
private fun SidePreview(name: String, text: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(name, style = MaterialTheme.typography.labelMedium)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        ) {
            val body = text.trimEnd('\n', '\r')
            Text(
                body.ifEmpty { "(nothing: these lines were deleted)" },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = if (body.isEmpty()) null else FontFamily.Monospace,
                fontStyle = if (body.isEmpty()) FontStyle.Italic else null,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}
