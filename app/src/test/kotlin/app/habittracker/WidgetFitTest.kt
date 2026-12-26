package app.habittracker

import android.content.Intent
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.widget.WidgetContent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real views of the widget, measured with real text at the smallest and usual sizes. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "xhdpi")
class WidgetFitTest {
    private val app = RuntimeEnvironment.getApplication()

    private fun render(
        size: DpSize,
        tracker: TrackerToday,
    ): View {
        val frame =
            runBlocking {
                GlanceRemoteViews().compose(app, size) { WidgetContent(tracker, Intent(), Intent()) }.remoteViews
            }
        val density = app.resources.displayMetrics.density
        val width = (size.width.value * density).toInt()
        val height = (size.height.value * density).toInt()
        val root = frame.apply(app, FrameLayout(app))
        root.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, width, height)
        return root
    }

    private fun views(view: View): List<View> {
        val children = (view as? ViewGroup)?.let { group -> (0 until group.childCount).map { group.getChildAt(it) } }
        return listOf(view) + children.orEmpty().flatMap { views(it) }
    }

    // Visible in full: one line, every digit, inside every view that holds it.
    private fun assertWhole(
        text: TextView,
        case: String,
    ) {
        val layout = text.layout
        assertEquals(case, 1, layout.lineCount)
        assertEquals(case, 0, layout.getEllipsisCount(0))
        assertTrue("$case: too narrow", layout.getLineWidth(0) <= text.width - text.paddingLeft - text.paddingRight)
        assertTrue("$case: too low", layout.height <= text.height)
        var child: View = text
        while (child.parent is ViewGroup && (child.parent as View).width > 0) {
            val parent = child.parent as ViewGroup
            assertTrue("$case: cut by ${parent.javaClass.simpleName}", child.left >= 0 && child.top >= 0)
            assertTrue("$case: cut at the right", child.right <= parent.width)
            assertTrue("$case: cut at the bottom", child.bottom <= parent.height)
            child = parent
        }
    }

    @Test
    fun theCountIsNeverClipped() {
        val sizes =
            listOf(
                DpSize(110.dp, 50.dp),
                DpSize(160.dp, 50.dp),
                DpSize(220.dp, 68.dp),
                DpSize(110.dp, 120.dp),
                DpSize(180.dp, 274.dp),
            )
        for (scale in listOf(1f, 1.3f)) {
            RuntimeEnvironment.setFontScale(scale)
            for (size in sizes) {
                for (count in listOf(7, 9999)) {
                    val root = render(size, TrackerToday(1, "Cigarettes", Threshold(4, Direction.LIMIT), count))
                    val text = views(root).filterIsInstance<TextView>().single { it.text.toString() == "$count" }
                    assertWhole(text, "$count at $size, font $scale")
                }
            }
        }
    }

    @Test
    fun everyZoneIsAFingerWide() {
        val density = app.resources.displayMetrics.density
        for (size in listOf(DpSize(110.dp, 50.dp), DpSize(160.dp, 50.dp), DpSize(180.dp, 274.dp))) {
            val zones =
                views(render(size, TrackerToday(1, "Water", null, 3))).filter { it.contentDescription != null }
            assertEquals("$size", if (size.width < 160.dp) 2 else 3, zones.size)
            zones.forEach { assertTrue("${it.contentDescription} at $size", it.width >= 48 * density) }
        }
    }
}
