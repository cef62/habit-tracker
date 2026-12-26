package app.habittracker

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import app.habittracker.data.HabitDb
import app.habittracker.data.HabitRepository
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Range
import app.habittracker.domain.Threshold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class HabitRepositoryTest {
    private val zone = ZoneId.of("Europe/Rome")
    private var now = at("2026-03-28T23:00")
    private var changes = 0

    // Never closed: a flow still collected would fail on the closed pool.
    private val db =
        Room
            .inMemoryDatabaseBuilder<HabitDb>(RuntimeEnvironment.getApplication())
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val repository = HabitRepository(db, { now }, { changes++ })

    private fun at(time: String): ZonedDateTime = LocalDateTime.parse(time).atZone(zone)

    private suspend fun count(id: Long) = repository.tracker(id).first()?.count

    @Test
    fun noConcurrentTapIsLost() =
        runBlocking {
            val id = repository.create("Water", null)
            (1..50).map { async(Dispatchers.Default) { repository.add(id) } }.awaitAll()
            assertEquals(50, count(id))
        }

    // A minus saved before its plus finds nothing to remove, and the pair leaves one behind.
    @Test
    fun tapsAreSavedInTheOrderTheyAreSent() =
        runBlocking {
            val id = repository.create("Water", null)
            repeat(200) {
                coroutineScope {
                    launch { repository.add(id) }
                    launch { repository.removeLast(id) }
                }
                assertEquals("pair $it", 0, count(id))
            }
        }

    @Test
    fun removeLastTakesOnlyTodaysTaps() =
        runBlocking {
            val id = repository.create("Cigarettes", Threshold(10, Direction.LIMIT))
            repository.add(id)
            now = at("2026-03-29T08:00")
            repository.removeLast(id)
            assertEquals(0, count(id))
            assertEquals(1, repository.history(id, Range.WEEK).first().sumOf { it.count })
        }

    @Test
    fun midnightRestartsTheCountAndKeepsHistory() =
        runBlocking {
            val id = repository.create("Cigarettes", null)
            repository.add(id)
            val counts = repository.tracker(id).produceIn(this)
            assertEquals(1, counts.awaitCount(1))
            now = at("2026-03-29T00:00")
            repository.refreshDay()
            assertEquals(0, counts.awaitCount(0))
            val week = repository.history(id, Range.WEEK).first()
            assertEquals(1, week[week.size - 2].count)
            counts.cancel()
        }

    @Test
    fun aTapAfterMidnightCountsForTheNewDay() =
        runBlocking {
            val id = repository.create("Water", null)
            repository.add(id)
            // No refresh: a widget that still shows yesterday's count.
            now = at("2026-03-29T00:01")
            repository.add(id)
            assertEquals(1, count(id))
        }

    @Test
    fun theDayMovesByItselfAtMidnight() =
        runBlocking {
            // A clock that starts just before the night the clocks change, and is held until the first count is in.
            var started: Long? = null
            val base = at("2026-03-28T23:59:59.500")
            val running =
                HabitRepository(
                    db,
                    { base.plusNanos((started?.let { System.currentTimeMillis() - it } ?: 0) * 1_000_000) },
                    {},
                )
            val id = running.create("Water", null)
            running.add(id)
            val counts = running.tracker(id).produceIn(this)
            assertEquals(1, counts.awaitCount(1))
            started = System.currentTimeMillis()
            assertEquals(0, counts.awaitCount(0))
            counts.cancel()
        }

    @Test
    fun deletingRemovesTapsAndLaterTapsDoNothing() =
        runBlocking {
            val id = repository.create("Water", null)
            repository.add(id)
            repository.delete(id)
            repository.add(id)
            assertNull(repository.tracker(id).first())
            assertEquals(0, repository.history(id, Range.DAY).first().sumOf { it.count })
        }

    @Test
    fun updateAndOnChange() =
        runBlocking {
            val id = repository.create("Water", Threshold(8, Direction.GOAL))
            assertEquals(Threshold(8, Direction.GOAL), repository.tracker(id).first()?.threshold)
            repository.update(id, "Tea", null)
            repository.add(id)
            repository.removeLast(id)
            repository.delete(id)
            assertEquals(5, changes)
        }

    private suspend fun ReceiveChannel<TrackerToday?>.awaitCount(expected: Int): Int =
        withTimeout(5_000) {
            var last = receive()?.count
            while (last != expected) last = receive()?.count
            expected
        }
}
