package dev.pause.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import dev.pause.app.data.*
import kotlinx.coroutines.*
import androidx.compose.ui.unit.dp
import dev.pause.app.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        window.decorView.filterTouchesWhenObscured = true
        setContent { PauseApp((application as PauseApplication).store) }
    }
}

private enum class Tab(val mark: Mark) {
    Today(Mark.Sun), Week(Mark.Week), Limits(Mark.Target), Settings(Mark.Settings)
}

@Composable
fun PauseApp(store: PauseStore) = PauseTheme {
    val state by store.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            store.checkpoint()
            while (isActive) {
                store.refresh()
                val now = java.time.ZonedDateTime.now()
                val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                delay(java.time.Duration.between(now, midnight).toMillis().coerceIn(1, 60000))
            }
        }
    }
    if (!state.ready || state.failed) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
            if (state.failed) Text("Storage unavailable. Counting has stopped. Check free space and restart Pause.")
            else CircularProgressIndicator()
        }
        return@PauseTheme
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val rows = state.history.rows
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    require(uri.scheme == "content")
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { out ->
                        out.appendLine("date,instagram,inline_subset,chrome,youtube,correction,total,seconds,longest_seconds,connected_seconds,source_mask")
                        for ((date, row) in rows.toSortedMap()) with(row.day) {
                            out.appendLine("$date,$instagram,$inline,$chrome,$youtube,$correction,$total,$seconds,$longestSeconds,${row.observedSeconds},${row.sourceMask}")
                        }
                    }
                }.isSuccess
            }
            Toast.makeText(context, if (success) "Export saved" else "Export failed", Toast.LENGTH_LONG).show()
        }
    }
    val counter = state.counter
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    var recap by rememberSaveable { mutableStateOf(false) }
    var feed by rememberSaveable { mutableStateOf(false) }
    var tour by rememberSaveable { mutableStateOf(!counter.setup) }
    BackHandler(enabled = feed || tab != Tab.Today) {
        feed = false
        tab = Tab.Today
    }
    CompositionLocalProvider(LocalReducedMotion provides counter.reducedMotion) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 540.dp).fillMaxSize()) {
                when {
                    tour -> Tour(state, exit = {
                        if (!counter.setup) store.configure { it.copy(setup = true) }
                        tour = false
                    }) { chosen ->
                        store.configure { it.copy(setup = true, consent = true, tracking = true, sources = chosen) }
                    }
                    recap -> WeeklyRecap(state.history, counter.reducedMotion) { recap = false }
                    feed -> {
                        var demo by rememberSaveable { mutableStateOf(Counter(
                            today = Day(10, 2, 6, 840, 360), tracking = true, sources = Source.entries.toSet(),
                            limits = Limits(mode = Mode.Pause), reducedMotion = counter.reducedMotion)) }
                        Feed(demo, { update -> demo = update(demo) }) { feed = false }
                    }
                    else -> {
                        Crossfade(tab, Modifier.weight(1f), tween(motionDuration(210)), label = "Tab") { screen ->
                            when (screen) {
                                Tab.Today -> Today(state, { delta ->
                                    store.update { if (delta == null) it.undo() else it.correct(delta) }
                                }, { feed = true }, { tour = true })
                                Tab.Week -> Week(state) { recap = true }
                                Tab.Limits -> LimitsScreen(counter) { value ->
                                    store.configure { it.save(value) }
                                    tab = Tab.Today
                                }
                                Tab.Settings -> Settings(counter, { value -> store.configure { value } },
                                    { tour = true }, {
                                        runCatching { export.launch("pause-${state.history.date}.csv") }.onFailure {
                                            Toast.makeText(context, "No document picker available to save the export.", Toast.LENGTH_LONG).show()
                                        }
                                    }) {
                                    store.erase()
                                    tab = Tab.Today
                                    tour = true
                                }
                            }
                        }
                        Tabs(tab) { tab = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tabs(tab: Tab, select: (Tab) -> Unit) {
    HorizontalDivider(color = Hairline, thickness = .5.dp)
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        for (destination in Tab.entries) {
            val current = destination == tab
            val spec = motionDuration(190)
            val tint by animateColorAsState(if (current) Peach else Subtle, tween(spec), label = "Tab ink")
            val pill by animateColorAsState(if (current) Peach.copy(alpha = .14f) else Peach.copy(alpha = 0f),
                tween(spec), label = "Tab background")
            Column(Modifier.weight(1f)
                .selectable(current, role = Role.Tab) { select(destination) }
                .padding(top = 8.dp, bottom = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.size(58.dp, 32.dp).background(pill, CircleShape), contentAlignment = Alignment.Center) {
                    Symbol(destination.mark, tint, 22, if (current) 2.1f else 1.7f)
                }
                Text(destination.name, color = tint, style = if (current) Label else Small)
            }
        }
    }
}
