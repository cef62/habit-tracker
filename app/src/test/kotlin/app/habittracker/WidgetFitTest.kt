package app.habittracker

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.widget.sizedViews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real views of the widget, measured with real text at the smallest and usual sizes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "xhdpi")
class WidgetFitTest {
    private val app = RuntimeEnvironment.getApplication()

    private fun render(
        width: Float,
        height: Float,
        tracker: TrackerToday,
    ): View {
        val widget = HostedWidget(app, width, height)
        widget.update(sizedViews(app, 1, tracker))
        return widget.view
    }

    private fun View.shown(): Boolean = visibility == View.VISIBLE && (parent as? View)?.shown() != false

    // Visible in full: one line, every digit, inside every view that holds it.
    private fun assertWhole(
        text: TextView,
        case: String,
    ) {
        val layout = text.layout
        assertEquals(case, 1, layout.lineCount)
        assertEquals(case, 0, layout.getEllipsisCount(0))
        assertTrue("$case: too narrow", layout.getLineWidth(0) <= text.width - text.paddingLeft - text.paddingRight)
        assertTrue(
            "$case: too low",
            layout.height <= text.height,
        )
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
        val sizes = listOf(110f to 50f, 160f to 50f, 220f to 68f, 110f to 120f, 110f to 144f, 180f to 274f)
        for (scale in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            for ((width, height) in sizes) {
                for (count in listOf(7, 9999)) {
                    val tracker = TrackerToday(1, "Cigarettes", Threshold(4, Direction.LIMIT), count)
                    val text = render(width, height, tracker).findViewById<TextView>(R.id.count)
                    assertEquals("$count", text.text.toString())
                    assertWhole(text, "$count at $width x $height, font $scale")
                    // Readable: never smaller than the labels around it.
                    val density = text.resources.displayMetrics.density
                    assertTrue("$count at $width x $height: ${text.textSize}", text.textSize >= 12 * density)
                }
            }
        }
    }

    @Test
    fun theThresholdStaysWhileTheCountFits() {
        val sizes = listOf(110f to 120f, 110f to 144f, 180f to 180f, 110f to 68f, 160f to 68f, 220f to 68f, 220f to 50f)
        for (scale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            for ((width, height) in sizes) {
                // Beside the count only a short one leaves room for it.
                for (count in if (height < 68f) listOf(7) else listOf(7, 9999)) {
                    val case = "$count at $width x $height, font $scale"
                    val root = render(width, height, TrackerToday(1, "Water", Threshold(4, Direction.LIMIT), count))
                    val text =
                        checkNotNull(
                            allViews(root).filterIsInstance<TextView>().singleOrNull {
                                it.shown() && it.text.startsWith("of 4")
                            },
                        ) { "$case: no threshold" }
                    val layout = text.layout
                    assertTrue("$case: cut short", (0 until layout.lineCount).all { layout.getEllipsisCount(it) == 0 })
                    assertEquals("$case: lost text", text.text.length, layout.getLineEnd(layout.lineCount - 1))
                    assertTrue(
                        "$case: too low",
                        layout.height <= text.height,
                    )
                    assertWhole(root.findViewById(R.id.count), case)
                }
            }
        }
    }

    @Test
    fun aNarrowWidgetBelowTheTallLayoutKeepsItsTitle() {
        for (scale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            val tracker = TrackerToday(1, "Water", Threshold(4, Direction.LIMIT), 9999)
            val shown =
                allViews(render(110f, 120f, tracker))
                    .filterIsInstance<TextView>()
                    .filter { it.shown() }
                    .map { it.text.toString() }
            assertTrue("font $scale: $shown", "Water" in shown && "of 4 +9995 over" in shown)
        }
    }

    @Test
    fun theTallCountIsCentredOverTheWholeWidget() {
        for (width in listOf(110f, 220f)) {
            val root = render(width, 180f, TrackerToday(1, "Water", null, 3))
            val count = root.findViewById<TextView>(R.id.count)
            val left = generateSequence<View>(count) { it.parent as? View }.takeWhile { it !== root }.sumOf { it.left }
            assertEquals("$width", root.width / 2f, left + count.width / 2f, 1f)
        }
    }

    @Test
    fun everyZoneIsAFingerWideAndHigh() {
        val density = app.resources.displayMetrics.density
        val sizes =
            listOf(110f to 50f, 160f to 50f, 110f to 120f, 110f to 143f, 110f to 144f, 180f to 144f, 180f to 274f)
        for ((width, height) in sizes) {
            val zones =
                allViews(render(width, height, TrackerToday(1, "Water", null, 3)))
                    .filter { it.contentDescription != null && it.shown() }
            // A narrow widget has no open zone until the title gets a row of its own.
            assertEquals("$width x $height", if (width < 160f && height < 144f) 2 else 3, zones.size)
            zones.forEach {
                val case = "${it.contentDescription} at $width x $height"
                assertTrue("$case: narrow", it.width >= 48 * density)
                assertTrue("$case: low", it.height >= 48 * density)
            }
        }
    }
}
