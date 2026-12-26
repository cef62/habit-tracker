package app.habittracker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.Dashboard
import app.habittracker.ui.HabitTheme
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
    private fun buttonsStayWhileTheCountGrows(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        var count by mutableIntStateOf(9)
        var limit by mutableIntStateOf(10)
        compose.setContent {
            Shown(listOf(TrackerToday(1, "Water", Threshold(limit, Direction.LIMIT), count)))
        }
        for (threshold in listOf(10, 9999)) {
            limit = threshold
            for ((before, after) in listOf(9 to 10, 99 to 100, 999 to 1000)) {
                count = before
                compose.waitForIdle()
                val tops = top("Add one to Water") to top("Remove one from Water")
                count = after
                compose.waitForIdle()
                assertEquals("$before to $after", tops, top("Add one to Water") to top("Remove one from Water"))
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
