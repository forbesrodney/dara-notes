package app.daranotes.ui

import app.daranotes.core.CSpellConfig
import app.daranotes.core.Conflicts
import app.daranotes.core.SpellComments
import app.daranotes.core.SpellIssue
import app.daranotes.core.ioDispatcher
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.daranotes.core.Note
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.daranotes.MainViewModel
import app.daranotes.Screen
import app.daranotes.core.FoamConfig
import app.daranotes.core.FoamVariables
import app.daranotes.core.FrontMatterTags
import app.daranotes.core.NoteParser
import app.daranotes.core.LintComments
import app.daranotes.core.LintResult
import app.daranotes.core.TaskStyle
import app.daranotes.core.Tasks
import app.daranotes.core.Toc
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class, ExperimentalFoundationApi::class)
@Composable
fun EditorScreen(vm: MainViewModel, screen: Screen.Editor, snackbar: SnackbarHostState) {
    val path = screen.path
    // A template in .foam/templates: edited like a note, but none of the note-only actions
    // apply, and the preview shows an example note made from it.
    val isTemplate = FoamConfig.isTemplate(path)
    var value by remember(path) { mutableStateOf(TextFieldValue(vm.repo.read(path))) }
    var saved by remember(path) { mutableStateOf(value.text) }
    // The note as loaded (or reloaded after a sync): edited if the text differs.
    var baseline by remember(path) { mutableStateOf(value.text) }
    // False once the note is renamed, moved or deleted, so leaving it writes nothing.
    var flushOnLeave by remember(path) { mutableStateOf(true) }
    var editing by rememberSaveable(path) { mutableStateOf(screen.startEditing) }
    var menu by remember { mutableStateOf(false) }
    var exportMenu by remember { mutableStateOf(false) }
    val exportActions = rememberExportActions()
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val editorScroll = rememberScrollState()
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var editorFocused by remember { mutableStateOf(false) }
    var viewportPx by remember { mutableStateOf(0) }
    val editorPadPx = with(LocalDensity.current) { 12.dp.toPx() }
    var lint by remember(path) { mutableStateOf<LintResult?>(null) }
    var showIssues by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Templates aren't checked: their variables and front matter would only raise noise.
    val lintOn = vm.settings.lintEnabled && !isTemplate
    // Spelling, like cSpell in VS Code: the note's misspelled words, while editing.
    val spellOn = vm.settings.spellEnabled && !isTemplate
    val speller by vm.speller.collectAsState()
    var spelling by remember(path) { mutableStateOf<List<SpellIssue>>(emptyList()) }
    var spellConfig by remember { mutableStateOf(CSpellConfig()) }
    var spellConfigVersion by remember { mutableStateOf(0) }
    // Bumped when a rule is turned off in the markdownlint config, to check the note again.
    var lintConfigVersion by remember { mutableStateOf(0) }
    var showSpelling by remember { mutableStateOf(false) }
    // Merge conflicts the last sync left in the note, found from its text, so they show on
    // every device and until they're fixed.
    val conflicts = remember(value.text) { Conflicts.find(value.text) }
    var showConflicts by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<String>?>(null) }
    var pickingVariable by remember { mutableStateOf(false) }
    var editingTags by remember { mutableStateOf(false) }
    var knownTags by remember { mutableStateOf(emptyList<String>()) }
    var moving by remember { mutableStateOf(false) }
    // Links out and in, for the counts beside Connections in the menu.
    var connectionCounts by remember(path) { mutableStateOf<Pair<Int, Int>?>(null) }
    val notes by vm.notes.collectAsState()
    val sync by vm.syncState.collectAsState()
    val focus = remember { FocusRequester() }
    var swallowTyped by remember { mutableStateOf(false) }
    // On iOS a hardware key press also reaches the system's text input, which types the key's
    // character after we've handled it (a tab after Tab indents the line): see [KeyEcho].
    var keyEcho by remember { mutableStateOf<KeyEcho?>(null) }
    // The wikilink suggestions: which one is picked, and an unfinished link whose list was closed.
    var pick by remember { mutableStateOf(0) }
    var closedAt by remember { mutableStateOf(-1) }

    // New notes open straight into the editor with the cursor at the end.
    LaunchedEffect(Unit) {
        if (screen.startEditing) {
            value = value.copy(selection = TextRange(value.text.length))
            runCatching { focus.requestFocus() }
        }
    }

    val bullet = vm.settings.bullet
    // The table of contents and Foam's link reference definitions, brought up to date.
    fun tidied(text: String): String {
        if (isTemplate) return text
        val t = Toc.update(text, bullet)?.text ?: text
        return vm.repo.withLinkReferences(path, t)
    }
    // Tidies an edited note when it goes to Preview or is left, so the table of contents and
    // link definitions never change under the cursor while typing.
    fun refreshToc() {
        if (isTemplate || value.text == baseline) return
        Toc.update(value.text, bullet)?.let { value = value.applying(it) }
        val text = vm.repo.withLinkReferences(path, value.text)
        if (text != value.text) value = TextFieldValue(text, TextRange(value.selection.start.coerceAtMost(text.length), value.selection.end.coerceAtMost(text.length)))
    }

    // Auto-save shortly after typing stops.
    LaunchedEffect(path) {
        snapshotFlow { value.text }.debounce(800).collect { text ->
            if (text != saved) { vm.save(path, text); saved = text }
        }
    }
    // Worked out when the note opens, after each save and when the notes change (a sync), not
    // when the menu opens: a count arriving after the menu has appeared can make it wider, and
    // the menu then moves.
    LaunchedEffect(path, saved, notes) {
        if (isTemplate) return@LaunchedEffect
        val text = saved
        connectionCounts = withContext(ioDispatcher) { runCatching { vm.repo.connectionCounts(path, text) }.getOrNull() }
    }
    // Save anything pending when leaving the note.
    val latest by rememberUpdatedState(value.text)
    val latestBaseline by rememberUpdatedState(baseline)
    val latestFlush by rememberUpdatedState(flushOnLeave)
    DisposableEffect(path) {
        // Lets the app save it before going to the background or quitting.
        vm.unsavedEdit = { if (latestFlush && latest != saved) path to latest else null }
        onDispose {
            vm.unsavedEdit = null
            if (!latestFlush) return@onDispose
            val text = if (latest != latestBaseline) tidied(latest) else latest
            if (text != saved) vm.save(path, text)
        }
    }
    // Keep the cursor on screen. A tap focuses the field before it moves the cursor, and on
    // focus the field scrolls to the old cursor (often the top of the note); so whenever the
    // cursor moves, or the keyboard changes the visible height, scroll to where it really is.
    LaunchedEffect(value.selection, viewportPx, textLayout) {
        val layout = textLayout
        if (!editorFocused || layout == null || viewportPx <= 0) return@LaunchedEffect
        val end = value.selection.end.coerceIn(0, layout.layoutInput.text.length)
        val cursor = layout.getCursorRect(end)
        val top = cursor.top + editorPadPx
        val bottom = cursor.bottom + editorPadPx
        val margin = cursor.height * 2 // a little room around the cursor line
        val current = editorScroll.value
        when {
            top < current -> editorScroll.scrollTo((top - margin).toInt().coerceAtLeast(0))
            bottom > current + viewportPx -> editorScroll.scrollTo((bottom - viewportPx + margin).toInt())
        }
    }
    // markdownlint, shortly after typing stops (only while editing, when switched on).
    LaunchedEffect(path, editing, lintOn, lintConfigVersion) {
        if (!lintOn || !editing) { lint = null; return@LaunchedEffect }
        snapshotFlow { value.text }.debounce(600).collectLatest { text ->
            val config = withContext(ioDispatcher) { vm.repo.lintConfig() }
            lint = runCatching { vm.platform.lint(text, config) }.getOrNull()
        }
    }
    // If the language download when spelling was switched on failed, it's tried again here.
    LaunchedEffect(spellOn) { if (spellOn) { vm.loadSpeller(); vm.downloadDefaultDictionary() } }
    // Spelling, shortly after typing stops (only while editing, when switched on).
    LaunchedEffect(path, editing, spellOn, speller, spellConfigVersion) {
        val checker = speller
        if (!spellOn || !editing || checker == null) { spelling = emptyList(); return@LaunchedEffect }
        val config = withContext(ioDispatcher) { CSpellConfig.load(vm.platform.fs, vm.repo.root) }
        spellConfig = config
        snapshotFlow { value.text }.debounce(400).collectLatest { text ->
            spelling = withContext(Dispatchers.Default) { checker.check(text, config, path) }
        }
    }
    // The misspelled word the cursor is in, for the spelling bar.
    val spellAtCursor = remember(value.selection, value.text, spelling) {
        val sel = value.selection
        spelling.firstOrNull {
            sel.min >= it.start && sel.max <= it.end && it.end <= value.text.length &&
                value.text.regionMatches(it.start, it.word, 0, it.word.length)
        }
    }
    LaunchedEffect(spellAtCursor?.word, speller, spellConfig) {
        suggestions = null
        val word = spellAtCursor?.word ?: return@LaunchedEffect
        val checker = speller ?: return@LaunchedEffect
        suggestions = withContext(Dispatchers.Default) { checker.suggestions(word, spellConfig) }
    }
    // After a sync, reload the note if it changed on disk and there are no unsaved edits.
    LaunchedEffect(path) {
        vm.syncState.map { it.generation }.distinctUntilChanged().collect {
            val disk = withContext(ioDispatcher) { vm.repo.read(path) }
            if (value.text == saved && disk != saved) {
                val c = value.selection.start.coerceAtMost(disk.length)
                value = TextFieldValue(disk, TextRange(c))
                saved = disk
                baseline = disk
            }
        }
    }

    val callbacks = remember { PreviewCallbacks() }
    callbacks.resolve = { target -> vm.repo.resolve(target) }
    callbacks.readNote = { p -> vm.repo.read(p) }
    callbacks.openWikilink = vm::openWikilink
    callbacks.openPath = { p -> vm.openPath(p) }
    callbacks.toggleTask = { line ->
        val text = vm.repo.toggleTask(value.text, line)
        if (text != value.text) {
            value = value.copy(text = text)
            vm.save(path, text)
            saved = text
        }
    }
    // A change to the note from outside the text field (its tags): saved at once, with the
    // cursor kept on the same text.
    fun replaceText(text: String) {
        if (text == value.text) return
        val old = value.text
        val p = old.commonPrefixWith(text).length
        val delta = text.length - old.length
        fun shift(i: Int) = if (i >= p) (i + delta).coerceIn(p, text.length) else i
        value = TextFieldValue(text, TextRange(shift(value.selection.start), shift(value.selection.end)))
        vm.save(path, text)
        saved = text
    }
    if (isTemplate) {
        // The preview is an example note: following its links would create real notes, and
        // its lines aren't the template's, so checkboxes can't be toggled.
        val notHere: (String) -> Unit = { scope.launch { snackbar.showSnackbar("Links don't open from a template's example") } }
        callbacks.openWikilink = notHere
        callbacks.openPath = notHere
        callbacks.toggleTask = {}
    }
    val sample = if (isTemplate && !editing) remember(value.text) { vm.repo.templateSample(path, value.text) } else null

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    Tip("Back") {
                        IconButton(onClick = { vm.back() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = {
                    Column {
                        Text(path.substringAfterLast('/'), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (path.contains('/')) {
                            Text(
                                path.substringBeforeLast('/'),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = {
                        if (editing) refreshToc()
                        editing = !editing
                    }) { Text(if (editing) "Preview" else "Edit") }
                    Tip("More options") {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
                    }
                    DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                        for (action in exportActions) {
                            DropdownMenuItem(
                                text = { Text(action.label) },
                                onClick = {
                                    exportMenu = false
                                    // As it will be saved: the table of contents and link definitions up to date.
                                    val note = ExportNote(path, tidied(value.text), vm.repo.root, callbacks)
                                    scope.launch {
                                        val message = runCatching { action.run(note) }
                                            .getOrElse { "Couldn't export: ${it.message ?: it::class.simpleName}" }
                                        if (message != null) snackbar.showSnackbar(message)
                                    }
                                },
                            )
                        }
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Sync now") },
                            leadingIcon = { Icon(Icons.Default.Refresh, null) },
                            enabled = !sync.running,
                            onClick = {
                                menu = false
                                if (value.text != saved) { vm.save(path, value.text); saved = value.text }
                                vm.syncNow()
                            },
                        )
                        if (isTemplate) {
                            DropdownMenuItem(
                                text = { Text("Insert variable") },
                                leadingIcon = { Icon(VariableIcon, null) },
                                onClick = { menu = false; editing = true; pickingVariable = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Tags") },
                                leadingIcon = { Icon(TagIcon, null) },
                                onClick = { menu = false; editingTags = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Help with templates") },
                                leadingIcon = { Icon(HelpIcon, null) },
                                onClick = { menu = false; vm.navigate(Screen.Help("templates")) },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete template") },
                                leadingIcon = { Icon(Icons.Default.Delete, null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                            return@DropdownMenu
                        }
                        DropdownMenuItem(
                            text = { Text("Connections") },
                            trailingIcon = { connectionCounts?.let { (out, into) -> MenuCount(out, into) } },
                            leadingIcon = { Icon(LinkIcon, null) },
                            onClick = {
                                menu = false
                                if (value.text != saved) { vm.save(path, value.text); saved = value.text }
                                vm.navigate(Screen.Connections(path))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Show in graph") },
                            leadingIcon = { Icon(GraphIcon, null) },
                            onClick = {
                                menu = false
                                if (value.text != saved) { vm.save(path, value.text); saved = value.text }
                                vm.navigate(Screen.Graph(focus = path))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Tags") },
                            leadingIcon = { Icon(TagIcon, null) },
                            onClick = { menu = false; editingTags = true },
                        )
                        val hasToc = Toc.has(value.text)
                        // An edit to the text, so only offered while editing it.
                        if (editing) DropdownMenuItem(
                            text = { Text(if (hasToc) "Update table of contents" else "Add table of contents") },
                            leadingIcon = { Icon(TocIcon, null) },
                            onClick = {
                                menu = false
                                val edit = Toc.insertOrUpdate(value.text, bullet)
                                if (edit == null) {
                                    val why = if (hasToc) "The table of contents is up to date" else "No sections (## headings) to list"
                                    scope.launch { snackbar.showSnackbar(why) }
                                } else {
                                    value = value.applying(edit)
                                    vm.save(path, value.text)
                                    saved = value.text
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Export or share") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = { menu = false; exportMenu = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { menu = false; renaming = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Move to folder") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                            onClick = { menu = false; moving = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete note") },
                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            if (editing) {
                FormatToolbar(
                    bullet = vm.settings.bullet,
                    taskStyle = { TaskStyle.from(vm.settings) },
                    onAction = { value = it(value) },
                    onInsertVariable = if (isTemplate) ({ pickingVariable = true }) else null,
                )
                HorizontalDivider()
                // One row of its own, always there while editing, so the text never jumps when
                // issues come and go: the spelling bar for the word at the cursor, else the
                // markdownlint and spelling chips, else the note's word and line counts.
                val lintShown = lint?.takeIf { it.issues.isNotEmpty() || it.configError != null }
                Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.CenterStart) {
                    val issue = spellAtCursor
                    when {
                        issue != null ->
                            SpellingBar(
                                word = issue.word,
                                suggestions = suggestions,
                                onReplace = { fix ->
                                    val t = value.text
                                    if (issue.end <= t.length && t.regionMatches(issue.start, issue.word, 0, issue.word.length)) {
                                        value = TextFieldValue(
                                            t.substring(0, issue.start) + fix + t.substring(issue.end),
                                            TextRange(issue.start + fix.length),
                                        )
                                        spelling = spelling - issue
                                    }
                                },
                                onIgnore = {
                                    spelling = spelling.filterNot { it.word.equals(issue.word, ignoreCase = true) }
                                    replaceText(SpellComments.ignoreInNote(value.text, issue.word))
                                },
                                onAdd = {
                                    spelling = spelling.filterNot { it.word.equals(issue.word, ignoreCase = true) }
                                    vm.addToDictionary(issue.word) { spellConfigVersion++ }
                                },
                            )
                        else -> ChipsAndCounts(value.text) {
                            if (conflicts.isNotEmpty()) ConflictChip(conflicts.size) { showConflicts = true }
                            if (lintShown != null) LintChip(lintShown) { showIssues = true }
                            if (spelling.isNotEmpty()) SpellingChip(spelling.size) { showSpelling = true }
                        }
                    }
                }
                HorizontalDivider()
                // The editor scrolls in its own container rather than inside the text field: the
                // field's built-in scrolling resets to the top when the keyboard shrinks it,
                // while a scroll container keeps the cursor in view.
                Surface(Modifier.fillMaxSize()) {
                  BoxWithConstraints(Modifier.fillMaxSize()) {
                    val viewport = maxHeight
                    viewportPx = constraints.maxHeight
                    val query = wikilinkQuery(value)?.takeIf { editorFocused && it.first != closedAt }
                    val matches = remember(query?.second, notes) {
                        query?.let { wikilinkMatches(notes, it.second) }.orEmpty()
                    }
                    LaunchedEffect(query?.second) { pick = 0 }
                    LaunchedEffect(query?.first) { if (query == null) closedAt = -1 }
                    fun complete(note: Note) {
                        val q = query ?: return
                        value = completeWikilink(value, q.first, vm.repo.linkId(note.path))
                    }
                    // The field's own scrolling to its cursor is turned off; the LaunchedEffect
                    // above does that. On focus, the field scrolls to the cursor it had before
                    // (often the top of the note). A click both focuses it and places the
                    // cursor, so after scrolling down, the first click jumped the note and the
                    // cursor landed where the pointer then was.
                    CompositionLocalProvider(LocalBringIntoViewSpec provides NoBringIntoView) {
                    BasicTextField(
                        value = value,
                        onValueChange = { new ->
                            val echo = keyEcho
                            if (echo != null && new.text != value.text) keyEcho = null
                            if (echo == null || !echo.matches(new)) value = continueList(value, new)
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        onTextLayout = { textLayout = it },
                        visualTransformation = LintHighlight(
                            lint?.issues.orEmpty(),
                            MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                            spelling,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(editorScroll)
                            // At least a screenful, so tapping below the text still places the cursor.
                            .heightIn(min = viewport)
                            .padding(12.dp)
                            .onFocusChanged { editorFocused = it.isFocused }
                            .arrowsMoveCursor(multiLine = true)
                            .onPreviewKeyEvent { e ->
                                // The character a shortcut's key types arrives as a separate event
                                // (a Mac sends Cmd+Enter's newline separately); swallow it, or the text field
                                // inserts it into the note as it was before the shortcut.
                                if (e.type != KeyEventType.KeyDown && e.type != KeyEventType.KeyUp) {
                                    return@onPreviewKeyEvent swallowTyped.also { swallowTyped = false }
                                }
                                if (e.type == KeyEventType.KeyDown) keyEcho = null
                                // The wikilink suggestions: arrows pick, Enter or Tab completes, Esc closes.
                                if (matches.isNotEmpty() && query != null &&
                                    (e.key in setOf(Key.DirectionUp, Key.DirectionDown, Key.Enter, Key.NumPadEnter, Key.Tab, Key.Escape))
                                ) {
                                    if (e.type == KeyEventType.KeyDown) {
                                        val before = value
                                        when (e.key) {
                                            Key.DirectionDown -> pick = (pick + 1) % matches.size
                                            Key.DirectionUp -> pick = (pick - 1 + matches.size) % matches.size
                                            Key.Escape -> closedAt = query.first
                                            else -> complete(matches[pick.coerceIn(matches.indices)])
                                        }
                                        keyEcho = KeyEcho.of(e.key, before, value)
                                        swallowTyped = true
                                    }
                                    return@onPreviewKeyEvent true
                                }
                                val action = shortcut(e, vm.settings.bullet) { TaskStyle.from(vm.settings) }
                                    ?: return@onPreviewKeyEvent false
                                if (e.type == KeyEventType.KeyDown) {
                                    val before = value
                                    value = action(value)
                                    keyEcho = KeyEcho.of(e.key, before, value)
                                    swallowTyped = true
                                } else swallowTyped = false
                                true
                            }
                            .focusRequester(focus),
                    )
                    }
                    val layout = textLayout
                    if (matches.isNotEmpty() && query != null && layout != null) {
                        val c = layout.getCursorRect(value.selection.start.coerceIn(0, layout.layoutInput.text.length))
                        WikilinkPopup(
                            matches = matches,
                            picked = pick.coerceIn(matches.indices),
                            caret = IntRect(
                                (c.left + editorPadPx).toInt(),
                                (c.top + editorPadPx - editorScroll.value).toInt(),
                                (c.right + editorPadPx).toInt(),
                                (c.bottom + editorPadPx - editorScroll.value).toInt(),
                            ),
                            onPick = ::complete,
                        )
                    }
                  }
                }
            } else if (sample != null) {
                TemplateSampleBar(sample)
                HorizontalDivider()
                MarkdownPreview(
                    markdown = sample.markdown,
                    // Relative links and images resolve as they would in the note.
                    notePath = sample.notePath,
                    repoRoot = vm.repo.root,
                    callbacks = callbacks,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                MarkdownPreview(
                    markdown = value.text,
                    notePath = path,
                    repoRoot = vm.repo.root,
                    callbacks = callbacks,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    val relocate = { newPath: String ->
        renaming = false
        moving = false
        saved = value.text // written by relocateNote, so leaving this editor must not flush it
        flushOnLeave = false
        vm.relocateNote(path, newPath, pendingText = value.text, keepEditing = editing)
    }
    val result = lint
    if (showIssues && result != null) {
        LintIssuesDialog(
            result,
            onDismiss = { showIssues = false },
            onJump = { issue ->
                showIssues = false
                value = value.copy(selection = issueRange(value.text, issue))
                runCatching { focus.requestFocus() }
            },
            onFixAll = {
                showIssues = false
                scope.launch {
                    val config = withContext(ioDispatcher) { vm.repo.lintConfig() }
                    val fixed = runCatching { vm.platform.fixAll(value.text, config) }.getOrNull()
                    if (fixed != null && fixed != value.text) {
                        value = TextFieldValue(fixed, TextRange(value.selection.start.coerceAtMost(fixed.length)))
                    }
                }
            },
            onIgnore = { issue ->
                showIssues = false
                replaceText(LintComments.ignoreInNote(value.text, issue.rule.substringBefore('/')))
            },
            onTurnOff = { issue ->
                showIssues = false
                vm.turnOffLintRule(issue.rule) { lintConfigVersion++ }
            },
            onDisable = {
                showIssues = false
                lint = null
                replaceText(LintComments.disableInNote(value.text))
            },
        )
    }
    if (showConflicts && conflicts.isEmpty()) showConflicts = false
    if (showConflicts) {
        ConflictsDialog(
            conflicts,
            onDismiss = { showConflicts = false },
            onJump = { c ->
                showConflicts = false
                value = value.copy(selection = TextRange(c.start))
                runCatching { focus.requestFocus() }
            },
            onKeep = { c, keep -> replaceText(Conflicts.resolve(value.text, c, keep)) },
        )
    }
    if (showSpelling) {
        SpellingIssuesDialog(
            spelling,
            onDismiss = { showSpelling = false },
            onJump = { issue ->
                showSpelling = false
                value = value.copy(selection = TextRange(issue.start, issue.end))
                runCatching { focus.requestFocus() }
            },
            onDisable = {
                showSpelling = false
                spelling = emptyList()
                replaceText(SpellComments.disableInNote(value.text))
            },
        )
    }
    if (renaming) RenameNoteDialog(vm, path, onDismiss = { renaming = false }, onConfirm = relocate)
    if (moving) MoveNoteDialog(vm, path, onDismiss = { moving = false }, onConfirm = relocate)

    if (editingTags) {
        LaunchedEffect(Unit) { knownTags = withContext(ioDispatcher) { vm.repo.tagNames() } }
        val tags = FrontMatterTags.read(value.text)
        val inline = remember(value.text) {
            NoteParser.parse(value.text).tags.filter { t -> tags.none { it.equals(t, ignoreCase = true) } }
        }
        TagsDialog(
            tags = tags,
            inline = inline,
            known = knownTags,
            onAdd = { replaceText(FrontMatterTags.add(value.text, it)) },
            onRemove = { replaceText(FrontMatterTags.remove(value.text, it)) },
            onDismiss = { editingTags = false },
        )
    }
    if (pickingVariable) {
        VariablePickerDialog(
            onDismiss = { pickingVariable = false },
            onHelp = { pickingVariable = false; vm.navigate(Screen.Help("templates")) },
        ) { name ->
            pickingVariable = false
            val (text, cursor) = FoamVariables.insert(value.text, value.selection.start, value.selection.end, name)
            value = TextFieldValue(text, TextRange(cursor))
            runCatching { focus.requestFocus() }
        }
    }
    if (confirmDelete && isTemplate) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete template?") },
            text = { Text("${path.substringAfterLast('/')} will be deleted. Notes made from it stay as they are.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    saved = value.text // nothing to flush
                    flushOnLeave = false
                    vm.deleteTemplate(path)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    } else if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete note?") },
            text = { Text("$path will be deleted and removed from the index.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    saved = value.text // nothing to flush
                    flushOnLeave = false
                    vm.deleteNote(path)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** A formatting toolbar button: its label, its tooltip and its edit. */
private data class ToolAction(val label: String, val tip: String, val edit: (TextFieldValue) -> TextFieldValue)

/** The Return key's name in a shortcut: "Return" on a Mac, "Enter" elsewhere. */
private val RETURN get() = if (shortcutModifier == "⌘") "Return" else "Enter"

@Composable
private fun FormatToolbar(
    bullet: String,
    taskStyle: () -> TaskStyle,
    onAction: ((TextFieldValue) -> TextFieldValue) -> Unit,
    onInsertVariable: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val editActions: List<ToolAction> = listOf(
        ToolAction("All", "Select all") { v: TextFieldValue -> v.copy(selection = TextRange(0, v.text.length)) },
        ToolAction("Cut", "Cut the selection, or the line") { v: TextFieldValue ->
            val r = v.selectionOrLine()
            clipboard.setText(AnnotatedString(v.text.substring(r.min, r.max)))
            TextFieldValue(v.text.removeRange(r.min, r.max), TextRange(r.min))
        },
        ToolAction("Copy", "Copy the selection, or the line") { v: TextFieldValue ->
            val r = v.selectionOrLine()
            clipboard.setText(AnnotatedString(v.text.substring(r.min, r.max)))
            v
        },
        ToolAction("Paste", "Paste") { v: TextFieldValue ->
            val clip = clipboard.getText()?.text
            if (clip.isNullOrEmpty()) v else {
                val s = v.selection.min
                TextFieldValue(v.text.replaceRange(s, v.selection.max, clip), TextRange(s + clip.length))
            }
        },
    )
    val actions: List<ToolAction> = listOf(
        ToolAction("H", "Heading") { v: TextFieldValue -> v.toggleLinePrefix("# ") },
        ToolAction("B", withShortcut("Bold", "B")) { v: TextFieldValue -> v.toggleWrap("**", "bold") },
        ToolAction("I", withShortcut("Italic", "I")) { v: TextFieldValue -> v.toggleWrap("*", "italic") },
        ToolAction("☐", withShortcut("Checkbox", RETURN)) { v: TextFieldValue -> v.toggleCheckbox(bullet, taskStyle()) },
        ToolAction("•", "Bulleted list") { v: TextFieldValue -> v.toggleListPrefix(bullet, task = false) },
        ToolAction("[[ ]]", "Wikilink (or type [[)") { v: TextFieldValue -> v.wrap("[[", "]]") },
        ToolAction("x²", "Superscript") { v: TextFieldValue -> v.wrap("^", "^", "sup") },
        ToolAction("x₂", "Subscript") { v: TextFieldValue -> v.wrap("~", "~", "sub") },
        ToolAction("∑", "Math") { v: TextFieldValue -> v.wrap("$", "$", "x") },
        ToolAction("∑∑", "Math block") { v: TextFieldValue -> v.insertBlock("$$\n", "\n$$", "E = mc^2") },
        ToolAction("fn", "Footnote") { v: TextFieldValue -> v.addFootnote() },
        ToolAction("◇", "Mermaid diagram") { v: TextFieldValue -> v.insertBlock("```mermaid\n", "\n```", "graph TD\n  A --> B") },
        ToolAction("<>", "Inline code") { v: TextFieldValue -> v.wrap("`", "`", "code") },
        ToolAction("🔗", "Link") { v: TextFieldValue -> v.wrap("[", "](url)", "text") },
    )
    // An arrow at an end with more buttons past it: it shows there's more, and scrolls there
    // for a mouse, whose wheel doesn't scroll sideways. Neither shows when everything fits.
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (scroll.canScrollBackward) {
            ToolbarArrow(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Scroll the toolbar back") {
                scope.launch { scroll.animateScrollBy(-scroll.viewportSize * 0.8f) }
            }
        }
        Row(Modifier.weight(1f).horizontalScroll(scroll).padding(horizontal = 4.dp)) {
            ToolbarButtons(editActions, actions, onAction, onInsertVariable)
        }
        if (scroll.canScrollForward) {
            ToolbarArrow(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Scroll the toolbar for more") {
                scope.launch { scroll.animateScrollBy(scroll.viewportSize * 0.8f) }
            }
        }
    }
}

/** An arrow at an end of the formatting toolbar, for scrolling it. */
@Composable
private fun ToolbarArrow(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.keepEditorFocus().width(32.dp)) {
        Icon(icon, contentDescription = description)
    }
}

/** The formatting toolbar's buttons, in its scrolling row. */
@Composable
private fun RowScope.ToolbarButtons(
    editActions: List<ToolAction>,
    actions: List<ToolAction>,
    onAction: ((TextFieldValue) -> TextFieldValue) -> Unit,
    onInsertVariable: (() -> Unit)?,
) {
    editActions.forEach { (label, tip, transform) ->
        Tip(tip) {
            TextButton(onClick = { onAction(transform) }, Modifier.keepEditorFocus(), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(label)
            }
        }
    }
    VerticalDivider(Modifier.height(24.dp).align(Alignment.CenterVertically).padding(horizontal = 4.dp))
    if (onInsertVariable != null) {
        // Templates: their variables, first, since they're what a template is for.
        Tip("Insert a variable, such as the title or today's date") {
            TextButton(onClick = onInsertVariable, Modifier.keepEditorFocus(), contentPadding = PaddingValues(horizontal = 10.dp)) {
                Text("\$ Variable", fontFamily = FontFamily.Monospace)
            }
        }
        VerticalDivider(Modifier.height(24.dp).align(Alignment.CenterVertically).padding(horizontal = 4.dp))
    }
    actions.forEach { (label, tip, transform) ->
        Tip(tip) {
            TextButton(onClick = { onAction(transform) }, Modifier.keepEditorFocus(), contentPadding = PaddingValues(horizontal = 10.dp)) {
                Text(label, fontFamily = if (label.length <= 2) FontFamily.Serif else FontFamily.Monospace)
            }
        }
    }
}

/**
 * Hardware-keyboard shortcuts, with Ctrl or Cmd: B bold, I italic, Shift+X strike-through,
 * and Enter to check the line's task (as in Notion); and Tab and Shift+Tab, on their own, to
 * indent and outdent (see [tab]). Returns the edit for [e], or null if it isn't a shortcut.
 * Option/Alt is left alone: many keyboard layouts type letters with it.
 */
private fun shortcut(e: KeyEvent, bullet: String, taskStyle: () -> TaskStyle): ((TextFieldValue) -> TextFieldValue)? {
    if (e.key == Key.Tab && !e.isCtrlPressed && !e.isMetaPressed && !e.isAltPressed) {
        return if (e.isShiftPressed) { v -> v.outdentLines() } else { v -> v.tab() }
    }
    if (!(e.isCtrlPressed || e.isMetaPressed) || e.isAltPressed) return null
    return if (e.isShiftPressed) when (e.key) {
        Key.X -> { v -> v.toggleWrap("~~", "strike") }
        else -> null
    } else when (e.key) {
        Key.B -> { v -> v.toggleWrap("**", "bold") }
        Key.I -> { v -> v.toggleWrap("*", "italic") }
        Key.Enter, Key.NumPadEnter -> { v -> v.toggleCheckbox(bullet, taskStyle()) }
        else -> null
    }
}

/**
 * For buttons that act on the editor's text: clicking them mustn't take the focus, because
 * the editor clears its selection when it loses focus (and on a phone, hides the keyboard).
 */
private fun Modifier.keepEditorFocus() = focusProperties { canFocus = false }

/** Material "toc" icon (not in material-icons-core). */
val TocIcon: ImageVector by lazy {
    ImageVector.Builder("Toc", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(
            "M3,9h14V7H3v2zM3,13h14v-2H3v2zM3,17h14v-2H3v2zM19,17h2v-2h-2v2zM19,7v2h2V7h-2zM19,13h2v-2h-2v2z",
        ),
        fill = SolidColor(Color.Black),
    ).build()
}

/** The note after [edit], with the cursor or selection moved along with the text. */
fun TextFieldValue.applying(edit: Toc.Edit): TextFieldValue {
    fun map(p: Int) = when {
        p >= edit.start + edit.removed -> p + edit.added - edit.removed
        p > edit.start -> edit.start
        else -> p
    }
    return TextFieldValue(edit.text, TextRange(map(selection.start), map(selection.end)))
}

/**
 * The notes matching an unfinished wikilink, best first: names that start with [query], then
 * titles that do, then names, titles and paths that contain it.
 */
fun wikilinkMatches(notes: List<Note>, query: String, limit: Int = 50): List<Note> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return notes.take(limit)
    fun rank(n: Note): Int {
        val id = n.id.lowercase()
        val title = n.title.lowercase()
        return when {
            id.startsWith(q) -> 0
            title.startsWith(q) -> 1
            q in id -> 2
            q in title -> 3
            q in n.path.lowercase() -> 4
            else -> -1
        }
    }
    return notes.map { it to rank(it) }.filter { it.second >= 0 }
        .sortedWith(compareBy<Pair<Note, Int>> { it.second }.thenBy { it.first.id.lowercase() })
        .take(limit).map { it.first }
}

/**
 * Suggestions for the wikilink being typed, in a list at the cursor ([caret], relative to the
 * editor's visible area): below it, or above it when there's no room below. It doesn't take
 * the focus, so typing goes on narrowing the list.
 */
@Composable
private fun WikilinkPopup(matches: List<Note>, picked: Int, caret: IntRect, onPick: (Note) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(picked) { listState.animateScrollToItem(picked) }
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    val position = remember(caret, gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val x = (anchorBounds.left + caret.left).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                val below = anchorBounds.top + caret.bottom + gap
                val above = anchorBounds.top + caret.top - gap - popupContentSize.height
                val y = if (below + popupContentSize.height <= minOf(anchorBounds.bottom, windowSize.height) || above < 0) below else above
                return IntOffset(x, y)
            }
        }
    }
    Popup(popupPositionProvider = position, properties = PopupProperties(focusable = false)) {
        Surface(
            shape = MaterialTheme.shapes.small,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(min = 200.dp, max = 360.dp).heightIn(max = 260.dp),
        ) {
            LazyColumn(state = listState) {
                itemsIndexed(matches, key = { _, n -> n.path }) { i, note ->
                    val selected = i == picked
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .then(if (selected) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
                            .keepEditorFocus()
                            .clickable { onPick(note) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            (if (selected) "› " else "") + note.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            note.path,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ---- text editing helpers -------------------------------------------------------------------

/** If the cursor is inside an unfinished `[[...`, returns (start of query, query). */
fun wikilinkQuery(v: TextFieldValue): Pair<Int, String>? {
    if (!v.selection.collapsed) return null
    val before = v.text.substring(0, v.selection.start)
    val open = before.lastIndexOf("[[")
    if (open < 0) return null
    val q = before.substring(open + 2)
    if (q.contains("]") || q.contains('\n') || q.contains('|') || q.contains('#') || q.length > 80) return null
    return (open + 2) to q
}

fun completeWikilink(v: TextFieldValue, start: Int, id: String): TextFieldValue {
    val cursor = v.selection.start
    val after = v.text.substring(cursor)
    val closing = if (after.startsWith("]]")) "" else "]]"
    val text = v.text.substring(0, start) + id + closing + after
    return TextFieldValue(text, TextRange(start + id.length + 2))
}

fun TextFieldValue.wrap(prefix: String, suffix: String, placeholder: String = ""): TextFieldValue {
    val s = selection.min
    val e = selection.max
    val selected = text.substring(s, e)
    val inner = selected.ifEmpty { placeholder }
    val newText = text.substring(0, s) + prefix + inner + suffix + text.substring(e)
    val start = s + prefix.length
    return TextFieldValue(newText, TextRange(start, start + inner.length))
}

/**
 * Bold, italic or strike-through as a toggle: removes [marker] if the selection is already
 * wrapped in it (just inside or just outside the selection), and adds it otherwise. With
 * nothing selected it applies to the word at the cursor, or inserts [placeholder]. A `*`
 * marker treats `**bold**` as not italic, and `***both***` as italic.
 */
fun TextFieldValue.toggleWrap(marker: String, placeholder: String): TextFieldValue {
    var s = selection.min
    var e = selection.max
    if (s == e) {
        while (s > 0 && text[s - 1].isLetterOrDigit()) s--
        while (e < text.length && text[e].isLetterOrDigit()) e++
        if (s == e) return wrap(marker, marker, placeholder)
    }
    val c = marker[0]
    val m = marker.length
    fun present(run: Int) = if (m == 1) run % 2 == 1 else run >= m
    fun runBack(from: Int, limit: Int): Int { var i = from; while (i > limit && text[i - 1] == c) i--; return from - i }
    fun runFwd(from: Int, limit: Int): Int { var i = from; while (i < limit && text[i] == c) i++; return i - from }

    // Markers just outside the selection: **[bold]**
    val outside = minOf(runBack(s, 0), runFwd(e, text.length))
    if (present(outside)) {
        val t = text.substring(0, s - m) + text.substring(s, e) + text.substring(e + m)
        return TextFieldValue(t, TextRange(s - m, e - m))
    }
    // Markers just inside it: [**bold**]
    val inside = minOf(runFwd(s, e), runBack(e, s))
    if (e - s > 2 * m && present(inside)) {
        val t = text.substring(0, s) + text.substring(s + m, e - m) + text.substring(e)
        return TextFieldValue(t, TextRange(s, e - 2 * m))
    }
    return TextFieldValue(this.text, TextRange(s, e)).wrap(marker, marker)
}

fun TextFieldValue.toggleLinePrefix(prefix: String): TextFieldValue {
    val lineStart = text.lastIndexOf('\n', selection.min - 1) + 1
    return if (text.startsWith(prefix, lineStart)) {
        val newText = text.removeRange(lineStart, lineStart + prefix.length)
        val c = (selection.start - prefix.length).coerceAtLeast(lineStart)
        TextFieldValue(newText, TextRange(c))
    } else {
        val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        TextFieldValue(newText, TextRange(selection.start + prefix.length, selection.end + prefix.length))
    }
}

private val taskBox = Regex("""^(\s*(?:[-*+]|\d+[.)])\s+)\[[ xX]]\s?""")
private val plainItem = Regex("""^\s*(?:[-*+]|\d+[.)])\s+""")

/** Replaces the current line, keeping the cursor at the same distance from the line's end. */
private fun TextFieldValue.replaceLine(lineStart: Int, lineEnd: Int, newLine: String): TextFieldValue {
    val fromEnd = (lineEnd - selection.end).coerceAtLeast(0)
    val newText = text.substring(0, lineStart) + newLine + text.substring(lineEnd)
    val c = (lineStart + newLine.length - fromEnd).coerceIn(lineStart, lineStart + newLine.length)
    return TextFieldValue(newText, TextRange(c))
}

/**
 * The ☐ button: a plain line becomes an unchecked item, a list item gains a checkbox, and an
 * existing task is checked or unchecked (applying the strike-through and date settings).
 */
fun TextFieldValue.toggleCheckbox(bullet: String, style: TaskStyle): TextFieldValue {
    val lineStart = text.lastIndexOf('\n', selection.min - 1) + 1
    val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
    val line = text.substring(lineStart, lineEnd)
    Tasks.toggle(line, style)?.let { return replaceLine(lineStart, lineEnd, it) }
    val item = plainItem.find(line)
    val newLine = if (item != null) item.value + "[ ] " + line.substring(item.value.length)
    else "$bullet [ ] $line"
    return replaceLine(lineStart, lineEnd, newLine)
}

/**
 * Toggles a list item on the current line using [bullet]. An existing item written with any
 * bullet (-, * or +) is recognized, so the button can also remove it; on a task item it
 * removes just the checkbox.
 */
fun TextFieldValue.toggleListPrefix(bullet: String, task: Boolean): TextFieldValue {
    val lineStart = text.lastIndexOf('\n', selection.min - 1) + 1
    val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
    val line = text.substring(lineStart, lineEnd)
    if (!task) taskBox.find(line)?.let { m ->
        return replaceLine(lineStart, lineEnd, m.groupValues[1] + line.substring(m.value.length))
    }
    val pattern = if (task) Regex("^[-*+] \\[[ xX]] ") else Regex("^[-*+] (?!\\[[ xX]] )")
    val existing = pattern.find(line)?.value
    if (existing != null) {
        val newText = text.removeRange(lineStart, lineStart + existing.length)
        val shift = existing.length
        return TextFieldValue(newText, TextRange(
            (selection.start - shift).coerceAtLeast(lineStart),
            (selection.end - shift).coerceAtLeast(lineStart),
        ))
    }
    val prefix = if (task) "$bullet [ ] " else "$bullet "
    val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
    return TextFieldValue(newText, TextRange(selection.start + prefix.length, selection.end + prefix.length))
}

/**
 * The character a handled Tab or Enter would type, and the text before and after we handled
 * it. On iOS, Compose passes a hardware key press both to the key handlers and to the
 * system's text input, which then types the key's character anyway, into the text as it was
 * before our edit or after it. A change that's just that character typed at the cursor of
 * either is this echo, and is dropped. Other platforms never send one; the next real edit
 * or key press clears it.
 */
class KeyEcho(private val typed: Char, private val bases: List<TextFieldValue>) {
    fun matches(new: TextFieldValue): Boolean = bases.any { b ->
        new.text == b.text.substring(0, b.selection.min) + typed + b.text.substring(b.selection.max)
    }

    companion object {
        fun of(key: Key, before: TextFieldValue, after: TextFieldValue): KeyEcho? = when (key) {
            Key.Tab -> KeyEcho('\t', listOf(before, after))
            Key.Enter, Key.NumPadEnter -> KeyEcho('\n', listOf(before, after))
            else -> null
        }
    }
}

private val listItem = Regex("""^(\s*)([-*+]|\d+[.)])(\s+)(\[[ xX]]\s+)?""")

/**
 * When Enter is typed at the end of (or inside) a list item, starts the next item of the
 * same kind: same indent and bullet, same number for numbered items, and an unchecked box
 * for task items. Enter on an empty item ends the list instead.
 */
fun continueList(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    val pos = old.selection.min
    if (!old.selection.collapsed || new.text.length != old.text.length + 1) return new
    if (new.selection != TextRange(pos + 1) || new.text[pos] != '\n') return new
    if (new.text.removeRange(pos, pos + 1) != old.text) return new

    val lineStart = old.text.lastIndexOf('\n', pos - 1) + 1
    val line = old.text.substring(lineStart, pos)
    val m = listItem.find(line) ?: return new
    val (indent, marker, gap) = m.destructured
    val box = m.groups[4]?.value
    val prefixLen = m.value.length

    // Empty item: Enter removes the marker and ends the list.
    val restOfLine = old.text.substring(pos).substringBefore('\n')
    if (line.length == prefixLen && restOfLine.isBlank()) {
        val text = old.text.removeRange(lineStart, pos)
        return TextFieldValue(text, TextRange(lineStart))
    }
    val next = indent + marker + gap + (if (box != null) "[ ] " else "")
    val text = new.text.substring(0, pos + 1) + next + new.text.substring(pos + 1)
    val c = pos + 1 + next.length
    return TextFieldValue(text, TextRange(c))
}

/** The selection, or the current line (with its newline) when nothing is selected. */
fun TextFieldValue.selectionOrLine(): TextRange {
    if (!selection.collapsed) return TextRange(selection.min, selection.max)
    val start = text.lastIndexOf('\n', selection.min - 1) + 1
    val nl = text.indexOf('\n', selection.min)
    val end = if (nl < 0) text.length else nl + 1
    return TextRange(start, end)
}

fun TextFieldValue.insertBlock(open: String, close: String, placeholder: String): TextFieldValue {
    val s = selection.min
    val lead = if (s == 0 || text[s - 1] == '\n') "" else "\n"
    val wrapped = wrap(lead + open, close + "\n", placeholder)
    return wrapped
}

fun TextFieldValue.addFootnote(): TextFieldValue {
    val n = (Regex("\\[\\^(\\d+)]").findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull() ?: 0) + 1
    val ref = "[^$n]"
    val c = selection.max
    var newText = text.substring(0, c) + ref + text.substring(c)
    newText = newText.trimEnd('\n') + "\n\n[^$n]: "
    return TextFieldValue(newText, TextRange(newText.length))
}

/** For the editor's scroll container: scrolls nowhere when asked to show part of the text. */
@OptIn(ExperimentalFoundationApi::class)
private val NoBringIntoView = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

/**
 * The editor's row under the toolbar: the markdownlint and spelling chips on the left, and the
 * note's word and line counts on the right while there's room for both. When the chips need
 * the room (a narrow phone), the counts step aside and the chips scroll.
 */
@Composable
private fun ChipsAndCounts(text: String, chips: @Composable RowScope.() -> Unit) {
    Layout(
        content = {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = chips,
            )
            NoteCounts(text)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { (chipsRow, counts), constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val countsPlaced = counts.measure(loose)
        val fits = chipsRow.maxIntrinsicWidth(constraints.maxHeight) + countsPlaced.width <= width
        val chipsPlaced = chipsRow.measure(loose.copy(maxWidth = if (fits) width - countsPlaced.width else width))
        val height = maxOf(chipsPlaced.height, if (fits) countsPlaced.height else 0)
        layout(width, height) {
            chipsPlaced.placeRelative(0, (height - chipsPlaced.height) / 2)
            if (fits) countsPlaced.placeRelative(width - countsPlaced.width, (height - countsPlaced.height) / 2)
        }
    }
}

/** The note's word and line counts, at the right end of the editor's row under the toolbar. */
@Composable
private fun NoteCounts(text: String) {
    val words = remember(text) { wordCount(text) }
    val lines = remember(text) { if (text.isEmpty()) 0 else text.count { it == '\n' } + if (text.endsWith('\n')) 0 else 1 }
    Text(
        "${grouped(words)} ${if (words == 1) "word" else "words"} \u00b7 ${grouped(lines)} ${if (lines == 1) "line" else "lines"}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/**
 * The words in a note, leaving out its front matter and HTML comments (such as
 * `<!-- cspell:ignore ... -->`), which aren't part of what you wrote.
 */
internal fun wordCount(text: String): Int {
    val body = text.replaceFirst(FRONT_MATTER, "").replace(HTML_COMMENT, " ")
    return WORD.findAll(body).count()
}

/** A word for the count: letters or digits, with apostrophes inside (don't, it's). */
private val WORD = Regex("""[\p{L}\p{N}]+(?:['\u2019][\p{L}\p{N}]+)*""")

/** YAML front matter at the very start: from a `---` line to the next `---` or `...` line. */
private val FRONT_MATTER = Regex("""\A---[ \t]*\r?\n(?:[\s\S]*?\r?\n)?(?:---|\.\.\.)[ \t]*(?:\r?\n|\z)""")

/** An HTML comment, or one still being typed (no `-->` yet) to the end of the note. */
private val HTML_COMMENT = Regex("""<!--[\s\S]*?(?:-->|\z)""")
