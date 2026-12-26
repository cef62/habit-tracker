package app.habittracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.habittracker.data.HabitRepository
import app.habittracker.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class Screen { DASHBOARD, FORM, HISTORY, COLOURS, PALETTE }

private const val NEW = 0L

/** [scope] runs the writes, so they finish even when the screen that started them is gone. */
@Composable
fun HabitTrackerApp(
    repository: HabitRepository,
    settings: Settings,
    scope: CoroutineScope,
    requested: Long? = null,
    onRequestShown: () -> Unit = {},
) {
    var screen by rememberSaveable { mutableStateOf(Screen.DASHBOARD) }
    var id by rememberSaveable { mutableLongStateOf(NEW) }

    // Which palette is edited, and whose colours are chosen while the widgets have their own.
    var paletteId by rememberSaveable { mutableStateOf<String?>(null) }
    var forWidgets by rememberSaveable { mutableStateOf(false) }
    val look by settings.look.collectAsStateWithLifecycle()

    // Keeps each screen's scroll and choices while another one is on top of it.
    val states = rememberSaveableStateHolder()

    fun key(
        of: Screen,
        tracker: Long,
    ) = if (of == Screen.DASHBOARD) of.name else "${of.name} $tracker"

    fun show(
        next: Screen,
        tracker: Long = id,
    ) {
        // What is left for good starts fresh the next time: a form always, a history once closed.
        if (screen == Screen.FORM || screen == Screen.PALETTE) states.removeState(key(screen, id))
        if (next == Screen.DASHBOARD || tracker != id) states.removeState(key(Screen.HISTORY, id))
        screen = next
        id = tracker
    }
    val back = {
        show(
            when {
                screen == Screen.FORM && id != NEW -> Screen.HISTORY
                screen == Screen.PALETTE -> Screen.COLOURS
                else -> Screen.DASHBOARD
            },
        )
    }

    fun use(palette: String) = if (forWidgets) settings.useForWidgets(palette) else settings.useForApp(palette)

    LaunchedEffect(requested) {
        if (requested != null) {
            // Deleted since the widget was drawn: nothing to show but the dashboard.
            val exists = repository.tracker(requested).first() != null
            show(if (exists) Screen.HISTORY else Screen.DASHBOARD, requested)
            onRequestShown()
        }
    }
    BackHandler(enabled = screen != Screen.DASHBOARD, onBack = back)

    HabitTheme(look.appPalette) {
        states.SaveableStateProvider(key(screen, id)) {
            when (screen) {
                Screen.DASHBOARD -> {
                    val trackers by remember { repository.trackers() }.collectAsStateWithLifecycle(null)
                    Dashboard(
                        trackers = trackers,
                        selected = look.selected,
                        onSelect = settings::select,
                        onCreate = { show(Screen.FORM, NEW) },
                        onOpen = { show(Screen.HISTORY, it) },
                        onAdd = { scope.launch { repository.add(it) } },
                        onRemove = { scope.launch { repository.removeLast(it) } },
                        onColours = {
                            forWidgets = false
                            show(Screen.COLOURS)
                        },
                    )
                }

                Screen.FORM -> {
                    val tracker by remember(id) { repository.tracker(id) }.collectAsStateWithLifecycle(null)
                    // An edited tracker is shown only once it is loaded, so the fields start from its values.
                    if (id == NEW || tracker != null) {
                        TrackerForm(
                            initial = tracker,
                            onBack = back,
                            onSave = { title, threshold ->
                                val edited = id
                                scope.launch {
                                    if (edited == NEW) {
                                        repository.create(title, threshold)
                                    } else {
                                        repository.update(edited, title, threshold)
                                    }
                                }
                                back()
                            },
                            onDelete = {
                                val deleted = id
                                scope.launch { repository.delete(deleted) }
                                show(Screen.DASHBOARD)
                            },
                        )
                    }
                }

                Screen.HISTORY ->
                    History(repository, id, onBack = back, onEdit = { show(Screen.FORM) })

                Screen.COLOURS ->
                    Colours(
                        look = look,
                        forWidgets = forWidgets,
                        onForWidgets = { forWidgets = it },
                        onSame = { same ->
                            forWidgets = false
                            settings.useForWidgets(if (same) null else look.app)
                        },
                        onUse = ::use,
                        onEdit = {
                            paletteId = it
                            show(Screen.PALETTE)
                        },
                        onBack = back,
                    )

                Screen.PALETTE ->
                    PaletteForm(
                        initial = look.custom.firstOrNull { it.id == paletteId },
                        onBack = back,
                        onSave = {
                            settings.save(it)
                            use(it.id)
                            back()
                        },
                    )
            }
        }
    }
}
