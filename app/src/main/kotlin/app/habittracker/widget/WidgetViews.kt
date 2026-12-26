package app.habittracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.habittracker.HabitApp
import app.habittracker.MainActivity
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.domain.goalReached
import app.habittracker.ui.Palette
import app.habittracker.ui.StateColors
import app.habittracker.ui.shades
import app.habittracker.ui.statusOf

// From this height the title, the count and the minus get a finger-high row each: three times 48.
private const val TALL = 144f

// From this height one row has space for two finger-high zones, one above the other.
private const val MIDDLE = 96f

// From this width a middle-high widget gives add its whole right side.
private const val WIDE = 200f

// A low widget this wide has room for three zones side by side.
private const val THREE_ZONES = 180f

/** The sizes a widget can be drawn for: the widths and heights at which the layout changes. */
internal val SIZES =
    listOf(110f, THREE_ZONES, WIDE).flatMap { width -> listOf(50f, MIDDLE, TALL).map { SizeF(width, it) } }

/** Every frame of one widget: the host or the launcher's options pick the size. */
internal fun sizedViews(
    context: Context,
    appWidgetId: Int,
    tracker: TrackerToday?,
): RemoteViews {
    // Once per draw: deriving a palette is not free, and every size uses the same colours.
    val palette =
        (context.applicationContext as HabitApp)
            .settings.look.value.widgetPalette

    fun state(dark: Boolean) = palette.shades(dark).of(tracker?.count ?: 0, tracker?.threshold)
    val day = state(dark = false)
    val night = state(dark = true)

    fun at(size: SizeF) = widgetViews(context, appWidgetId, tracker, size, day, night)
    // From Android 12 the host picks the frame that fits, and resizing needs no redraw.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return RemoteViews(SIZES.associateWith { at(it) })
    val (portrait, landscape) = optionSizes(context, appWidgetId)
    return RemoteViews(at(landscape), at(portrait))
}

// Before Android 12 the launcher says how small and large the widget is in each orientation.
private fun optionSizes(
    context: Context,
    appWidgetId: Int,
): Pair<SizeF, SizeF> {
    val manager = AppWidgetManager.getInstance(context)
    val options = manager.getAppWidgetOptions(appWidgetId)
    val info = manager.getAppWidgetInfo(appWidgetId)
    val density = context.resources.displayMetrics.density

    fun dp(
        option: String,
        fallback: Int?,
    ) = options.getInt(option).takeIf { it > 0 }?.toFloat() ?: ((fallback ?: 0) / density)
    return SizeF(
        dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, info?.minWidth),
        dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, info?.minHeight),
    ) to
        SizeF(
            dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, info?.minWidth),
            dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, info?.minHeight),
        )
}

/** A widget of [width] by [height] dp in [palette], for the app to show. It belongs to no placed widget. */
internal fun previewViews(
    context: Context,
    tracker: TrackerToday,
    palette: Palette,
    width: Float,
    height: Float,
): RemoteViews {
    fun state(dark: Boolean) = palette.shades(dark).of(tracker.count, tracker.threshold)
    return widgetViews(context, 0, tracker, SizeF(width, height), state(dark = false), state(dark = true))
}

/** One frame of one widget at one size. A null tracker asks to choose one. */
private fun widgetViews(
    context: Context,
    appWidgetId: Int,
    tracker: TrackerToday?,
    size: SizeF,
    day: StateColors,
    night: StateColors,
): RemoteViews {
    val layout =
        when {
            tracker == null -> R.layout.widget_choose
            size.height >= TALL -> R.layout.widget_tall
            size.height >= MIDDLE && size.width >= WIDE -> R.layout.widget_wide
            size.height >= MIDDLE -> R.layout.widget_narrow
            size.width >= THREE_ZONES -> R.layout.widget_low
            else -> R.layout.widget_small
        }
    val views = RemoteViews(context.packageName, layout)

    // An id that a layout does not have is ignored, so every layout is filled the same way.
    fun paint(
        id: Int,
        method: String,
        of: (StateColors) -> Color,
    ) = views.colour(context, id, method, of(day).toArgb(), of(night).toArgb())

    fun text(
        id: Int,
        text: String,
    ) {
        views.setTextViewText(id, text)
        paint(id, "setTextColor") { it.on }
    }

    paint(R.id.shape, "setColorFilter") { it.base }

    if (tracker == null) {
        val choose = context.getString(R.string.choose_tracker)
        text(R.id.choose, choose)
        views.setContentDescription(R.id.choose, choose)
        views.setOnClickPendingIntent(R.id.choose, activity(context, configureIntent(context, appWidgetId)))
        return views
    }

    val count = tracker.count
    val threshold = tracker.threshold
    val level = threshold?.let { (count * 10_000L / it.value).coerceAtMost(10_000L).toInt() } ?: 0
    paint(R.id.fill, "setColorFilter") { it.fill }
    views.setInt(R.id.fill, "setImageLevel", level)
    listOf(R.id.minus, R.id.plus, R.id.chevron).forEach { paint(it, "setColorFilter") { colors -> colors.on } }
    // A translucent colour filter would not dim it.
    views.setInt(R.id.minus, "setImageAlpha", if (count > 0) 255 else 115)

    val of = threshold?.let { context.getString(R.string.of_threshold, it.value) }
    val status = statusOf(context.resources, count, threshold)
    val tick = layout == R.layout.widget_tall && threshold?.let { goalReached(count, it) } == true
    text(R.id.count, "$count")
    text(R.id.title, tracker.title)
    text(R.id.of, of.orEmpty())
    views.setViewVisibility(R.id.of, if (of == null) View.GONE else View.VISIBLE)
    val shown = status ?: context.getString(R.string.today_plain)
    text(R.id.status, if (tick) "✓ $shown" else shown)

    views.setContentDescription(
        R.id.add,
        listOfNotNull(context.getString(R.string.add_one, tracker.title), "$count", of, status).joinToString(" "),
    )
    views.setContentDescription(
        R.id.minus,
        context.getString(if (count > 0) R.string.remove_one else R.string.nothing_to_remove, tracker.title),
    )
    views.setContentDescription(R.id.open, context.getString(R.string.open_tracker, tracker.title))

    val add = TapReceiver.intent(context, TapReceiver.ADD, tracker.id, appWidgetId)
    views.setOnClickPendingIntent(R.id.add, add)
    views.setOnClickPendingIntent(R.id.rest, add)
    // Sent even when the minus looks disabled: the widget may be behind, and the repository ignores it at zero.
    val remove = TapReceiver.intent(context, TapReceiver.REMOVE, tracker.id, appWidgetId)
    views.setOnClickPendingIntent(R.id.minus, remove)
    views.setOnClickPendingIntent(R.id.open, activity(context, openIntent(context, tracker.id, appWidgetId)))
    return views
}

// From Android 12 the host picks day or night itself and follows a theme change.
// shortcut: below it the colours are those of the last redraw, so a theme change shows at the next tap, midnight or app
// start. Redrawing on the change would need a running service.
private fun RemoteViews.colour(
    context: Context,
    id: Int,
    method: String,
    day: Int,
    night: Int,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setColorInt(id, method, day, night)
    } else {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        setInt(id, method, if (mode == Configuration.UI_MODE_NIGHT_YES) night else day)
    }
}

private fun activity(
    context: Context,
    intent: Intent,
): PendingIntent = PendingIntent.getActivity(context, 0, intent, UNIQUE)

// Opens the app on this tracker's history. The data keeps the pending intents of two widgets apart.
internal fun openIntent(
    context: Context,
    trackerId: Long,
    appWidgetId: Int,
) = Intent(context, MainActivity::class.java)
    .addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
    ).putExtra(MainActivity.EXTRA_TRACKER_ID, trackerId)
    .setData(Uri.parse("habittracker://tracker/$trackerId/$appWidgetId"))

internal fun configureIntent(
    context: Context,
    appWidgetId: Int,
) = Intent(context, WidgetConfigActivity::class.java)
    // A fresh task of its own (see its empty taskAffinity), so finishing returns to the home screen.
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    // Extras alone do not tell two pending intents apart.
    .setData(Uri.parse("habittracker://widget/$appWidgetId"))
