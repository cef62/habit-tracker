package app.habittracker.widget

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.domain.goalReached
import app.habittracker.domain.overLimit
import app.habittracker.ui.levelColors
import androidx.glance.unit.ColorProvider as GlanceColor

// The smallest width and height of a tap zone.
private val TOUCH = 48.dp

// From this height the title gets a line of its own above the count.
private val TALL = 120.dp

// Three zones side by side need this much.
private val THREE_ZONES = 160.dp

// Rough sizes of a text, in dp per sp: a digit's width, a letter's width and a line's height. Generous on purpose.
private const val DIGIT = 0.62f
private const val LETTER = 0.55f
private const val LINE = 1.35f

private class Look(
    val content: GlanceColor,
    val faded: GlanceColor,
)

/** What the three zones of a placed widget say and do. */
private class Zones(
    val title: String,
    val count: String,
    val secondary: List<String>,
    val look: Look,
    val add: GlanceModifier,
    val remove: GlanceModifier,
    val open: GlanceModifier,
    val canRemove: Boolean,
)

private fun zone(
    action: Action,
    spoken: String,
) = GlanceModifier.clickable(action).semantics { contentDescription = spoken }

@Composable
fun WidgetContent(
    tracker: TrackerToday?,
    configure: Intent,
    open: Intent,
) {
    val context = LocalContext.current
    val count = tracker?.count ?: 0
    val light = levelColors(count, tracker?.threshold, dark = false)
    val dark = levelColors(count, tracker?.threshold, dark = true)

    fun color(alpha: Float) =
        ColorProvider(day = light.content.copy(alpha = alpha), night = dark.content.copy(alpha = alpha))
    val look = Look(color(1f), color(0.38f))
    val root =
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ColorProvider(day = light.container, night = dark.container))
            .cornerRadius(24.dp)

    if (tracker == null) {
        val choose = context.getString(R.string.choose_tracker)
        Box(root.then(zone(actionStartActivity(configure), choose)), contentAlignment = Alignment.Center) {
            Text(choose, style = style(look.content, 14f), maxLines = 2)
        }
        return
    }

    val threshold = tracker.threshold
    val over = threshold?.let { overLimit(count, it) } ?: 0
    val reached = threshold?.let { goalReached(count, it) } == true
    val of = threshold?.let { context.getString(R.string.of_threshold, it.value) }
    val status =
        when {
            over > 0 -> context.getString(R.string.over_limit, over)
            reached -> "✓"
            else -> null
        }
    val id = actionParametersOf(trackerIdParameter to tracker.id)
    val add = actionRunCallback<AddTapAction>(id)
    val addSpoken =
        listOfNotNull(
            context.getString(R.string.add_one, tracker.title),
            count.toString(),
            of,
            if (reached) context.getString(R.string.goal_reached) else status,
        ).joinToString(" ")
    val canRemove = count > 0
    val zones =
        Zones(
            title = tracker.title,
            count = count.toString(),
            secondary = listOfNotNull(of, status),
            look = look,
            add = zone(add, addSpoken),
            remove =
                zone(
                    if (canRemove) actionRunCallback<RemoveTapAction>(id) else actionRunCallback<NoAction>(),
                    context.getString(
                        if (canRemove) R.string.remove_one else R.string.nothing_to_remove,
                        tracker.title,
                    ),
                ),
            open = zone(actionStartActivity(open), context.getString(R.string.open_tracker, tracker.title)),
            canRemove = canRemove,
        )
    // Whatever no zone claims, such as the space above the minus, adds too.
    Box(root.clickable(add)) {
        if (LocalSize.current.height >= TALL) Tall(zones) else OneRow(zones)
    }
}

@Composable
private fun Tall(zones: Zones) {
    val size = LocalSize.current
    val scale = LocalContext.current.resources.configuration.fontScale
    val width = size.width - TOUCH - 8.dp
    val height = size.height - TOUCH - 4.dp
    val line = (14f * LINE * scale).dp
    // The threshold line goes first; the count shrinks before it is ever clipped.
    val showSecondary = zones.secondary.isNotEmpty() && height >= line + (28f * LINE * scale).dp
    val countHeight = if (showSecondary) height - line else height
    val countSize = fit(zones.count, 40f, width, countHeight, scale)

    Column(GlanceModifier.fillMaxSize()) {
        Box(
            GlanceModifier
                .fillMaxWidth()
                .height(TOUCH)
                .padding(horizontal = 12.dp)
                .then(zones.open),
            contentAlignment = Alignment.Center,
        ) {
            Text(zones.title, style = style(zones.look.content, 14f), maxLines = 1)
        }
        Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
            Box(GlanceModifier.width(TOUCH).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                Minus(zones, GlanceModifier.size(TOUCH))
            }
            Column(
                GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .padding(end = 8.dp)
                    .then(zones.add),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Count(zones, countSize)
                if (showSecondary) {
                    Text(zones.secondary.joinToString("  "), style = style(zones.look.content, 14f), maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun OneRow(zones: Zones) {
    val size = LocalSize.current
    val scale = LocalContext.current.resources.configuration.fontScale
    val height = size.height - 4.dp
    val three = size.width >= THREE_ZONES
    // Wide enough to read, never wider than what is left to the count.
    val titleWidth = if (three) maxOf(TOUCH, (size.width - TOUCH) * 0.4f) else 0.dp
    val width = size.width - TOUCH - titleWidth - 4.dp

    val smallLine = (12f * LINE * scale).dp
    // Without a zone of its own the title sits above the count, if both fit.
    val titleAbove = !three && height >= smallLine + (24f * LINE * scale).dp
    val below =
        three && zones.secondary.isNotEmpty() && height >= smallLine + (24f * LINE * scale).dp
    val countHeight = if (titleAbove || below) height - smallLine else height
    val countSize = fit(zones.count, 28f, width, countHeight, scale)
    val countWidth = (zones.count.length * DIGIT * countSize * scale).dp
    val secondaryWidth = ((zones.secondary.maxOfOrNull { it.length } ?: 0) * LETTER * 12f * scale).dp
    val beside =
        !below &&
            zones.secondary.isNotEmpty() &&
            countWidth + secondaryWidth + 4.dp <= width &&
            height >= smallLine * zones.secondary.size

    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Minus(zones, GlanceModifier.width(TOUCH).fillMaxHeight())
        if (three) {
            Box(
                GlanceModifier.width(titleWidth).fillMaxHeight().then(zones.open),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(zones.title, style = style(zones.look.content, 14f), maxLines = 1)
            }
        }
        Column(
            GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(end = 4.dp)
                .then(zones.add),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (titleAbove) Text(zones.title, style = style(zones.look.content, 12f), maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Count(zones, countSize)
                if (beside) {
                    Column(GlanceModifier.padding(start = 4.dp)) {
                        zones.secondary.forEach { Text(it, style = style(zones.look.content, 12f), maxLines = 1) }
                    }
                }
            }
            if (below) {
                Text(zones.secondary.joinToString(" "), style = style(zones.look.content, 12f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun Minus(
    zones: Zones,
    modifier: GlanceModifier,
) {
    Box(modifier.then(zones.remove), contentAlignment = Alignment.Center) {
        Text("−", style = style(if (zones.canRemove) zones.look.content else zones.look.faded, 24f))
    }
}

@Composable
private fun Count(
    zones: Zones,
    size: Float,
) {
    Text(
        zones.count,
        style = TextStyle(color = zones.look.content, fontSize = size.sp, fontWeight = FontWeight.Bold),
        maxLines = 1,
    )
}

/** The largest size up to [largest] at which the whole count fits. */
private fun fit(
    count: String,
    largest: Float,
    width: Dp,
    height: Dp,
    scale: Float,
) = minOf(largest, width.value / (count.length * DIGIT * scale), height.value / (LINE * scale))

private fun style(
    color: GlanceColor,
    size: Float,
) = TextStyle(color = color, fontSize = size.sp, textAlign = TextAlign.Center)
