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
import androidx.compose.ui.graphics.toArgb
import app.habittracker.MainActivity
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.domain.goalReached
import app.habittracker.domain.overLimit
import app.habittracker.ui.LevelColors
import app.habittracker.ui.levelColors

// From this height the title, the count and the minus get a finger-high row each: three times 48.
private const val TALL = 144f

// A one-row widget this high has room for its title above the count, even at double text size.
private const val TITLE_FITS = 96f

// Three zones side by side need this much.
private const val THREE_ZONES = 160f

// From this width the threshold fits beside a short count in one row.
private const val BESIDE = 220f

/** The sizes a widget can be drawn for: the widths and heights at which a layout changes. */
internal val SIZES =
    listOf(110f, THREE_ZONES, BESIDE).flatMap { width -> listOf(50f, 68f, TITLE_FITS, TALL).map { SizeF(width, it) } }

/** Every frame of one widget: the host or the launcher's options pick the size. */
internal fun sizedViews(
    context: Context,
    appWidgetId: Int,
    tracker: TrackerToday?,
): RemoteViews {
    fun at(size: SizeF) = widgetViews(context, appWidgetId, tracker, size)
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

/** One frame of one widget at one size. A null tracker asks to choose one. */
internal fun widgetViews(
    context: Context,
    appWidgetId: Int,
    tracker: TrackerToday?,
    size: SizeF,
): RemoteViews {
    val count = tracker?.count ?: 0
    val light = levelColors(count, tracker?.threshold, dark = false)
    val dark = levelColors(count, tracker?.threshold, dark = true)
    val tall = size.height >= TALL
    val layout =
        when {
            tracker == null -> R.layout.widget_choose
            tall -> R.layout.widget_tall
            else -> R.layout.widget_row
        }
    val views = RemoteViews(context.packageName, layout)
    views.colour(context, R.id.shape, "setColorFilter", light, dark) { it.container.toArgb() }

    fun text(
        id: Int,
        text: String,
        alpha: Float = 1f,
    ) {
        views.setTextViewText(id, text)
        views.colour(context, id, "setTextColor", light, dark) { it.content.copy(alpha = alpha).toArgb() }
    }

    fun show(
        id: Int,
        visible: Boolean,
    ) = views.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

    if (tracker == null) {
        val choose = context.getString(R.string.choose_tracker)
        text(R.id.choose, choose)
        views.setContentDescription(R.id.choose, choose)
        views.setOnClickPendingIntent(R.id.choose, activity(context, configureIntent(context, appWidgetId)))
        return views
    }

    val threshold = tracker.threshold
    val over = threshold?.let { overLimit(count, it) } ?: 0
    val reached = threshold?.let { goalReached(count, it) } == true
    val of = threshold?.let { context.getString(R.string.of_threshold, it.value) }
    val status =
        when {
            over > 0 -> context.getString(R.string.over_limit, over)
            reached -> "✓"
            else -> null
        }
    val secondary = listOfNotNull(of, status)

    text(R.id.count, "$count")
    text(R.id.open, tracker.title)
    text(R.id.minus, context.getString(R.string.minus), alpha = if (count > 0) 1f else 0.38f)

    views.setContentDescription(
        R.id.add,
        listOfNotNull(
            context.getString(R.string.add_one, tracker.title),
            "$count",
            of,
            if (reached) context.getString(R.string.goal_reached) else status,
        ).joinToString(" "),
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

    if (tall) {
        // Too narrow for one line beside the minus: two lines, and no space to balance it.
        val wide = size.width >= THREE_ZONES
        text(R.id.secondary, secondary.joinToString(if (wide) "  " else "\n"))
        show(R.id.balance, wide)
    } else {
        val three = size.width >= THREE_ZONES
        val below = size.height >= 68f
        val fontScale = context.resources.configuration.fontScale
        show(R.id.open, three)
        // Without a zone of its own the title sits above the count, if both fit.
        text(R.id.title_small, tracker.title)
        show(R.id.title_small, !three && size.height - 4 >= 46 * fontScale)
        text(R.id.secondary, secondary.joinToString(" "))
        show(R.id.secondary, below && secondary.isNotEmpty())
        // Beside a long count there is no room: the count comes first.
        text(R.id.beside, secondary.joinToString("\n"))
        val room = size.width >= BESIDE && "$count".length <= 2
        show(R.id.beside, !below && secondary.isNotEmpty() && room)
    }
    return views
}

// From Android 12 the host picks day or night itself and follows a theme change.
// shortcut: below it the colours are those of the last redraw, so a theme change shows at the next tap, midnight or app
// start. Redrawing on the change would need a running service.
private fun RemoteViews.colour(
    context: Context,
    id: Int,
    method: String,
    light: LevelColors,
    dark: LevelColors,
    of: (LevelColors) -> Int,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setColorInt(id, method, of(light), of(dark))
    } else {
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        setInt(id, method, of(if (night == Configuration.UI_MODE_NIGHT_YES) dark else light))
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
