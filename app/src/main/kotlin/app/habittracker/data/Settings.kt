package app.habittracker.data

import android.content.Context
import androidx.core.content.edit
import app.habittracker.ui.CustomPalette
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.PRESETS
import app.habittracker.ui.Palette
import app.habittracker.ui.Tone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Look(
    val app: String = DEFAULT_PALETTE.id,
    // Null while the widgets use the app's palette.
    val widgets: String? = null,
    val custom: List<CustomPalette> = emptyList(),
    // The tracker whose card is open on the dashboard.
    val selected: Long? = null,
) {
    val palettes: List<Palette> get() = PRESETS + custom.map { it.toPalette() }
    val appPalette: Palette get() = find(app)
    val widgetPalette: Palette get() = find(widgets ?: app)

    private fun find(id: String) = palettes.firstOrNull { it.id == id } ?: DEFAULT_PALETTE
}

/** What the user chose about how the app looks. Saved at once, and kept when the app closes. */
class Settings(
    context: Context,
    private val onWidgetsChange: () -> Unit,
) {
    private val saved = context.getSharedPreferences("look", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val look: StateFlow<Look> = state.asStateFlow()

    fun select(trackerId: Long?) = change(state.value.copy(selected = trackerId))

    fun useForApp(paletteId: String) = change(state.value.copy(app = paletteId))

    /** Null makes the widgets follow the app. */
    fun useForWidgets(paletteId: String?) = change(state.value.copy(widgets = paletteId))

    /** Adds the palette, or replaces the one with its id. */
    fun save(palette: CustomPalette) {
        val custom = state.value.custom
        val next =
            if (custom.any { it.id == palette.id }) {
                custom.map { if (it.id == palette.id) palette else it }
            } else {
                custom + palette
            }
        change(state.value.copy(custom = next))
    }

    private fun change(next: Look) {
        val redraw = next.widgetPalette != state.value.widgetPalette
        state.value = next
        saved.edit {
            putString("app", next.app)
            putString("widgets", next.widgets)
            putString("custom", JSONArray(next.custom.map { it.toJson() }).toString())
            putLong("selected", next.selected ?: 0)
        }
        if (redraw) onWidgetsChange()
    }

    private fun read(): Look {
        val custom = JSONArray(saved.getString("custom", null) ?: "[]")
        return Look(
            app = saved.getString("app", null) ?: DEFAULT_PALETTE.id,
            widgets = saved.getString("widgets", null),
            custom = (0 until custom.length()).map { custom.getJSONObject(it).toPalette() },
            selected = saved.getLong("selected", 0).takeIf { it != 0L },
        )
    }
}

private fun Tone.toJson() = JSONArray(listOf(chroma, hue))

private fun JSONObject.tone(key: String) = getJSONArray(key).let { Tone(it.getDouble(0), it.getDouble(1)) }

private fun CustomPalette.toJson() =
    JSONObject()
        .put("id", id)
        .put("name", name)
        .put("background", background.toJson())
        .put("limit", limit.toJson())
        .put("goal", goal.toJson())

private fun JSONObject.toPalette() =
    CustomPalette(getString("id"), getString("name"), tone("background"), tone("limit"), tone("goal"))
