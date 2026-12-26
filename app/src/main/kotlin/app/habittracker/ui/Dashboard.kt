package app.habittracker.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.habittracker.R
import app.habittracker.data.TrackerToday

/** How much of its threshold a tracker has used, from 0 to 1. Nothing without a threshold. */
internal val TrackerToday.part: Float
    get() = threshold?.let { (count.toFloat() / it.value).coerceAtMost(1f) } ?: 0f

/** "of 8, 3 to go", or "today" for a plain counter. */
@Composable
internal fun TrackerToday.line(): String {
    val threshold = threshold ?: return stringResource(R.string.today_plain)
    return stringResource(R.string.of_threshold, threshold.value) + ", " +
        statusOf(LocalResources.current, count, threshold)
}

@Composable
fun Dashboard(
    trackers: List<TrackerToday>?,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    onCreate: () -> Unit,
    onOpen: (Long) -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onColours: () -> Unit,
) {
    when {
        // Still loading: showing the empty state now would flash it on every start.
        trackers == null -> Unit
        trackers.isEmpty() ->
            Invitation(
                stringResource(R.string.empty_body),
                stringResource(R.string.create_tracker),
                onCreate,
            )

        else -> {
            // Both are kept above the choice between beside and below, so rotating keeps the place in the list.
            val list = rememberLazyListState()
            // The card takes room from the list, which could hide the row just selected. Only a new selection scrolls, or the
            // remembered one at the start: coming back to this screen keeps its place.
            var shown by rememberSaveable { mutableStateOf<Long?>(null) }
            LaunchedEffect(selected) {
                if (selected == shown) return@LaunchedEffect
                shown = selected
                val index = trackers.indexOfFirst { it.id == selected }
                if (index < 0) return@LaunchedEffect
                // The list has its new height only after the next layout.
                repeat(2) { withFrameNanos {} }
                val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                val end = list.layoutInfo.viewportEndOffset - list.layoutInfo.afterContentPadding
                if (row == null || row.offset < 0 || row.offset + row.size > end) list.animateScrollToItem(index)
            }
            BoxWithConstraints(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                val card = trackers.firstOrNull { it.id == selected }
                // In landscape a card at the bottom would leave no room for the list.
                val beside = maxWidth >= 600.dp && maxHeight < 560.dp
                val height = maxHeight
                val rows: @Composable (Modifier) -> Unit = { modifier ->
                    Trackers(
                        trackers,
                        selected,
                        onSelect,
                        onCreate,
                        onAdd,
                        onRemove,
                        onColours,
                        list,
                        card == null || beside,
                        modifier,
                    )
                }
                if (beside) {
                    Row(Modifier.fillMaxSize()) {
                        rows(Modifier.weight(1f))
                        card?.let {
                            TrackerCard(
                                it,
                                height,
                                onSelect,
                                onOpen,
                                onAdd,
                                onRemove,
                                Modifier.weight(1f).fillMaxHeight(),
                                beside = true,
                            )
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        rows(Modifier.weight(1f))
                        card?.let {
                            TrackerCard(
                                it,
                                height,
                                onSelect,
                                onOpen,
                                onAdd,
                                onRemove,
                                Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** What a screen without any tracker shows. */
@Composable
internal fun Invitation(
    body: String,
    action: String,
    onAction: () -> Unit,
) = Column(
    // At the bottom while it fits, and scrollable when large text or landscape make it taller.
    Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .verticalScroll(rememberScrollState(), reverseScrolling = true)
        .padding(horizontal = 24.dp, vertical = 32.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
) {
    Text(
        stringResource(R.string.empty_title),
        Modifier.semantics { heading() },
        fontSize = 44.sp,
        lineHeight = 48.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.02).em,
    )
    Text(body, color = LocalShades.current.muted, fontSize = 19.sp, lineHeight = 27.sp)
    MainButton(action, onAction, Modifier.padding(top = 16.dp).heightIn(min = 112.dp))
}

@Composable
private fun Trackers(
    trackers: List<TrackerToday>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    onCreate: () -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onColours: () -> Unit,
    list: LazyListState,
    reachesBottom: Boolean,
    modifier: Modifier,
) {
    Column(modifier.statusBarsPadding()) {
        // Large text moves the actions to a line of their own.
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 24.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.today),
                Modifier.semantics { heading() },
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(Icons.colours, stringResource(R.string.colours), onColours, Modifier.size(48.dp))
                TextAction(stringResource(R.string.new_tracker), onCreate)
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(trackers, key = { _, it -> it.id }) { i, tracker ->
                val last = reachesBottom && i == trackers.lastIndex
                TrackerRow(
                    tracker,
                    tracker.id == selected,
                    onSelect,
                    onAdd,
                    onRemove,
                    if (last) Modifier.navigationBarsPadding() else Modifier,
                )
            }
        }
    }
}

@Composable
private fun TrackerRow(
    tracker: TrackerToday,
    selected: Boolean,
    onSelect: (Long?) -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    modifier: Modifier,
) {
    val shades = LocalShades.current
    val colors = shades.of(tracker.count, tracker.threshold)
    val part by animateFloatAsState(tracker.part)
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(shades.card)
            .drawBehind {
                val width = size.width * part
                val left =
                    if (layoutDirection ==
                        LayoutDirection.Rtl
                    ) {
                        size.width - width
                    } else {
                        0f
                    }
                drawRect(colors.gauge, Offset(left, 0f), Size(width, size.height))
            }.then(if (selected) Modifier.border(2.5.dp, shades.ink, shape) else Modifier)
            .heightIn(min = 84.dp)
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier
                .weight(1f)
                .selectable(selected, role = Role.Button) { onSelect(if (selected) null else tracker.id) }
                .heightIn(min = 84.dp)
                .padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TrackerSummary(tracker.count, tracker.title, tracker.line(), colors)
        }
        IconButton(
            Icons.minus,
            stringResource(R.string.remove_one, tracker.title),
            { onRemove(tracker.id) },
            Modifier.size(48.dp, 64.dp),
            enabled = tracker.count > 0,
            iconSize = 22.dp,
        )
        IconButton(
            Icons.plus,
            stringResource(R.string.add_one, tracker.title),
            { onAdd(tracker.id) },
            Modifier.size(64.dp),
            iconSize = 26.dp,
            container = shades.ink,
            tint = shades.card,
        )
    }
}

/** The selected tracker, large. Every part has a fixed height, so the buttons never move as the count changes. */
@Composable
private fun TrackerCard(
    tracker: TrackerToday,
    screenHeight: Dp,
    onSelect: (Long?) -> Unit,
    onOpen: (Long) -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    modifier: Modifier,
    beside: Boolean = false,
) {
    val colors = LocalShades.current.of(tracker.count, tracker.threshold)
    val large = screenHeight >= 760.dp
    // In a short window, such as a split screen, the list needs the room more: its rows show the number too.
    val slim = !beside && screenHeight < 480.dp
    val numberHeight = if (large) 148.dp else 84.dp
    val buttonHeight =
        if (large) {
            112.dp
        } else if (slim) {
            56.dp
        } else {
            72.dp
        }
    val part by animateFloatAsState(tracker.part)
    CompositionLocalProvider(LocalContentColor provides colors.on) {
        Column(
            modifier
                .clip(
                    if (beside) {
                        RoundedCornerShape(topStart = 40.dp, bottomStart = 40.dp)
                    } else {
                        RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)
                    },
                ).background(colors.fill)
                .then(if (beside) Modifier.statusBarsPadding() else Modifier)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 12.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (large) 16.dp else 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val history = stringResource(R.string.show_history, tracker.title)
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) { onOpen(tracker.id) }
                        .semantics { contentDescription = history }
                        .heightIn(min = 52.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tracker.title,
                        Modifier.weight(1f, fill = false),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.open, null, Modifier.size(20.dp))
                }
                IconButton(
                    Icons.down,
                    stringResource(R.string.close_card),
                    { onSelect(null) },
                    Modifier.size(52.dp),
                )
            }
            if (!slim) Progress(tracker, numberHeight, colors.on, part)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconButton(
                    Icons.minus,
                    stringResource(R.string.remove_one, tracker.title),
                    { onRemove(tracker.id) },
                    Modifier.width(88.dp).height(buttonHeight),
                    enabled = tracker.count > 0,
                    iconSize = 28.dp,
                    shape = RoundedCornerShape(28.dp),
                    outline = true,
                )
                IconButton(
                    Icons.plus,
                    stringResource(R.string.add_one, tracker.title),
                    { onAdd(tracker.id) },
                    Modifier.weight(1f).height(buttonHeight),
                    iconSize = 48.dp,
                    shape = RoundedCornerShape(28.dp),
                    container = colors.on,
                    tint = colors.fill,
                )
            }
        }
    }
}

/** The count, its threshold and status, and a bar of how much is used. */
@Composable
private fun Progress(
    tracker: TrackerToday,
    height: Dp,
    on: Color,
    part: Float,
) {
    BoxWithConstraints {
        val half = maxWidth / 2
        Row(
            Modifier.fillMaxWidth().height(height),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Number(tracker.count, height, Modifier.weight(1f, fill = false))
            tracker.threshold?.let { threshold ->
                Column(Modifier.widthIn(max = half)) {
                    FitText(stringResource(R.string.of_threshold, threshold.value), 22.sp)
                    FitText(
                        statusOf(LocalResources.current, tracker.count, threshold).orEmpty(),
                        22.sp,
                        weight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
    if (tracker.threshold == null) {
        Spacer(Modifier.height(10.dp))
    } else {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(on.copy(alpha = 0.25f)),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(part).background(on, RoundedCornerShape(10.dp)))
        }
    }
}

// Digits as high as [height]. Only the empty space above and below them is taller than that, and it may stick out.
@Composable
internal fun Number(
    count: Int,
    height: Dp,
    modifier: Modifier = Modifier,
) = FitText(
    "$count",
    with(LocalDensity.current) { (height * 1.3f).toSp() },
    modifier.height(height).wrapContentHeight(unbounded = true),
    weight = FontWeight.SemiBold,
    style = countStyle.copy(letterSpacing = (-0.04).em, platformStyle = PlatformTextStyle(includeFontPadding = false)),
)
