package dev.pause.app.service

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import dev.pause.app.*
import dev.pause.app.data.PauseApplication
import java.time.LocalTime
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

class PauseService : AccessibilityService() {
    private val store by lazy { (application as PauseApplication).store }
    private val reader by lazy { Reader(this) }
    private val overlay by lazy { Overlay(this, ::choose) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val requests = Channel<Unit>(Channel.CONFLATED)
    private val dwell = Dwell()
    private var sources = emptySet<Source>()
    private var visible: Reading? = null
    private var shown = Cue.None
    private var coverDenied = false
    private var lastTick = 0L
    private var lastFlush = 0L
    private var sessionMs = 0L
    private var nextBreak = 0L
    private var lastWindow = -1
    private var epoch = 0L
    private var busy = false
    private var expiry: Job? = null
    private var sheetGuard: Job? = null
    private var attached = false

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            clear()
            if (intent.action == Intent.ACTION_USER_PRESENT) request()
        }
    }

    override fun onServiceConnected() {
        if (attached) return
        attached = true
        ContextCompat.registerReceiver(this, screen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
            addAction(Intent.ACTION_USER_PRESENT)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        store.connect(true)
        scope.launch {
            store.state.map { if (it.active) it.counter.sources else emptySet() }
                .distinctUntilChanged().collect { selected ->
                    clear()
                    sources = selected
                    serviceInfo = serviceInfo.apply {
                        packageNames = selected.map { it.packageId }.ifEmpty { listOf(packageName) }.toTypedArray()
                    }
                    request()
                }
        }
        scope.launch {
            // Read the first event immediately. Conflate bursts without delaying a due check.
            var lastScan = 0L
            while (isActive) {
                val deadline = dwell.nextCheckAt?.takeUnless { busy || sources.isEmpty() }
                if (deadline == null) requests.receive()
                else withTimeoutOrNull(deadline - SystemClock.elapsedRealtime()) { requests.receive() }
                val earliest = minOf(lastScan + 96, deadline ?: Long.MAX_VALUE)
                delay(earliest - SystemClock.elapsedRealtime())
                requests.tryReceive()
                if (sources.isEmpty() || busy) continue
                if (!reader.unlocked()) { clear(); continue }
                val version = epoch
                lastScan = SystemClock.elapsedRealtime()
                val reading = read()
                if (epoch == version && !busy && reader.unlocked()) accept(reading)
            }
        }
    }

    private suspend fun read(): Frame? {
        val selected = sources
        return withContext(Dispatchers.IO) {
            try { reader.read(selected) } catch (_: RuntimeException) { null }
        }
    }

    private fun request() {
        if (sources.isNotEmpty()) requests.trySend(Unit)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (sources.none { it.packageId == event.packageName?.toString() }) return
        // Events can describe our overlay, a sub-window or an already stale window.
        // Only a fresh active application window can change the dwell context.
        request()
    }

    private fun clear(reset: Boolean = true) {
        epoch++
        expiry?.cancel()
        sheetGuard?.cancel()
        overlay.hide()
        store.flush()
        visible = null
        shown = Cue.None
        coverDenied = false
        lastTick = 0L
        sessionMs = 0L
        nextBreak = 0L
        if (reset) {
            dwell.reset()
            lastWindow = -1
        }
    }

    private fun accept(reading: Frame?) {
        if (!store.state.value.active) { clear(); return }
        if (reading !is Reading) {
            val ad = reading is Advertisement
            if (BuildConfig.FIXTURE) android.util.Log.d("PauseFixture", "gap ad=$ad")
            if (lastWindow < 0 || (reading is Advertisement && reading.window != lastWindow) || rootWindowChanged()) {
                clear()
                return
            }
            clear(reset = false)
            // An ad can disappear without another event. Rescan only in this verified window.
            dwell.gap(SystemClock.elapsedRealtime(), ad)
            if (dwell.nextCheckAt == null) sheetGuard = scope.launch {
                // Exit events may be absent with package filtering. Check only window identity.
                repeat(20) {
                    delay(500)
                    if (!reader.unlocked() || rootWindowChanged()) { clear(); return@launch }
                }
                clear()
            }
            return
        }
        sheetGuard?.cancel()
        if (reading.window != lastWindow) clear()
        lastWindow = reading.window
        val now = SystemClock.elapsedRealtime()
        val date = store.state.value.history.date
        store.refresh()
        if (date != store.state.value.history.date) {
            sessionMs = 0
            nextBreak = 0
            lastTick = 0
        }
        val item = reading.item
        val minute = LocalTime.now().toSecondOfDay() / 60
        val c = store.state.value.counter
        if (!c.active(item.viewer)) { clear(); return }
        if (item.key == null) store.uncertain(item.viewer.source)
        else if (store.state.value.uncertain != null) store.uncertain(null)
        if (lastTick != 0L && !shown.coversViewer) {
            val before = sessionMs / 1000
            sessionMs += (now - lastTick).coerceIn(0, 1500)
            val seconds = (sessionMs / 1000).toInt()
            val delta = seconds - before.toInt()
            if (delta > 0) store.update(batchTime = true) {
                it.copy(today = it.today.copy(seconds = it.today.seconds + delta,
                    longestSeconds = maxOf(it.today.longestSeconds, seconds)))
            }
        }
        lastTick = now
        if (now - lastFlush >= 15000) { store.flush(); lastFlush = now }
        val interval = c.limits.breakMinutes * 60_000L
        if (nextBreak == 0L) nextBreak = interval
        val due = interval > 0 && sessionMs >= nextBreak
        val canCover = supportsOverlays && reading.canCover && !coverDenied
        val prior = c.liveCue(item, now, minute, due, canCover)
        if (dwell.sample(item, now, prior.coversViewer)) {
            store.update {
                val day = it.today
                it.copy(today = day.visit(item.viewer.source).copy(
                    inline = day.inline + if (item.viewer == Viewer.Home) 1 else 0))
            }
        }
        val current = store.state.value.counter
        shown = current.liveCue(item, now, minute, due, canCover)
        if (!overlay.render(current, shown, item.key == null, dwell.pending) && shown.coversViewer) {
            // An invisible interruption must never suspend dwell or viewing time.
            coverDenied = true
            shown = Cue.Inline
            overlay.render(current, shown, false)
        }
        visible = reading
        if (BuildConfig.FIXTURE) android.util.Log.d("PauseFixture",
            "count=${current.today.detected} pending=${dwell.pending} cue=$shown at=${SystemClock.elapsedRealtime()}")
        // A slow or unresponsive accessibility provider must not strand a covering window.
        expiry?.cancel()
        expiry = scope.launch { delay(1400); clear(); request() }
    }

    private fun rootWindowChanged(): Boolean {
        val list = runCatching { windows }.getOrNull() ?: return true
        return try { list.none { it.id == lastWindow && it.isActive && it.isFocused } }
        finally { @Suppress("DEPRECATION") list.forEach { it.recycle() } }
    }

    private fun choose(choice: Choice) {
        val expected = visible ?: return
        if (!shown.coversViewer || busy) return
        val cue = shown
        val version = ++epoch
        busy = true
        overlay.hide()
        scope.launch {
            try {
                when (choice) {
                    Choice.Stop -> store.configure { it.copy(tracking = false) }
                    Choice.Continue -> {
                        val interval = store.state.value.counter.limits.breakMinutes * 60_000L
                        val sessionDue = interval > 0 && sessionMs >= nextBreak
                        if (sessionDue) nextBreak = sessionMs + interval
                        store.update {
                            if (sessionDue && cue == Cue.Reminder && it.today.total < it.limits.goal) it
                            else it.extend(cue, SystemClock.elapsedRealtime())
                        }
                    }
                    Choice.Leave -> {
                        val fresh = read()
                        if (version != epoch || !reader.unlocked() || !store.state.value.active || fresh != expected) return@launch
                        val sent = runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }.getOrDefault(false)
                        if (!sent) {
                            Toast.makeText(this@PauseService, "Use Android Back to leave the viewer.", Toast.LENGTH_LONG).show()
                        }
                        clear()
                        delay(if (sent) 1000 else 5000)
                    }
                }
            } finally {
                busy = false
                request()
            }
        }
    }

    override fun onInterrupt() = clear()

    override fun onUnbind(intent: Intent?): Boolean {
        detach()
        return super.onUnbind(intent)
    }

    private fun detach() {
        if (!attached) return
        attached = false
        clear()
        store.connect(false)
        unregisterReceiver(screen)
        scope.cancel()
    }

    override fun onDestroy() {
        detach()
        super.onDestroy()
    }
}
