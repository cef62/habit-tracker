package app.habittracker

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.widget.sizedViews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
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

    // The sizes of the design, and both sides of every breakpoint.
    private val sizes =
        listOf(
            110f to 50f,
            150f to 56f,
            179f to 95f,
            180f to 50f,
            200f to 95f,
            230f to 56f,
            110f to 96f,
            150f to 105f,
            199f to 96f,
            200f to 96f,
            230f to 105f,
            110f to 143f,
            110f to 144f,
            150f to 225f,
            300f to 300f,
        )

    // The chosen palette is saved in preferences, which can outlive a test.
    @Before
    fun defaultLook() {
        app
            .getSharedPreferences("look", 0)
            .edit()
            .clear()
            .commit()
    }

    private fun render(
        width: Float,
        height: Float,
        tracker: TrackerToday,
    ): View {
        val widget = HostedWidget(app, width, height)
        widget.update(sizedViews(app, 1, tracker))
        return widget.view
    }

    private fun limit(count: Int) = TrackerToday(1, "Cigarettes", Threshold(4, Direction.LIMIT), count)

    private fun View.shown(): Boolean = visibility == View.VISIBLE && (parent as? View)?.shown() != false

    // The text fits its own box, and the box fits every view that holds it.
    private fun assertInside(
        text: TextView,
        case: String,
    ) {
        assertTrue("$case: too low", text.layout.height <= text.height - text.paddingTop - text.paddingBottom)
        var child: View = text
        while (child.parent is ViewGroup && (child.parent as View).width > 0) {
            val parent = child.parent as ViewGroup
            assertTrue("$case: cut by ${parent.javaClass.simpleName}", child.left >= 0 && child.top >= 0)
            assertTrue("$case: cut at the right", child.right <= parent.width)
            assertTrue("$case: cut at the bottom", child.bottom <= parent.height)
            child = parent
        }
    }

    // Visible in full: one line with every character.
    private fun assertWhole(
        text: TextView,
        case: String,
    ) {
        val layout = text.layout
        assertEquals("$case: lines", 1, layout.lineCount)
        assertEquals("$case: cut short", 0, layout.getEllipsisCount(0))
        assertEquals("$case: lost text", text.text.length, layout.getLineEnd(0))
        assertTrue(
            "$case: too narrow",
            layout.getLineWidth(0) <= text.width - text.paddingLeft - text.paddingRight,
        )
        assertInside(text, case)
    }

    // Every size at both text sizes: the count and the state are never cut, and nothing is clipped.
    @Test
    fun nothingIsClipped() {
        for (scale in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            for ((width, height) in sizes) {
                for (count in listOf(0, 7, 9999)) {
                    val case = "$count at $width x $height, font $scale"
                    val root = render(width, height, limit(count))
                    val number = root.findViewById<TextView>(R.id.count)
                    assertEquals("$count", number.text.toString())
                    // Readable: never smaller than the labels around it.
                    val density = number.resources.displayMetrics.density
                    assertTrue("$case: ${number.textSize}", number.textSize >= 12 * density)
                    val texts = allViews(root).filterIsInstance<TextView>().filter { it.shown() }
                    texts.forEach {
                        // A long title may end in dots.
                        if (it.id ==
                            R.id.title
                        ) {
                            assertInside(it, "$case: title")
                        } else {
                            assertWhole(it, "$case: ${it.text}")
                        }
                    }
                }
            }
        }
    }

    // Colour is never the only signal: every size says where the count stands.
    @Test
    fun everySizeKeepsTheStateInWords() {
        for ((width, height) in sizes) {
            val shown =
                allViews(render(width, height, limit(9999)))
                    .filterIsInstance<TextView>()
                    .filter { it.shown() }
                    .map { it.text.toString() }
            assertTrue("$width x $height: $shown", "+9995 over" in shown)
            // The threshold itself has room beside the tall and the wide middle minus.
            if (height >= 144f || (height >= 96f && width >= 200f)) assertTrue("$width x $height", "of 4" in shown)
        }
    }

    @Test
    fun aNarrowWidgetBelowTheTallLayoutKeepsItsTitle() {
        for (scale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            val title = render(110f, 120f, limit(9999)).findViewById<TextView>(R.id.title)
            assertTrue("font $scale", title.shown() && title.width > 0)
            assertInside(title, "font $scale")
        }
    }

    // One row of a large phone: the number is the point of the widget.
    @Test
    fun theCountIsLargeInOneRow() {
        for ((width, least) in listOf(180f to 30f, 280f to 50f)) {
            val number = render(width, 105f, limit(8)).findViewById<TextView>(R.id.count)
            val density = number.resources.displayMetrics.density
            assertTrue("$width: ${number.textSize / density}", number.textSize >= least * density)
        }
    }

    @Test
    fun controlsDoNotMoveWithTheCount() {
        for ((width, height) in sizes) {
            fun places(count: Int): List<List<Int>> {
                val root = render(width, height, limit(count))
                return allViews(root)
                    .filter { it is ImageView && it.shown() || it.contentDescription != null && it.shown() }
                    .map { view ->
                        val at = generateSequence(view) { it.parent as? View }.takeWhile { it !== root }.toList()
                        listOf(at.sumOf { it.left }, at.sumOf { it.top }, view.width, view.height)
                    }
            }
            val first = places(0)
            for (count in listOf(7, 9999)) assertEquals("$width x $height, $count", first, places(count))
        }
    }

    @Test
    fun everyZoneIsAFingerWideAndHigh() {
        val density = app.resources.displayMetrics.density
        for ((width, height) in sizes) {
            val zones =
                allViews(render(width, height, limit(3)))
                    .filter { it.contentDescription != null && it.shown() }
            // A low and narrow widget has no open zone.
            assertEquals("$width x $height", if (width < 180f && height < 96f) 2 else 3, zones.size)
            zones.forEach {
                val case = "${it.contentDescription} at $width x $height"
                assertTrue("$case: narrow", it.width >= 48 * density)
                assertTrue("$case: low", it.height >= 48 * density)
            }
        }
    }
}
