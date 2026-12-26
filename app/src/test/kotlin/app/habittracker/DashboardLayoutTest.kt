package app.habittracker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.Dashboard
import app.habittracker.ui.HabitTheme
import app.habittracker.ui.TrackerForm
import app.habittracker.ui.statusOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Real text measuring on a narrow phone: the default graphics give every character one pixel.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class DashboardLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Composable
    private fun Shown(
        trackers: List<TrackerToday>,
        selected: Long? = null,
        onCreate: () -> Unit = {},
    ) = HabitTheme(DEFAULT_PALETTE) { Dashboard(trackers, selected, {}, onCreate, {}, {}, {}, {}) }

    private fun status(
        count: Int,
        limit: Int,
    ) = statusOf(RuntimeEnvironment.getApplication().resources, count, Threshold(limit, Direction.LIMIT))

    private fun top(description: String) =
        compose
            .onNodeWithContentDescription(description)
            .fetchSemanticsNode()
            .boundsInRoot.top

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    // Plus and minus stay put between two taps, and the count never squeezes the threshold.
    private fun buttonsStayWhileTheCountGrows(
        fontScale: Float,
        title: String = "Water",
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        var count by mutableIntStateOf(9)
        var limit by mutableIntStateOf(10)
        compose.setContent {
            Shown(listOf(TrackerToday(1, title, Threshold(limit, Direction.LIMIT), count)))
        }
        for (threshold in listOf(10, 9999)) {
            limit = threshold
            for ((before, after) in listOf(9 to 10, 99 to 100, 999 to 1000)) {
                count = before
                compose.waitForIdle()
                val tops = top("Add one to $title") to top("Remove one from $title")
                count = after
                compose.waitForIdle()
                assertEquals("$before to $after", tops, top("Add one to $title") to top("Remove one from $title"))
                for (text in listOf("$after", "of $threshold, ${status(after, threshold)}")) {
                    val layout = layoutOf(text)
                    assertEquals("$text, font $fontScale", 1, layout.lineCount)
                    assertEquals("$text, font $fontScale", text.length, layout.getLineEnd(0, visibleEnd = true))
                    assertTrue("$text, font $fontScale: clipped", layout.getLineRight(0) <= layout.size.width + 1)
                }
            }
        }
    }

    @Test
    fun theButtonsStayAtNormalText() = buttonsStayWhileTheCountGrows(1f)

    @Test
    fun theButtonsStayAtDoubleText() = buttonsStayWhileTheCountGrows(2f)

    // Two title lines make the row higher than its minimum, so nothing hides a change of the status line's height.
    @Test
    fun theButtonsStayUnderALongTitle() = buttonsStayWhileTheCountGrows(2f, "Glasses of water")

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun noWordIsCutOrBrokenOnASmallPhone() {
        var scale by mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                // A new text size restarts the activity, so nothing is carried over from the one before.
                key(scale) { Shown(listOf(TrackerToday(1, "Cigarettes", Threshold(10, Direction.LIMIT), 13))) }
            }
        }
        for (size in listOf(1f, 2f)) {
            scale = size
            compose.waitForIdle()
            val status = "of 10, +3 over"
            assertEquals("font $size", status.length, layoutOf(status).getLineEnd(0, visibleEnd = true))
            assertEquals("font $size", 1, layoutOf("Cigarettes").lineCount)
        }
        scale = 1f
        compose.waitForIdle()
        assertEquals(10, layoutOf("Cigarettes").getLineEnd(0, visibleEnd = true))
    }

    private fun assertEveryTextHasTheAppsFont(atLeast: Int) {
        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), true)
        val fonts =
            texts.fetchSemanticsNodes().map { node ->
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
                layouts.single().layoutInput.let { it.text.text to it.style.fontFamily }
            }
        assertTrue("$fonts", fonts.size >= atLeast && fonts.all { (_, font) -> font is FontListFontFamily })
    }

    // A text style made from scratch would silently fall back to the phone's font.
    @Test
    fun everyTextOfTheDashboardHasTheAppsFont() {
        compose.setContent {
            Shown(listOf(TrackerToday(1, "Water", Threshold(10, Direction.LIMIT), 9)), selected = 1)
        }
        assertEveryTextHasTheAppsFont(atLeast = 8)
    }

    @Test
    fun everyTextOfTheFormHasTheAppsFont() {
        val tracker = TrackerToday(1, "Water", Threshold(10, Direction.LIMIT), 9)
        compose.setContent { HabitTheme(DEFAULT_PALETTE) { TrackerForm(tracker, {}, { _, _ -> }, {}) } }
        assertEveryTextHasTheAppsFont(atLeast = 8)
    }

    // One file holds every weight, so a lost setting would draw them all alike.
    @Test
    fun theFontsWeightsDiffer() {
        val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)
        compose.setContent {
            HabitTheme(DEFAULT_PALETTE) {
                Column { weights.forEach { Text("Cigarettes ${it.weight}00", fontSize = 40.sp, fontWeight = it) } }
            }
        }
        val widths = weights.map { layoutOf("Cigarettes ${it.weight}00").getBoundingBox(9).right }
        assertEquals("$widths", 3, widths.toSet().size)
    }

    private val many = (1..20L).map { TrackerToday(it, "Tracker $it", null, 1) }

    @Test
    fun rotatingKeepsThePlaceInTheList() {
        val restoration = StateRestorationTester(compose)
        var wide = false
        restoration.setContent {
            Box(if (wide) Modifier.requiredSize(700.dp, 320.dp) else Modifier.fillMaxSize()) { Shown(many) }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(12)
        compose.onNodeWithText("Tracker 13").assertExists()
        wide = true
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Tracker 13").assertExists()
        compose.onNodeWithText("Tracker 1").assertDoesNotExist()
    }

    // Half a screen, both ways round.
    @Test
    fun aSplitScreenLeavesRoomForTheListAndTheCard() {
        var size by mutableStateOf(DpSize(360.dp, 370.dp))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                Box(Modifier.requiredSize(size)) { Shown(many, selected = 1) }
            }
        }
        for (next in listOf(DpSize(360.dp, 370.dp), DpSize(370.dp, 360.dp))) {
            size = next
            compose.waitForIdle()
            val plus = compose.onAllNodesWithContentDescription("Add one to Tracker 1").fetchSemanticsNodes()
            assertEquals("$next", 2, plus.size)
            plus.forEach {
                assertTrue(
                    "$next: ${it.boundsInRoot}",
                    it.boundsInRoot.width >= 48 && it.boundsInRoot.height >= 48,
                )
            }
        }
    }

    // A deleted tracker stays the selected one, without a card that would keep the list above the navigation bar.
    @Test
    fun theLastRowClearsTheNavigationBarWithoutACard() {
        var selected by mutableStateOf<Long?>(null)
        compose.setContent {
            val view = LocalView.current
            LaunchedEffect(Unit) {
                val bar = WindowInsetsCompat.Type.navigationBars()
                val insets = WindowInsetsCompat.Builder().setInsets(bar, Insets.of(0, 0, 0, 96)).build()
                ViewCompat.dispatchApplyWindowInsets(view, insets)
            }
            Shown(many, selected)
        }

        fun end(): Float {
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
            compose.waitForIdle()
            return compose
                .onNodeWithContentDescription(
                    "Add one to Tracker 20",
                ).fetchSemanticsNode()
                .boundsInRoot.bottom
        }
        val before = end()
        assertTrue(
            "$before",
            before <= compose
                .onRoot()
                .fetchSemanticsNode()
                .boundsInRoot.bottom - 96,
        )
        selected = 99
        assertEquals(before, end())
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp-land-xhdpi")
    fun theFirstTrackerCanBeCreatedInLandscapeWithDoubleText() {
        RuntimeEnvironment.setFontScale(2f)
        var created = false
        compose.setContent { Shown(emptyList(), onCreate = { created = true }) }
        compose
            .onNodeWithText("Create tracker")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(created)
    }

    @Test
    fun theStatusOfALargeCountIsNotClipped() {
        compose.setContent {
            Shown(listOf(TrackerToday(1, "Cigarettes", Threshold(1, Direction.LIMIT), 9999)))
        }
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("of 1, +9998 over", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        // Every character is on the one line.
        assertEquals("of 1, +9998 over".length, layouts.single().getLineEnd(0, visibleEnd = true))
    }

    // The large card: its buttons stay too, and it leaves room to see and reach the list.
    @Test
    fun theCardsButtonsStayAtAnyTextSize() {
        var scale by mutableFloatStateOf(1f)
        var count by mutableIntStateOf(9)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                Shown(listOf(TrackerToday(1, "Water", Threshold(10, Direction.LIMIT), count)), selected = 1)
            }
        }

        fun buttons() =
            listOf("Add one to Water", "Remove one from Water").flatMap { label ->
                compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().map { it.boundsInRoot }
            }
        for (size in listOf(1f, 2f)) {
            scale = size
            count = 9
            compose.waitForIdle()
            val before = buttons()
            assertEquals(4, before.size)
            for (next in listOf(10, 11, 100, 9999)) {
                count = next
                compose.waitForIdle()
                assertEquals("$next, font $size", before, buttons())
            }
            compose.onNodeWithContentDescription("Close the card").assertIsDisplayed()
            assertTrue(
                "The list has no room, font $size",
                before.minOf { it.top } > 0 && before.minOf { it.height } >= 96,
            )
        }
    }
}
