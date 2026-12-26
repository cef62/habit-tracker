package app.habittracker

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import app.habittracker.data.HabitDb
import app.habittracker.data.HabitRepository
import kotlinx.coroutines.MainScope
import java.time.ZonedDateTime

class HabitApp : Application() {
    // Writes started by a screen must finish even when that screen goes away.
    val scope = MainScope()

    val repository by lazy {
        val db =
            Room
                .databaseBuilder<HabitDb>(this, "habits.db")
                .setDriver(AndroidSQLiteDriver())
                .build()
        HabitRepository(db, clock = { ZonedDateTime.now() }, onChange = {})
    }
}
