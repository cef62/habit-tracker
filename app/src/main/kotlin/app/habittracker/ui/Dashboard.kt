package app.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.domain.goalReached
import app.habittracker.domain.overLimit

// Tabular digits keep the count from shifting sideways as it changes.
private val countStyle =
    TextStyle(fontSize = 88.sp, lineHeight = 96.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dashboard(
    trackers: List<TrackerToday>?,
    onCreate: () -> Unit,
    onOpen: (Long) -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.today)) }) },
        floatingActionButton = {
            if (!trackers.isNullOrEmpty()) {
                ExtendedFloatingActionButton(onClick = onCreate) { Text(stringResource(R.string.new_tracker)) }
            }
        },
    ) { padding ->
        when {
            // Still loading: showing the empty state now would flash it on every start.
            trackers == null -> Unit
            trackers.isEmpty() ->
                Column(
                    // Centred while it fits, and scrollable when large text or landscape make it taller.
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.empty_body), textAlign = TextAlign.Center)
                    Button(onClick = onCreate) { Text(stringResource(R.string.create_tracker)) }
                }

            else ->
                LazyColumn(
                    Modifier.fillMaxSize().padding(padding),
                    // Bottom room so the last card can scroll above the floating button.
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(trackers, key = { it.id }) { tracker ->
                        TrackerCard(tracker, onOpen, onAdd, onRemove)
                    }
                }
        }
    }
}

@Composable
private fun TrackerCard(
    tracker: TrackerToday,
    onOpen: (Long) -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit,
) {
    val colors = levelColors(tracker.count, tracker.threshold, isSystemInDarkTheme())
    val showHistory = stringResource(R.string.show_history)
    val add = stringResource(R.string.add_one, tracker.title)
    val remove = stringResource(R.string.remove_one, tracker.title)
    Card(
        onClick = { onOpen(tracker.id) },
        modifier =
            Modifier.fillMaxWidth().semantics {
                onClick(label = showHistory, action = null)
            },
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.content),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                tracker.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // A fixed height, and the count shrinks to the room left: the buttons below never move.
            Row(
                Modifier.height(with(LocalDensity.current) { countStyle.lineHeight.toDp() }),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    tracker.count.toString(),
                    Modifier.weight(1f, fill = false).alignByBaseline(),
                    style = countStyle,
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = countStyle.fontSize),
                )
                tracker.threshold?.let { threshold ->
                    Text(
                        stringResource(R.string.of_threshold, threshold.value),
                        Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                    )
                }
            }
            Status(tracker)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { onRemove(tracker.id) },
                    modifier = Modifier.size(64.dp).semantics { contentDescription = remove },
                    enabled = tracker.count > 0,
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.content,
                            disabledContentColor = colors.content.copy(alpha = 0.38f),
                        ),
                    border = BorderStroke(1.dp, colors.content.copy(alpha = if (tracker.count > 0) 1f else 0.38f)),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text("−", fontSize = 28.sp)
                }
                Button(
                    onClick = { onAdd(tracker.id) },
                    modifier = Modifier.weight(1f).height(64.dp).semantics { contentDescription = add },
                    colors =
                        ButtonDefaults.buttonColors(containerColor = colors.content, contentColor = colors.container),
                ) {
                    Text("+", fontSize = 32.sp)
                }
            }
        }
    }
}

// Its line is there even when empty: a line that appears would push the buttons down under a quick second tap.
@Composable
private fun Status(tracker: TrackerToday) {
    val over = tracker.threshold?.let { overLimit(tracker.count, it) } ?: 0
    val reached = tracker.threshold?.let { goalReached(tracker.count, it) } == true
    val spoken = stringResource(R.string.goal_reached)
    val style = MaterialTheme.typography.titleLarge
    Text(
        when {
            over > 0 -> stringResource(R.string.over_limit, over)
            reached -> "✓"
            else -> ""
        },
        // A fixed height, since the check mark's fallback font is taller than the other text.
        Modifier
            .height(with(LocalDensity.current) { style.lineHeight.toDp() })
            .semantics { if (reached) contentDescription = spoken },
        style = style,
        maxLines = 1,
    )
}
