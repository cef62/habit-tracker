package app.habittracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.habittracker.R
import app.habittracker.data.HabitRepository
import app.habittracker.domain.Bar
import app.habittracker.domain.Range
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

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tracker?.title.orEmpty()) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } },
                actions = { TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Range.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = range == option,
                        onClick = { range = option },
                        shape = SegmentedButtonDefaults.itemShape(index, Range.entries.size),
                        // No check icon: it squeezes "6 months" onto two lines.
                        icon = {},
                    ) {
                        Text(stringResource(option.label))
                    }
                }
            }
            history?.let { (shown, bars, firstTap) ->
                // Only Week and Month have one bar per day, which a daily threshold can be compared with.
                val threshold =
                    tracker?.threshold?.value?.takeIf { shown == Range.WEEK || shown == Range.MONTH }
                Summary(shown, bars, firstTap, repository.today())
                Chart(shown, bars, threshold)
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
    Column {
        Text(stringResource(R.string.total, total), style = MaterialTheme.typography.displaySmall)
        if (range != Range.DAY) {
            val average = dailyAverage(total, bars.first().start.toLocalDate(), firstTap, today)
            Text(stringResource(R.string.daily_average, average))
        }
    }
}

@Composable
private fun Chart(
    range: Range,
    bars: List<Bar>,
    threshold: Int?,
) {
    val highest = bars.maxOf { it.count }
    val top = maxOf(highest, threshold ?: 0, 1)
    val barColor = MaterialTheme.colorScheme.primary
    val lineColor = MaterialTheme.colorScheme.onSurface
    val line = threshold?.let { stringResource(R.string.threshold_line, it) }
    val summary =
        stringResource(R.string.chart_summary, stringResource(range.label), bars.sumOf { it.count }, highest) +
            line?.let { " $it" }.orEmpty()
    val format = DateTimeFormatter.ofPattern(if (range == Range.DAY) "HH:mm" else "d MMM")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.highest, highest), style = MaterialTheme.typography.labelLarge)
        Canvas(Modifier.fillMaxWidth().height(220.dp).semantics { contentDescription = summary }) {
            val slot = size.width / bars.size
            val width = slot - 2.dp.toPx()
            bars.forEachIndexed { i, bar ->
                if (bar.count == 0) return@forEachIndexed
                val height = size.height * bar.count / top
                val corner = CornerRadius(4.dp.toPx())
                val path = Path()
                path.addRoundRect(
                    RoundRect(
                        Rect(Offset(i * slot + 1.dp.toPx(), size.height - height), Size(width, height)),
                        topLeft = corner,
                        topRight = corner,
                    ),
                )
                drawPath(path, barColor)
            }
            drawLine(lineColor.copy(alpha = 0.3f), Offset(0f, size.height), Offset(size.width, size.height))
            if (threshold != null) {
                val y = size.height - size.height * threshold / top
                drawLine(
                    lineColor,
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(bars.first(), bars[bars.size / 2], bars.last()).forEach {
                Text(it.start.format(format), style = MaterialTheme.typography.labelMedium)
            }
        }
        line?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
