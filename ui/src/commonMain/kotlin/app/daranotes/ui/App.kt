package app.daranotes.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.daranotes.MainViewModel
import app.daranotes.Screen

/** The whole app: theme, snackbar, back navigation and the current screen. */
@Composable
fun App(vm: MainViewModel) {
    AppTheme {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
        BackHandler(enabled = vm.backStack.size > 1) { vm.back() }
        // Back from a shortcut or mouse button (vm.shortcutBack) goes through the same
        // dispatcher as the system's Back, so whatever is on top handles it: an open menu or
        // dialog closes, Settings asks about unsaved changes, and otherwise the screen goes.
        // (Android has no dispatcher here; MainActivity sends its own Back.)
        val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
        DisposableEffect(dispatcher) {
            if (dispatcher == null) return@DisposableEffect onDispose {}
            val input = DirectNavigationEventInput()
            dispatcher.addInput(input)
            vm.sendBack = input::backCompleted
            onDispose {
                vm.sendBack = null
                dispatcher.removeInput(input)
            }
        }
        // During some rotations (e.g. to upside down) the window can be tiny for a frame.
        // Material list rows throw if laid out narrower than their padding, so never lay the
        // app out below a usable size; the excess is just clipped.
        Box(Modifier.fillMaxSize().atLeastSize(MIN_LAYOUT, MIN_LAYOUT)) {
            val screen = vm.current
            // Settings keeps unsaved changes only while it's composed, so while help opened
            // from it is showing, it stays composed (at this same spot) but isn't placed.
            val helpOverSettings = screen is Screen.Help && vm.backStack.lastOrNull { it !is Screen.Help } == Screen.Settings
            if (screen == Screen.Settings || helpOverSettings) {
                Box(if (helpOverSettings) Modifier.notPlaced() else Modifier) {
                    // Recreated when the repository is set up or discarded, so it shows the
                    // right buttons (the settings themselves are saved by then).
                    key(vm.settings.isConfigured) {
                        SettingsScreen(vm, snackbar, active = !helpOverSettings)
                    }
                }
            }
            when (screen) {
                Screen.Notes -> NotesScreen(vm, snackbar)
                Screen.Settings -> {}
                is Screen.Graph -> GraphScreen(vm, screen, snackbar)
                Screen.Orphans -> OrphansScreen(vm, snackbar)
                Screen.Placeholders -> PlaceholdersScreen(vm, snackbar)
                Screen.Tags -> TagsScreen(vm, snackbar)
                is Screen.Connections -> ConnectionsScreen(vm, screen, snackbar)
                is Screen.Help -> key(screen.page) { HelpScreen(vm, screen, snackbar) }
                Screen.Templates -> TemplatesScreen(vm, snackbar)
                Screen.Calendar -> CalendarScreen(vm, snackbar)
                // key(): each note gets its own editor state, so leaving note A for note B can
                // never flush B's text into A.
                is Screen.Editor -> key(screen.path) { EditorScreen(vm, screen, snackbar) }
            }
        }
        // New note, from the note list or Cmd+N anywhere: over the current screen, which is
        // left only once the note is created.
        if (vm.aboutShown.value) {
            AboutDialog(vm.platform.version, onDismiss = { vm.aboutShown.value = false })
        }
        if (vm.newNoteRequested.value) {
            NewNoteDialog(
                linked = vm.settings.linkFromIndex,
                onDismiss = { vm.newNoteRequested.value = false },
                onCreate = { title ->
                    vm.newNoteRequested.value = false
                    vm.createNoteFromDialog(title)
                },
            )
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = platformColorScheme(isSystemInDarkTheme()), content = content)
}

/** Measures the content (so it stays composed, with its state) but neither places nor draws it. */
private fun Modifier.notPlaced(): Modifier = layout { measurable, c ->
    measurable.measure(c)
    layout(0, 0) {}
}

/** Smaller than any real Android window (the system minimum is about 220dp). */
private val MIN_LAYOUT = 200.dp

/**
 * Measures the content at least [minWidth] x [minHeight] even when this element is given less
 * room, clipping what doesn't fit, instead of handing children impossibly small constraints.
 */
private fun Modifier.atLeastSize(minWidth: Dp, minHeight: Dp): Modifier = clipToBounds().layout { measurable, c ->
    val w = if (c.hasBoundedWidth) maxOf(c.maxWidth, minWidth.roundToPx()) else c.maxWidth
    val h = if (c.hasBoundedHeight) maxOf(c.maxHeight, minHeight.roundToPx()) else c.maxHeight
    val placeable = measurable.measure(
        Constraints(minWidth = minOf(c.minWidth, w), maxWidth = w, minHeight = minOf(c.minHeight, h), maxHeight = h),
    )
    layout(c.constrainWidth(placeable.width), c.constrainHeight(placeable.height)) { placeable.place(0, 0) }
}
