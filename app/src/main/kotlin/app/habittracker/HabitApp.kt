package app.habittracker

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import app.habittracker.data.HabitDb
import app.habittracker.data.HabitRepository
import app.habittracker.data.Settings
import app.habittracker.widget.CounterWidgets
import app.habittracker.widget.MidnightReceiver
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

class HabitApp : Application() {
    // Writes started by a screen must finish even when that screen goes away.
    val scope = MainScope()

    // Replaced by tests, which need another day.
    var clock: () -> ZonedDateTime = { ZonedDateTime.now() }

    override fun onCreate() {
        super.onCreate()
        MidnightReceiver.schedule(this, clock())
        // Repairs a widget whose midnight alarm never came.
        scope.launch { CounterWidgets.updateAll(this@HabitApp) }
    }

    val repository by lazy {
        val db =
            Room
                .databaseBuilder<HabitDb>(this, "habits.db")
                .setDriver(AndroidSQLiteDriver())
                .build()
        HabitRepository(db, clock = { clock() }, onChange = { CounterWidgets.updateAll(this) })
    }
    val settings by lazy { Settings(this) { scope.launch { CounterWidgets.updateAll(this@HabitApp) } } }
}
