package app.habittracker.ui

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.habittracker.R
import app.habittracker.data.Look
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.widget.previewViews
import java.util.UUID

/** Picks the palette of the app and of the widgets: one for both, or one each. */
@Composable
fun Colours(
    look: Look,
    forWidgets: Boolean,
    onForWidgets: (Boolean) -> Unit,
    onSame: (Boolean) -> Unit,
    onUse: (String) -> Unit,
    onEdit: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val same = look.widgets == null
    val current = if (forWidgets) look.widgetPalette else look.appPalette
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Header(stringResource(R.string.colours), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(16.dp, 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                WidgetPreview(
                    TrackerToday(0, stringResource(R.string.sample_limit), Threshold(10, Direction.LIMIT), 8),
                    look.widgetPalette,
                    width = 230,
                )
                WidgetPreview(
                    TrackerToday(0, stringResource(R.string.sample_goal), Threshold(8, Direction.GOAL), 5),
                    look.widgetPalette,
                    width = 150,
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .toggleable(same, role = Role.Switch, onValueChange = onSame)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.same_colours), Modifier.weight(1f), fontSize = 16.sp)
                Switch(same, onCheckedChange = null)
            }
            if (!same) Targets(forWidgets, onForWidgets)
            Column(
                Modifier.padding(16.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                look.palettes.forEach { palette ->
                    val custom = look.custom.any { it.id == palette.id }
                    PaletteRow(
                        palette,
                        palette.id == current.id,
                        { onUse(palette.id) },
                        if (custom) ({ onEdit(palette.id) }) else null,
                    )
                }
                val shades = LocalShades.current
                TextAction(
                    stringResource(R.string.create_palette),
                    { onEdit(null) },
                    Modifier
                        .fillMaxWidth()
                        .border(2.dp, shades.muted, RoundedCornerShape(18.dp))
                        .heightIn(min = 60.dp),
                )
            }
        }
    }
}

@Composable
private fun Targets(
    forWidgets: Boolean,
    onForWidgets: (Boolean) -> Unit,
) {
    val shades = LocalShades.current
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (widgets in listOf(false, true)) {
            val on = widgets == forWidgets
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (on) shades.ink else shades.card)
                    .selectable(on, role = Role.Tab) { onForWidgets(widgets) }
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(if (widgets) R.string.for_widgets else R.string.for_app),
                    color = if (on) shades.card else shades.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun PaletteRow(
    palette: Palette,
    selected: Boolean,
    onUse: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    val shades = LocalShades.current
    val dark = isSystemInDarkTheme()
    val sample =
        remember(palette, dark) {
            with(palette.shades(dark)) { listOf(far, near, reached, past, goalPart, goalFull).map { it.fill } }
        }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(shades.card)
            .border(2.5.dp, if (selected) shades.ink else Color.Transparent, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .selectable(selected, role = Role.RadioButton, onClick = onUse)
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                palette.name,
                Modifier.weight(1f),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Narrower beside Edit, so the name keeps some room on a small phone.
            Strip(sample, Modifier.width(if (onEdit == null) 168.dp else 126.dp).height(32.dp))
        }
        onEdit?.let {
            val label = stringResource(R.string.edit_palette, palette.name)
            TextAction(
                stringResource(R.string.edit),
                it,
                Modifier.padding(end = 8.dp).semantics { contentDescription = label },
            )
        }
    }
}

/** The real widget, drawn in [palette]. It does nothing when it is touched. */
@Composable
private fun WidgetPreview(
    tracker: TrackerToday,
    palette: Palette,
    width: Int,
) = AndroidView(
    factory = {
        FrameLayout(it).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    },
    modifier = Modifier.size(width.dp, 105.dp),
    update = { host ->
        host.removeAllViews()
        host.addView(previewViews(host.context, tracker, palette, width.toFloat(), 105f).apply(host.context, host))
        inert(host)
    },
)

private fun inert(view: View) {
    // Clearing the listener first: setting one makes a view clickable again.
    view.setOnClickListener(null)
    view.isClickable = false
    (view as? ViewGroup)?.let { group -> (0 until group.childCount).forEach { inert(group.getChildAt(it)) } }
}

private val toneSaver = listSaver<Tone, Double>({ listOf(it.chroma, it.hue) }, { Tone(it[0], it[1]) })

private val NEW_BACKGROUND = Tone(0.02, 90.0)
private val NEW_LIMIT = Tone(0.17, 50.0)
private val NEW_GOAL = Tone(0.13, 195.0)

/** Creates or edits a palette from three choices. The screen itself is drawn in the palette being made. */
@Composable
fun PaletteForm(
    initial: CustomPalette?,
    onBack: () -> Unit,
    onSave: (CustomPalette) -> Unit,
) {
    val unnamed = stringResource(R.string.my_palette)
    val name = rememberTextFieldState(initial?.name ?: unnamed)
    var background by rememberSaveable(stateSaver = toneSaver) { mutableStateOf(initial?.background ?: NEW_BACKGROUND) }
    var limit by rememberSaveable(stateSaver = toneSaver) { mutableStateOf(initial?.limit ?: NEW_LIMIT) }
    var goal by rememberSaveable(stateSaver = toneSaver) { mutableStateOf(initial?.goal ?: NEW_GOAL) }
    val draft = CustomPalette(initial?.id.orEmpty(), "", background, limit, goal)

    HabitTheme(draft.toPalette()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Header(stringResource(R.string.your_palette), onBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabelledField(
                    name,
                    stringResource(R.string.palette_name),
                    17.sp,
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                TonePicker(
                    stringResource(R.string.background),
                    stringResource(R.string.background_help),
                    background,
                    NEW_BACKGROUND.chroma,
                ) { background = it }
                TonePicker(
                    stringResource(R.string.limits),
                    stringResource(R.string.limits_help),
                    limit,
                    NEW_LIMIT.chroma,
                ) { limit = it }
                TonePicker(
                    stringResource(R.string.goals),
                    stringResource(R.string.goals_help),
                    goal,
                    NEW_GOAL.chroma,
                ) { goal = it }
                Samples()
                Text(
                    stringResource(R.string.palette_note),
                    color = LocalShades.current.muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                MainButton(
                    stringResource(R.string.save_and_use),
                    {
                        val typed = name.text.toString().trim()
                        onSave(
                            draft.copy(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                name = typed.ifEmpty { unnamed },
                            ),
                        )
                    },
                    Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }
}

private val HUES =
    listOf(
        R.string.red to 25.0,
        R.string.orange to 50.0,
        R.string.yellow to 90.0,
        R.string.green to 150.0,
        R.string.teal to 195.0,
        R.string.blue to 260.0,
        R.string.purple to 305.0,
    )

private val rainbow = Brush.horizontalGradient((0..360 step 15).map { oklch(0.7, Tone(0.13, it.toDouble())) })

/** Grey, some ready hues, and a slider for the ones between them. [chroma] is how strong this role's hues are. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TonePicker(
    name: String,
    help: String,
    tone: Tone,
    chroma: Double,
    onPick: (Tone) -> Unit,
) {
    val shades = LocalShades.current
    val faint = chroma < 0.05
    val dark = isSystemInDarkTheme()
    Column(
        Modifier.fillMaxWidth().background(shades.card, RoundedCornerShape(22.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(
            Modifier.padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Text(help, color = shades.muted, fontSize = 14.sp)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                // One row where eight fingers fit, else two even ones.
                maxItemsInEachRow = if (maxWidth >= 384.dp) 8 else 4,
            ) {
                val choices =
                    listOf(R.string.grey to Tone(0.0, 0.0)) + HUES.map { (id, hue) -> id to Tone(chroma, hue) }
                choices.forEach { (id, choice) ->
                    val label = "$name, ${stringResource(id)}"
                    // A background tint is too faint to tell apart, so its sample is stronger than the result.
                    val sample =
                        if (faint) {
                            oklch(
                                if (dark) 0.42 else 0.88,
                                choice.copy(chroma = choice.chroma * 2),
                            )
                        } else {
                            oklch(0.65, choice)
                        }
                    val on = choice == tone
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .selectable(on, role = Role.RadioButton) { onPick(choice) }
                            .semantics { contentDescription = label }
                            .border(2.dp, if (on) shades.ink else Color.Transparent, CircleShape)
                            .padding(6.dp)
                            .background(sample, CircleShape),
                    )
                }
            }
        }
        val slider = stringResource(R.string.hue, name)
        val state = remember { SliderState(tone.hue.toFloat(), trackRange = 0f..359f) }
        state.value = tone.hue.toFloat()
        Slider(
            state = state,
            onValueChange = { onPick(Tone(chroma, it.toDouble())) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).semantics { contentDescription = slider },
            thumb = {
                Box(
                    Modifier.size(28.dp).background(shades.ink, CircleShape).border(3.dp, shades.card, CircleShape),
                )
            },
            track = { Box(Modifier.fillMaxWidth().height(12.dp).background(rainbow, CircleShape)) },
        )
    }
}

/** Every state a tracker can have, as small widgets. */
@Composable
private fun Samples() {
    val shades = LocalShades.current
    val limit = Threshold(10, Direction.LIMIT)
    val goal = Threshold(8, Direction.GOAL)
    val samples = listOf(3 to limit, 8 to limit, 10 to limit, 13 to limit, 5 to goal, 8 to goal)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        samples.forEach { (count, threshold) ->
            val colors = shades.of(count, threshold)
            val part = TrackerToday(0, "", threshold, count).part
            Column(
                Modifier
                    .weight(1f)
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.base)
                    .drawBehind {
                        val height = size.height * part
                        drawRect(colors.fill, Offset(0f, size.height - height), Size(size.width, height))
                    }.padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FitText("$count", 28.sp, color = colors.on, weight = FontWeight.SemiBold, style = countStyle)
                FitText(
                    statusOf(LocalResources.current, count, threshold).orEmpty(),
                    12.sp,
                    color = colors.on,
                    weight = FontWeight.Medium,
                )
            }
        }
    }
}
