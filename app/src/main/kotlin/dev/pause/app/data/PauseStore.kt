package dev.pause.app.data

import android.app.Application
import android.os.SystemClock
import dev.pause.app.*
import dev.pause.app.widget.TodayWidget
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.time.*

class PauseApplication : Application() {
    val store by lazy { PauseStore(Storage(this)).also { TodayWidget.observe(this, it) } }
}

data class Dashboard(
    val counter: Counter = Counter(),
    val history: History = History(LocalDate.now(), emptyMap()),
    val connected: Boolean = false,
    val ready: Boolean = false,
    val failed: Boolean = false,
    val uncertain: Source? = null,
) {
    val active get() = ready && !failed && connected && counter.consent && counter.tracking
    val status get() = when {
        failed -> "Storage error"
        !counter.consent -> "Manual"
        !counter.tracking -> "Paused"
        !connected -> "Disconnected"
        uncertain != null -> "Uncertain"
        else -> "Listening"
    }
}

/** One main-thread state owner for all Android entry points, with ordered off-thread writes. */
class PauseStore(private val storage: Storage) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val writes = Channel<suspend () -> Unit>(64)
    private val mutable = MutableStateFlow(Dashboard())
    val state = mutable.asStateFlow()
    private var snapshot: Dashboard
        get() = mutable.value
        set(value) { mutable.value = value }
    private var lastElapsed = SystemClock.elapsedRealtime()
    private var lastWall = Instant.now()
    private var dirty = false

    init {
        scope.launch {
            try {
                val counter = storage.load()
                val rows = storage.history()
                val history = History(LocalDate.now(), rows)
                snapshot = snapshot.copy(ready = true, history = history, counter = counter.forDay(history.today))
                markTime()
                for (write in writes) write()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snapshot = snapshot.copy(failed = true)
            }
        }
        scope.launch {
            while (isActive) {
                delay(15 * 60_000L)
                if (snapshot.active) checkpoint()
            }
        }
    }

    private fun enqueue(write: suspend () -> Unit) {
        if (writes.trySend(write).isFailure) snapshot = snapshot.copy(failed = true)
    }

    private fun Counter.forDay(row: Record) = copy(today = row.day, previousCorrection = row.previousCorrection,
        reminded = row.reminded, graceUntil = 0)

    private fun markTime() {
        lastElapsed = SystemClock.elapsedRealtime()
        lastWall = Instant.now()
    }

    fun connect(value: Boolean) {
        checkpoint()
        snapshot = snapshot.copy(connected = value)
    }

    fun uncertain(source: Source?) {
        if (snapshot.uncertain != source) snapshot = snapshot.copy(uncertain = source)
    }

    fun refresh() {
        if (LocalDate.now() != snapshot.history.date) checkpoint()
    }

    fun checkpoint() {
        val s = snapshot
        if (!s.ready || s.failed) return
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val elapsed = SystemClock.elapsedRealtime() - lastElapsed
        val date = now.atZone(zone).toLocalDate()
        val old = s.history.date
        val start = lastWall
        markTime()
        // Do not infer coverage across clock changes or process gaps.
        val valid = s.active && kotlin.math.abs(Duration.between(start, now).toMillis() - elapsed) < 2000 &&
            start.atZone(zone).toLocalDate() == old && (date == old || date == old.plusDays(1))
        var rows = s.history.rows
        fun credit(d: LocalDate, seconds: Long) {
            if (seconds <= 0) return
            val r = (rows[d] ?: Record()).include(s.counter.sources.mask())
            val updated = r.copy(observedSeconds = (r.observedSeconds + seconds).coerceAtMost(90000).toInt())
            rows = rows + (d to updated)
            enqueue { storage.persist(d, updated) }
        }
        if (dirty) flush()
        if (valid) {
            val midnight = date.atStartOfDay(zone).toInstant()
            if (date != old) credit(old, Duration.between(start, midnight).seconds)
            credit(date, Duration.between(maxOf(start, midnight), now).seconds)
        }
        val history = History(date, rows)
        snapshot = s.copy(history = history, counter = if (date == old) s.counter else s.counter.forDay(history.today),
            failed = snapshot.failed)
    }

    fun flush() {
        if (!dirty || snapshot.failed) return
        val history = snapshot.history
        enqueue { storage.persist(history.date, history.today) }
        dirty = false
    }

    fun configure(transform: (Counter) -> Counter) {
        checkpoint()
        if (!snapshot.ready || snapshot.failed) return
        val old = snapshot.counter
        val c = transform(old)
        val next = c.copy(approved = c.approved.intersect(c.sources) - Source.Chrome,
            tracking = c.consent && c.tracking, today = old.today, previousCorrection = old.previousCorrection)
        snapshot = snapshot.copy(counter = next, uncertain = null)
        enqueue { storage.save(next) }
        if (next.reminded != old.reminded) update { next }
    }

    fun update(batchTime: Boolean = false, transform: (Counter) -> Counter) {
        refresh()
        val s = snapshot
        if (s.failed || !s.ready) return
        val next = transform(s.counter)
        val h = s.history
        val row = h.today.copy(day = next.today, previousCorrection = next.previousCorrection, reminded = next.reminded)
        val record = if (s.active) row.include(next.sources.mask()) else row
        snapshot = s.copy(counter = next, history = h.copy(rows = h.rows + (h.date to record)))
        dirty = true
        if (!batchTime) flush()
    }

    fun erase() {
        if (!snapshot.ready || snapshot.failed) return
        snapshot = Dashboard(connected = snapshot.connected)
        dirty = false
        enqueue {
            storage.erase()
            markTime()
            snapshot = Dashboard(ready = true, connected = snapshot.connected)
        }
    }
}
