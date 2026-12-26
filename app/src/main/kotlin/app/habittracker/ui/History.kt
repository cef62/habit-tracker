package app.habittracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.habittracker.R
import app.habittracker.data.HabitRepository
import app.habittracker.domain.Bar
import app.habittracker.domain.Direction
import app.habittracker.domain.Range
import app.habittracker.domain.Threshold
import app.habittracker.domain.dailyAverage
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Range.label
    get() =
        when (this) {
            Range.DAY -> R.string.range_day
            Range.WEEK -> R.string.range_week
            Range.MONTH -> R.string.range_month
            Range.SIX_MONTHS -> R.string.range_six_months
        }

private val Range.period
    get() =
        when (this) {
            Range.DAY -> R.string.today_plain
            Range.WEEK -> R.string.last_week
            Range.MONTH -> R.string.last_month
            Range.SIX_MONTHS -> R.string.last_six_months
        }

// Only these have one bar per day, which a daily threshold can be compared with.
private val Range.byDay get() = this == Range.WEEK || this == Range.MONTH

@Composable
fun History(
    repository: HabitRepository,
    id: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    var range by rememberSaveable { mutableStateOf(Range.DAY) }
    val tracker by remember(id) { repository.tracker(id) }.collectAsStateWithLifecycle(null)
    // The range travels with its bars, so the old bars are never drawn under a new range's labels.
    val history by remember(id, range) {
        val shown = range
        repository.history(id, shown).combine(repository.firstTapDay(id)) { bars, first -> Triple(shown, bars, first) }
    }.collectAsStateWithLifecycle(null)

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        // The chart takes what the rest leaves, and the screen scrolls when that is too little.
        val chartHeight = (maxHeight - 300.dp).coerceAtLeast(280.dp)
        Column(Modifier.fillMaxSize()) {
            Header(tracker?.title.orEmpty(), onBack) { TextAction(stringResource(R.string.edit), onEdit) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Ranges(range) { range = it }
                history?.let { (shown, bars, firstTap) ->
                    Summary(shown, bars, firstTap, repository.today())
                    Chart(shown, bars, tracker?.threshold, chartHeight)
                }
            }
        }
    }
}

@Composable
private fun Ranges(
    selected: Range,
    onSelect: (Range) -> Unit,
) {
    val shades = LocalShades.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp)
            .background(shades.card, RoundedCornerShape(18.dp))
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Range.entries.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) shades.ink else Color.Transparent)
                    .selectable(on, role = Role.Tab) { onSelect(option) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                FitText(
                    stringResource(option.label),
                    16.sp,
                    color = if (on) shades.card else shades.ink,
                    weight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun Summary(
    range: Range,
    bars: List<Bar>,
    firstTap: LocalDate?,
    today: LocalDate,
) {
    val total = bars.sumOf { it.count }
    Row(
        Modifier.fillMaxWidth().padding(24.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Number(total, 68.dp, Modifier.height(68.dp).weight(1f, fill = false))
        Column(Modifier.weight(1f)) {
            FitText(stringResource(range.period), 17.sp)
            val average = dailyAverage(total, bars.first().start.toLocalDate(), firstTap, today)
            FitText(
                if (range == Range.DAY) {
                    stringResource(R.string.by_hour)
                } else {
                    stringResource(R.string.daily_average, average)
                },
                17.sp,
                color = LocalShades.current.muted,
            )
        }
    }
}

@Composable
private fun Chart(
    range: Range,
    bars: List<Bar>,
    threshold: Threshold?,
    height: Dp,
) {
    val shades = LocalShades.current
    val highest = bars.maxOf { it.count }
    val limit = threshold?.takeIf { range.byDay }
    // A single tap in an hour is not a bar as high as the chart.
    val top = maxOf(highest, limit?.value ?: 0, if (range == Range.DAY) 3 else 1)
    val summary =
        stringResource(R.string.chart_summary, stringResource(range.label), bars.sumOf { it.count }, highest) +
            limit?.let { " " + stringResource(R.string.threshold_line, it.value) }.orEmpty()
    val lineName =
        limit?.let {
            stringResource(if (it.direction == Direction.LIMIT) R.string.limit else R.string.goal) + "\n${it.value}"
        }

    fun colour(count: Int) =
        when {
            limit != null -> shades.of(count, limit).bar
            // Hours and weeks are not compared with a daily threshold, so their colour says nothing about it.
            threshold == null -> shades.ink
            threshold.direction == Direction.GOAL -> shades.goalPart.bar
            else -> shades.near.bar
        }

    val ticks =
        when (range) {
            Range.DAY -> listOf(0, 6, 12, 18, 23)
            Range.WEEK -> bars.indices.toList()
            else -> listOf(0, bars.size / 2, bars.lastIndex)
        }
    val format =
        DateTimeFormatter.ofPattern(
            when (range) {
                Range.DAY -> "HH:mm"
                Range.WEEK -> "EEE"
                else -> "d MMM"
            },
        )
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    val labelStyle = base.merge(TextStyle(shades.ink, 15.sp, FontWeight.Medium, fontFeatureSettings = "tnum"))
    val tickStyle = base.merge(TextStyle(shades.muted, 14.sp))
    val nameStyle = base.merge(TextStyle(shades.ink, 13.sp, FontWeight.Medium, textAlign = TextAlign.End))

    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            .background(shades.card, RoundedCornerShape(28.dp))
            .padding(16.dp)
            .height(height)
            .semantics { contentDescription = summary },
    ) {
        val name = lineName?.let { measurer.measure(it, nameStyle) }
        val tickTexts = ticks.map { measurer.measure(bars[it].start.format(format), tickStyle) }
        val label = measurer.measure("0", labelStyle).size.height
        // The threshold's name has a column of its own at the end, so no bar runs through it.
        val width = size.width - (name?.let { it.size.width + 8.dp.toPx() } ?: 0f)
        val bottom = size.height - tickTexts.maxOf { it.size.height } - 8.dp.toPx()
        val room = bottom - maxOf(label, name?.size?.height ?: 0) - 4.dp.toPx()
        val gap = if (range == Range.WEEK) 10.dp.toPx() else 3.dp.toPx()
        val barWidth = (width - gap * (bars.size - 1)) / bars.size
        val radius = CornerRadius(minOf(if (range == Range.WEEK) 10.dp.toPx() else 4.dp.toPx(), barWidth / 2))

        fun left(i: Int) = i * (barWidth + gap)

        fun centred(
            i: Int,
            textWidth: Int,
            end: Float,
        ) = (left(i) + barWidth / 2 - textWidth / 2f).coerceIn(0f, (end - textWidth).coerceAtLeast(0f))
        val firstHighest = bars.indexOfFirst { it.count == highest }
        bars.forEachIndexed { i, bar ->
            val barHeight = room * bar.count / top
            if (bar.count > 0) {
                val path = Path()
                path.addRoundRect(
                    RoundRect(
                        Rect(Offset(left(i), bottom - barHeight), Size(barWidth, barHeight)),
                        topLeft = radius,
                        topRight = radius,
                    ),
                )
                drawPath(path, colour(bar.count))
            }
            // Each day of a week has its number. Narrower bars only have room for the highest one's.
            if (range == Range.WEEK || (i == firstHighest && highest > 0)) {
                val text = measurer.measure("${bar.count}", labelStyle)
                // shortcut: at a large text size four-digit numbers of a week touch; shrink them if anyone counts so high.
                drawText(
                    text,
                    topLeft =
                        Offset(
                            centred(i, text.size.width, width),
                            bottom - barHeight - text.size.height,
                        ),
                )
            }
        }
        drawLine(shades.line, Offset(0f, bottom), Offset(size.width, bottom), 1.5.dp.toPx())
        if (limit != null && name != null) {
            val y = bottom - room * limit.value / top
            drawLine(
                shades.ink,
                Offset(0f, y),
                Offset(size.width, y),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
            drawText(name, topLeft = Offset(size.width - name.size.width, y - name.size.height - 2.dp.toPx()))
        }
        // Large text keeps only the ticks that do not run into the one before.
        var end = Float.NEGATIVE_INFINITY
        ticks.forEachIndexed { n, i ->
            val x = centred(i, tickTexts[n].size.width, size.width)
            if (x < end + 4.dp.toPx()) return@forEachIndexed
            drawText(tickTexts[n], topLeft = Offset(x, bottom + 8.dp.toPx()))
            end = x + tickTexts[n].size.width
        }
    }
}
