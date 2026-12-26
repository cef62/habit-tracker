package app.habittracker

import android.app.Activity
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.RemoteViews
import app.habittracker.widget.CounterWidgetReceiver
import org.robolectric.Robolectric
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.reflector.Direct
import org.robolectric.util.reflector.ForType
import org.robolectric.util.reflector.Reflector.reflector

// Robolectric replaces the update with its own, which picks no size. This reaches the framework's.
@ForType(AppWidgetHostView::class)
private interface FrameworkHost {
    @Direct
    fun updateAppWidget(views: RemoteViews)
}

/** The framework's own widget host, so the choice of size and the reuse of views on an update are the real ones. */
class HostedWidget(
    context: Context,
    width: Float,
    height: Float,
) {
    val view = AppWidgetHostView(context)
    private val widthPx = (width * context.resources.displayMetrics.density).toInt()
    private val heightPx = (height * context.resources.displayMetrics.density).toInt()

    init {
        // Hidden, and read by the host of older versions.
        val info = AppWidgetProviderInfo()
        info.provider = ComponentName(context, CounterWidgetReceiver::class.java)
        val receiver = context.packageManager.getReceiverInfo(info.provider, 0)
        ReflectionHelpers.setField(info, "providerInfo", receiver)
        ReflectionHelpers.setField(AppWidgetHostView::class.java, view, "mInfo", info)
        // In a window: a view outside one queues its click and never runs it.
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setContentView(view, ViewGroup.LayoutParams(widthPx, heightPx))
        layout()
    }

    fun update(views: RemoteViews) {
        reflector(FrameworkHost::class.java, view).updateAppWidget(views)
        layout()
    }

    private fun layout() {
        view.measure(
            MeasureSpec.makeMeasureSpec(widthPx, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(heightPx, MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, widthPx, heightPx)
    }
}

fun allViews(view: View?): List<View> {
    if (view == null) return emptyList()
    val children = (view as? ViewGroup)?.let { group -> (0 until group.childCount).map { group.getChildAt(it) } }
    return listOf(view) + children.orEmpty().flatMap { allViews(it) }
}
