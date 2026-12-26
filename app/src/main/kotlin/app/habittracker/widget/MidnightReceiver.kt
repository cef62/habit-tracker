package app.habittracker.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.updateAll
import app.habittracker.HabitApp
import app.habittracker.domain.nextMidnight
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Runs at local midnight, after boot and when the clock or the time zone changes. */
class MidnightReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        schedule(context, ZonedDateTime.now())
        val app = context.applicationContext as HabitApp
        val pending = goAsync()
        app.scope.launch {
            try {
                app.repository.refreshDay()
                CounterWidget().updateAll(app)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        fun schedule(
            context: Context,
            now: ZonedDateTime,
        ) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val at = nextMidnight(now).toInstant().toEpochMilli()
            val intent =
                PendingIntent.getBroadcast(
                    context,
                    0,
                    Intent(context, MidnightReceiver::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            // RTC, not RTC_WAKEUP: a sleeping phone shows nothing, and gets the alarm as it wakes.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC, at, intent)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC, at, intent)
            }
        }
    }
}
