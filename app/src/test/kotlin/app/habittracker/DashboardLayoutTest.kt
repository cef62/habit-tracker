package app.habittracker

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.Dashboard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Real text measuring on a narrow phone: the default graphics give every character one pixel.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class DashboardLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theStatusOfALargeCountIsNotClipped() {
        compose.setContent {
            Dashboard(listOf(TrackerToday(1, "Cigarettes", Threshold(1, Direction.LIMIT), 9999)), {}, {}, {}, {})
        }
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("+9998 over", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        // Every character is on the one line.
        assertEquals("+9998 over".length, layouts.single().getLineEnd(0, visibleEnd = true))
    }
}
