package app.habittracker.data

import app.habittracker.domain.Bar
import app.habittracker.domain.HourCount
import app.habittracker.domain.Range
import app.habittracker.domain.Threshold
import app.habittracker.domain.bars
import app.habittracker.domain.firstDay
import app.habittracker.domain.nextMidnight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

data class TrackerToday(
    val id: Long,
    val title: String,
    val threshold: Threshold?,
    val count: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HabitRepository(
    db: HabitDb,
    private val clock: () -> ZonedDateTime,
    private val onChange: suspend () -> Unit,
) {
    private val dao = db.dao()
    private val refreshes = MutableStateFlow(0)

    // Fair: writes go through in the order they asked.
    private val writes = Mutex()

    private val today: Flow<LocalDate> =
        refreshes
            .transformLatest<Int, LocalDate> {
                while (true) {
                    val now = clock()
                    emit(now.toLocalDate())
                    // Capped: delay() does not count deep sleep and does not see a changed clock.
                    delay(minOf(Duration.between(now, nextMidnight(now)).toMillis() + 1, 60_000))
                }
            }.distinctUntilChanged()

    fun today(): LocalDate = clock().toLocalDate()

    fun trackers(): Flow<List<TrackerToday>> =
        today.flatMapLatest { day -> dao.trackers(day.toEpochDay()).map { rows -> rows.map { it.toToday() } } }

    fun tracker(id: Long): Flow<TrackerToday?> =
        today.flatMapLatest { day -> dao.tracker(id, day.toEpochDay()).map { it?.toToday() } }

    fun history(
        id: Long,
        range: Range,
    ): Flow<List<Bar>> =
        today.flatMapLatest { day ->
            dao.counts(id, range.firstDay(day).toEpochDay(), day.toEpochDay()).map { rows ->
                bars(range, day, rows.map { HourCount(LocalDate.ofEpochDay(it.day), it.hour, it.count) })
            }
        }

    /** The day of the tracker's first tap ever, or null before it. */
    fun firstTapDay(id: Long): Flow<LocalDate?> = dao.firstDay(id).map { it?.let(LocalDate::ofEpochDay) }

    suspend fun add(id: Long) =
        write {
            val now = clock()
            dao.addTap(id, now.toInstant().toEpochMilli(), now.toLocalDate().toEpochDay(), now.hour)
        }

    suspend fun removeLast(id: Long) = write { dao.removeLastTap(id, clock().toLocalDate().toEpochDay()) }

    suspend fun create(
        title: String,
        threshold: Threshold?,
    ): Long = write { dao.insert(TrackerEntity(0, title, threshold?.value, threshold?.direction)) }

    suspend fun update(
        id: Long,
        title: String,
        threshold: Threshold?,
    ) = write { dao.update(id, title, threshold?.value, threshold?.direction) }

    suspend fun delete(id: Long) = write { dao.delete(id) }

    fun refreshDay() = refreshes.update { it + 1 }

    // Room picks a thread for each write: without this a minus could be saved before the plus sent ahead of it.
    // Unconfined starts at once, so the order is kept, and the lock is released without going back to the caller's
    // thread: a caller blocking the main thread would otherwise wait for a lock that only the main thread can free.
    private suspend fun <T> write(block: suspend () -> T): T =
        withContext(Dispatchers.Unconfined) { writes.withLock { block() } }.also { onChange() }

    private fun TrackerRow.toToday() =
        TrackerToday(
            id = tracker.id,
            title = tracker.title,
            threshold =
                tracker.thresholdValue?.let { value -> tracker.direction?.let { Threshold(value, it) } },
            count = count,
        )
}
