package app.daranotes.ui

import app.daranotes.core.NoteRepository
import app.daranotes.core.ioDispatcher
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.daranotes.MainViewModel
import app.daranotes.Screen
import app.daranotes.core.FolderNode
import app.daranotes.core.TemplateFile
import app.daranotes.core.Note
import app.daranotes.core.NoteTree
import app.daranotes.core.SyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(vm: MainViewModel, snackbar: SnackbarHostState) {
    val notes by vm.notes.collectAsState()
    val sync by vm.syncState.collectAsState()
    // Notes with merge conflict markers, from their text: they stay listed until fixed.
    val conflicted = remember(notes) { notes.filter { it.conflicted } }
    var query by rememberSaveable { mutableStateOf("") }
    // Create note from template: the templates to pick from, then the one picked, which asks
    // for a title in a dialog of its own. That opens a moment after the list closes: opened at
    // once, the click that picked the template dismissed it on the desktop, and in the list's
    // own dialog its text field drew no cursor.
    var templates by remember { mutableStateOf<List<TemplateFile>?>(null) }
    var picked by remember { mutableStateOf<TemplateFile?>(null) }
    var fromTemplate by remember { mutableStateOf<TemplateFile?>(null) }
    LaunchedEffect(picked) {
        val t = picked ?: return@LaunchedEffect
        delay(250)
        picked = null
        fromTemplate = t
    }
    var toDelete by remember { mutableStateOf<Note?>(null) }
    var menuFor by remember { mutableStateOf<Note?>(null) }
    var toRename by remember { mutableStateOf<Note?>(null) }
    var toMove by remember { mutableStateOf<Note?>(null) }
    var filtered by remember { mutableStateOf(notes) }
    val treeView by vm.notesTreeView
    var expanded by vm.notesExpanded

    LaunchedEffect(Unit) { vm.refresh() }
    // The counts beside Tags, Orphaned notes and Placeholders in the menu, as Foam shows them
    // on its panels: worked out in the background whenever the notes change.
    var overview by remember { mutableStateOf<NoteRepository.Overview?>(null) }
    LaunchedEffect(notes) { overview = withContext(ioDispatcher) { runCatching { vm.repo.overview() }.getOrNull() } }
    val listState = vm.notesListState
    LaunchedEffect(notes, query) {
        val updated = withContext(ioDispatcher) { vm.repo.search(query, notes) }
        // The list keeps its place by item, so a note that moves to the top (just edited or
        // synced) would land above the visible area. If we were at the top, stay there.
        val atTop = listState.firstVisibleItemIndex == 0
        filtered = updated
        if (atTop) listState.scrollToItem(0)
    }
    val indexPath = vm.settings.indexFile
    val index = notes.firstOrNull { it.path.equals(indexPath, ignoreCase = true) }

    val desktop = vm.platform.desktop

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        // The app's name opens the About box (as does Settings, where it's easier to find).
                        Tip("About Dara Notes") {
                            Text(
                                "Dara Notes",
                                maxLines = 1,
                                modifier = Modifier.clickable { vm.aboutShown.value = true },
                            )
                        }
                        syncSubtitle(sync, conflicted.isNotEmpty())?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    if (index != null) {
                        Tip("Open ${index.path}") {
                            IconButton(onClick = { vm.openPath(index.path) }) {
                                Icon(Icons.Default.Home, contentDescription = "Open ${index.path}")
                            }
                        }
                    }
                    // On the desktop, Today (Cmd+D) and New note (Cmd+N) follow Home; on phones
                    // and tablets they float at the bottom, within thumb's reach.
                    if (desktop) {
                        Tip(withShortcut("Today's note", "D")) {
                            IconButton(onClick = vm::openDailyNote) {
                                Icon(TodayIcon, contentDescription = "Today's note")
                            }
                        }
                        Tip(withShortcut("New note", "N")) {
                            IconButton(onClick = vm::requestNewNote) {
                                Icon(Icons.Default.Add, contentDescription = "New note")
                            }
                        }
                    }
                    Tip("Graph") {
                        IconButton(onClick = { vm.navigate(Screen.Graph()) }) {
                            Icon(GraphIcon, contentDescription = "Graph")
                        }
                    }
                    // Sync stays on the desktop's toolbar; phones and tablets have pull to
                    // refresh, so there it's in the menu with the screens you visit less.
                    if (desktop) {
                        Tip(if (sync.running) "Syncing…" else "Sync now") {
                            IconButton(onClick = vm::syncNow, enabled = !sync.running) {
                                if (sync.running) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Default.Refresh, contentDescription = "Sync now")
                            }
                        }
                    }
                    Box {
                        var more by remember { mutableStateOf(false) }
                        // The templates to offer, looked up again each time the menu opens, so
                        // Create note from template is disabled when there are none.
                        var available by remember { mutableStateOf<List<TemplateFile>>(emptyList()) }
                        LaunchedEffect(more) {
                            available = withContext(ioDispatcher) { vm.repo.foam.templates() }
                        }
                        Tip("More options") {
                            IconButton(onClick = { more = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More options")
                            }
                        }
                        DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                            if (!desktop) {
                                DropdownMenuItem(
                                    text = { Text("Sync now") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                    enabled = !sync.running,
                                    onClick = { more = false; vm.syncNow() },
                                )
                                HorizontalDivider()
                            }
                            DropdownMenuItem(
                                text = { Text("Create note from template") },
                                leadingIcon = { Icon(NoteFromTemplateIcon, null) },
                                enabled = available.isNotEmpty(),
                                onClick = { more = false; templates = available },
                            )
                            DropdownMenuItem(
                                text = { Text("Templates") },
                                leadingIcon = { Icon(VariableIcon, null) },
                                onClick = { more = false; vm.navigate(Screen.Templates) },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Calendar") },
                                leadingIcon = { Icon(CalendarIcon, null) },
                                onClick = { more = false; vm.navigate(Screen.Calendar) },
                            )
                            DropdownMenuItem(
                                text = { Text("Tags") },
                                trailingIcon = { MenuCount(overview?.tags) },
                                leadingIcon = { Icon(TagIcon, null) },
                                onClick = { more = false; vm.navigate(Screen.Tags) },
                            )
                            DropdownMenuItem(
                                text = { Text("Orphaned notes") },
                                trailingIcon = { MenuCount(overview?.orphans) },
                                leadingIcon = { Icon(OrphanIcon, null) },
                                onClick = { more = false; vm.navigate(Screen.Orphans) },
                            )
                            DropdownMenuItem(
                                text = { Text("Placeholders") },
                                trailingIcon = { MenuCount(overview?.placeholders) },
                                leadingIcon = { Icon(PlaceholderIcon, null) },
                                onClick = { more = false; vm.navigate(Screen.Placeholders) },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { more = false; vm.navigate(Screen.Settings) },
                            )
                            DropdownMenuItem(
                                text = { Text("Help") },
                                leadingIcon = { Icon(HelpIcon, null) },
                                onClick = { more = false; vm.navigate(Screen.Help()) },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (desktop) return@Scaffold
            // Two matching buttons: the same height, and as wide as the wider of the two.
            Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ListActionButton(TodayIcon, "Today", vm::openDailyNote)
                ListActionButton(Icons.Default.Add, "New note", vm::requestNewNote)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SyncStatusLine(sync, conflicted) { vm.openPath(it.path, startEditing = true) }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Search notes") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).arrowsMoveCursor(),
                )
                Tip(if (treeView) "Show as list" else "Show by folder") {
                    IconButton(onClick = { vm.setNotesTreeView(!treeView) }) {
                        if (treeView) Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Show as list")
                        else Icon(FolderIcon, contentDescription = "Show by folder")
                    }
                }
            }

            // One note in either view; a long press or right-click opens Rename / Move / Delete.
            val noteItem: @Composable (Note, Dp, String) -> Unit = { note, indent, details ->
                Box {
                    ListItem(
                        headlineContent = { Text(note.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        // A shape and words, not just a color, mark a note with a merge conflict.
                        leadingContent = if (note.conflicted) {
                            { Icon(MergeIcon, contentDescription = "Merge conflict") }
                        } else {
                            null
                        },
                        supportingContent = {
                            Text(
                                (if (note.conflicted) "Merge conflict · " else "") +
                                    details + " · " + relativeTime(note.modified),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        modifier = Modifier
                            .onRightClick { menuFor = note }
                            .combinedClickable(
                                // Straight to editing, where the merge conflict chip is.
                                onClick = { vm.openPath(note.path, startEditing = note.conflicted) },
                                onLongClick = { menuFor = note },
                            )
                            .padding(start = indent),
                    )
                    DropdownMenu(
                        expanded = menuFor == note,
                        onDismissRequest = { menuFor = null },
                        offset = DpOffset(16.dp, 0.dp),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { menuFor = null; toRename = note },
                        )
                        DropdownMenuItem(
                            text = { Text("Move to folder") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                            onClick = { menuFor = null; toMove = note },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                            onClick = { menuFor = null; toDelete = note },
                        )
                    }
                }
            }
            val empty: @Composable () -> Unit = {
                Text(
                    if (query.isBlank()) "No notes yet. Tap “New note” or the calendar for today's note."
                    else "No matches",
                    modifier = Modifier.padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PullToRefreshBox(
                isRefreshing = sync.running,
                onRefresh = vm::syncNow,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (!treeView) {
                    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 160.dp)) {
                        items(filtered, key = { it.path }) { note ->
                            noteItem(note, 0.dp, note.path)
                            HorizontalDivider()
                        }
                        if (filtered.isEmpty()) item { empty() }
                    }
                } else {
                    // While searching, every folder with a match is open.
                    val searching = query.isNotBlank()
                    val rows = remember(filtered, expanded, searching) {
                        treeRows(NoteTree.build(filtered)) { searching || it in expanded }
                    }
                    LazyColumn(Modifier.fillMaxSize(), state = vm.notesTreeListState, contentPadding = PaddingValues(bottom = 160.dp)) {
                        items(rows, key = { it.key }) { row ->
                            when (row) {
                                is TreeRow.Folder -> FolderLine(row) {
                                    if (!searching) {
                                        val p = row.folder.path
                                        expanded = if (p in expanded) expanded - p else expanded + p
                                    }
                                }
                                // Notes line up with the folder icons at the same level.
                                is TreeRow.File -> noteItem(row.note, 20.dp + TREE_INDENT * row.depth, row.note.path.substringAfterLast('/'))
                            }
                        }
                        if (rows.isEmpty()) item { empty() }
                    }
                }
            }
        }
    }

    templates?.let { list ->
        TemplatePickerDialog(
            list,
            onDismiss = { templates = null },
            onEdit = { templates = null; vm.navigate(Screen.Templates) },
        ) { t ->
            templates = null
            // A template that names the note itself (by the date, say) needs no title.
            if (t.needsTitle) picked = t else vm.createNote("", t.path)
        }
    }
    fromTemplate?.let { template ->
        NewNoteDialog(
            linked = vm.settings.linkFromIndex,
            heading = "New note from ${template.name}",
            onDismiss = { fromTemplate = null },
            onCreate = { title ->
                fromTemplate = null
                vm.createNote(title, template.path)
            },
        )
    }
    toRename?.let { note ->
        RenameNoteDialog(vm, note.path, onDismiss = { toRename = null }) { newPath ->
            toRename = null
            vm.relocateNote(note.path, newPath)
        }
    }
    toMove?.let { note ->
        MoveNoteDialog(vm, note.path, onDismiss = { toMove = null }) { newPath ->
            toMove = null
            vm.relocateNote(note.path, newPath)
        }
    }
    toDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete note?") },
            text = { Text("${note.path} will be deleted and the deletion synced.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteNote(note.path); toDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

/** Routine sync status, for under the note list's title: "Syncing…" or "Synced 5 min ago". */
private fun syncSubtitle(sync: SyncState, conflicted: Boolean): String? = when {
    sync.running -> "Syncing…"
    sync.lastError != null -> "Sync failed"
    conflicted || sync.conflicts.isNotEmpty() -> "Synced, with conflicts"
    sync.lastSyncAt > 0 -> "Synced ${relativeTime(sync.lastSyncAt)}"
    else -> null
}

/**
 * A sync problem, across the top of the note list: the error, or the notes with merge
 * conflicts. It's shown only while there is one, since the routine status fits under the
 * title. Conflicted notes come from their text ([conflicted]), so the warning stays until
 * they're fixed; other files with conflicts are only known from the sync that made them.
 * Tapping a conflict warning opens the first conflicted note.
 */
@Composable
fun SyncStatusLine(sync: SyncState, conflicted: List<Note> = emptyList(), onOpen: (Note) -> Unit = {}) {
    val notePaths = conflicted.map { it.path }
    val others = sync.conflicts.filter { it !in notePaths && !it.endsWith(".md", ignoreCase = true) }
    val all = notePaths + others
    val text = when {
        sync.running -> null
        sync.lastError != null -> "Sync error: ${sync.lastHint ?: sync.lastError}"
        all.isNotEmpty() -> "Merge conflicts to resolve: ${all.joinToString()}"
        else -> null
    } ?: return
    val error = sync.lastError != null
    ListItem(
        leadingContent = {
            if (error) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            else Icon(MergeIcon, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        },
        headlineContent = {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = if (!error && conflicted.isNotEmpty()) Modifier.clickable { onOpen(conflicted.first()) } else Modifier,
    )
}

@Composable
internal fun NewNoteDialog(
    linked: Boolean,
    onDismiss: () -> Unit,
    heading: String = "New note",
    onCreate: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val create = { onCreate(title.trim()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    keyboardOptions = DoneKeyboard,
                    keyboardActions = doneAction(title.isNotBlank(), create),
                    modifier = Modifier.focusRequester(focus).onEnter(title.isNotBlank(), create).arrowsMoveCursor(),
                )
                if (linked) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "It will be linked from the index automatically.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            DefaultActionButton("Create", title.isNotBlank(), create)
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The templates in .foam/templates, by name with their descriptions; tap one to use it. */
@Composable
private fun TemplatePickerDialog(templates: List<TemplateFile>, onDismiss: () -> Unit, onEdit: () -> Unit, onPick: (TemplateFile) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create note from template") },
        text = {
            LazyColumn {
                items(templates, key = { it.path }) { t ->
                    ListItem(
                        headlineContent = { Text(t.name) },
                        supportingContent = t.description?.let { d -> { Text(d) } },
                        // The dialog's own color, not a lighter band per row.
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onPick(t) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onEdit) { Text("Edit templates") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private val TREE_INDENT = 20.dp

private sealed interface TreeRow {
    val key: String
    data class Folder(val folder: FolderNode, val depth: Int, val open: Boolean) : TreeRow {
        override val key get() = "folder:" + folder.path
    }
    data class File(val note: Note, val depth: Int) : TreeRow {
        override val key get() = "note:" + note.path
    }
}

/** Flattens the folder tree into rows: folders first, then notes, descending into open folders. */
private fun treeRows(root: FolderNode, isOpen: (String) -> Boolean): List<TreeRow> = buildList {
    fun add(folder: FolderNode, depth: Int) {
        for (sub in folder.folders) {
            val open = isOpen(sub.path)
            add(TreeRow.Folder(sub, depth, open))
            if (open) add(sub, depth + 1)
        }
        folder.notes.forEach { add(TreeRow.File(it, depth)) }
    }
    add(root, 0)
}

@Composable
private fun FolderLine(row: TreeRow.Folder, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(start = 8.dp + TREE_INDENT * row.depth, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (row.open) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = if (row.open) "Collapse" else "Expand",
        )
        Spacer(Modifier.width(4.dp))
        Icon(FolderIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            row.folder.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            row.folder.noteCount.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One of the note list's floating buttons. They share a width (the column's), so the icon and
 * label sit at the start, lining up from one button to the next.
 */
@Composable
private fun ListActionButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    ExtendedFloatingActionButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text(label)
        Spacer(Modifier.weight(1f))
    }
}

internal fun menuIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
        .build()

/** Material "file_copy" icon (a page in front of another), for Create note from template. */
val NoteFromTemplateIcon: ImageVector by lazy {
    menuIcon(
        "Note from template",
        "M16,1H4c-1.1,0 -2,0.9 -2,2v14h2V3h12V1z" +
            "M15,5l6,6v10c0,1.1 -0.9,2 -2,2H7.99C6.89,23 6,22.1 6,21l0.01,-14c0,-1.1 0.89,-2 1.99,-2h7z" +
            "M14,12h5.5L14,6.5V12z",
    )
}

/** Material "label" icon, for Tags (not in material-icons-core). */
val TagIcon: ImageVector by lazy {
    menuIcon(
        "Tag",
        "M17.63,5.84C17.27,5.33 16.67,5 16,5L5,5.01C3.9,5.01 3,5.9 3,7v10c0,1.1 0.9,1.99 2,1.99L16,19" +
            "c0.67,0 1.27,-0.33 1.63,-0.84L22,12l-4.37,-6.16z",
    )
}

/** Material "today" icon (a calendar with one day marked), for Today's note. */
val TodayIcon: ImageVector by lazy {
    menuIcon(
        "Today",
        "M19,3h-1V1h-2v2H8V1H6v2H5C3.89,3 3.01,3.9 3.01,5L3,19c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V5" +
            "c0,-1.1 -0.9,-2 -2,-2zM19,19H5V8h14V19zM7,10h5v5H7V10z",
    )
}

/** Material "calendar_month" icon, for the Calendar. */
val CalendarIcon: ImageVector by lazy {
    menuIcon(
        "Calendar",
        "M19,4h-1V2h-2v2H8V2H6v2H5C3.89,4 3.01,4.9 3.01,6L3,20c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6" +
            "C21,4.9 20.1,4 19,4zM19,20H5V10h14V20zM9,14H7v-2h2V14zM13,14h-2v-2h2V14zM17,14h-2v-2h2V14z" +
            "M9,18H7v-2h2V18zM13,18h-2v-2h2V18zM17,18h-2v-2h2V18z",
    )
}

/** Material "link_off" icon, for Orphaned notes (notes nothing links to). */
val OrphanIcon: ImageVector by lazy {
    menuIcon(
        "Orphan",
        "M17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1 0,1.43 -0.98,2.63 -2.31,2.98l1.46,1.46C20.88,15.61 22,13.95 22,12" +
            "c0,-2.76 -2.24,-5 -5,-5zM16,11h-2.19l2,2L16,13zM2,4.27l3.11,3.11C3.29,8.12 2,9.91 2,12" +
            "c0,2.76 2.24,5 5,5h4v-1.9L7,15.1c-1.71,0 -3.1,-1.39 -3.1,-3.1 0,-1.59 1.21,-2.9 2.76,-3.07L8.73,11L8,11" +
            "v2h2.73L13,15.27L13,17h1.73l4.01,4L20,19.74L3.27,3L2,4.27z",
    )
}

/** Material "note_add" icon, for Placeholders (links to notes not yet written). */
val PlaceholderIcon: ImageVector by lazy {
    menuIcon(
        "Placeholder",
        "M14,2L6,2c-1.1,0 -1.99,0.9 -1.99,2L4,20c0,1.1 0.89,2 1.99,2L18,22c1.1,0 2,-0.9 2,-2L20,8l-6,-6z" +
            "M16,16h-3v3h-2v-3L8,16v-2h3v-3h2v3h3v2zM13,9L13,3.5L18.5,9L13,9z",
    )
}

/** A count at the end of a menu item, like the badges on Foam's panels; nothing until it's known. */
@Composable
internal fun MenuCount(count: Int?) {
    if (count != null) Text(count.toString(), style = MaterialTheme.typography.labelLarge)
}

/** Links out and in, at the end of the Connections menu item. */
@Composable
internal fun MenuCount(out: Int, into: Int) {
    Text("$out out \u00b7 $into in", style = MaterialTheme.typography.labelLarge)
}
