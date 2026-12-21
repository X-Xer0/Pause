package dev.pause.app.ui

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.pause.app.*
import java.time.LocalTime
import kotlinx.coroutines.delay

private fun minute() = LocalTime.now().toSecondOfDay() / 60

@Composable
fun Feed(demo: Counter, onChange: ((Counter) -> Counter) -> Unit, leave: () -> Unit) {
    var viewer by rememberSaveable { mutableStateOf(Viewer.entries.first { it.source in demo.sources }) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var clip by rememberSaveable { mutableIntStateOf(0) }
    var settled by rememberSaveable { mutableIntStateOf(0) }
    var replay by rememberSaveable { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var time by remember { mutableIntStateOf(minute()) }
    val latest by rememberUpdatedState(demo)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val cue = demo.cue(viewer, now, time)
    val pending = settled != clip && demo.active(viewer)
    val visible = !choosing && !cue.coversViewer
    var sessionSeconds by rememberSaveable { mutableIntStateOf(0) }

    // Recheck quiet hours and extension expiry, even with no further swipes.
    LaunchedEffect(lifecycle, visible, viewer) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = SystemClock.elapsedRealtime()
                time = minute()
                delay(1000)
                if (visible && latest.active(viewer)) {
                    sessionSeconds++
                    onChange { current ->
                        val day = current.today
                        current.copy(today = day.copy(
                            seconds = day.seconds + 1,
                            longestSeconds = maxOf(day.longestSeconds, sessionSeconds),
                        ))
                    }
                }
            }
        }
    }
    // A new transition cancels the previous dwell. Replaying never changes the clip key.
    LaunchedEffect(lifecycle, clip, pending, visible) {
        if (!pending || !visible) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(DWELL_MS + if (demo.reducedMotion) 0 else 250)
            now = SystemClock.elapsedRealtime()
            time = minute()
            onChange { current ->
                val next = current.settle(viewer, now, time)
                if (next != current) settled = clip
                next
            }
        }
    }
    val next = { replay = 0; clip += 1 }
    val hint = when {
        cue.coversViewer -> "Demo only · Other apps stay available."
        !viewer.verified -> "No verified short video. Count unchanged."
        cue == Cue.Inline -> "Reminder only. This mixed feed stays open."
        now < demo.graceUntil -> "Extra time · ${(demo.graceUntil - now + 999) / 1000}s left"
        pending -> "Counting after one second…"
        replay > 0 -> "Replays don’t add a visit."
        clip == 0 -> "Example feed · This clip is already counted."
        else -> "One new visit counted."
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = (maxHeight - 254.dp).coerceAtLeast(344.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Gap(8)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Brand()
                Link("Back to today", Mark.Back, leave)
            }
            Gap(8)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel)
                .clickable(role = Role.Button) { choosing = true }.heightIn(min = 54.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(viewer.source.mark, viewer.source.tint)
                Text(viewer.label, Modifier.weight(1f), style = Strong)
                Symbol(Mark.Down, Subtle, 18)
            }
            Gap(12)
            Box(Modifier.fillMaxWidth().height(if (cue.coversViewer) height + 58.dp else height)
                .clip(RoundedCornerShape(26.dp))) {
                if (cue.coversViewer) {
                    Landscape(Modifier.matchParentSize(), clip)
                    Interruption(cue, demo, leave) {
                        now = SystemClock.elapsedRealtime()
                        onChange { it.extend(cue, now) }
                    }
                } else {
                    SampleClip(Modifier.matchParentSize(), clip, replay, demo.today.total.takeIf { demo.active(viewer) },
                        demo.reducedMotion, next, pending)
                }
            }
            Hint(hint)
            if (!cue.coversViewer) ClipActions({ replay++ }, next)
            Gap(12)
        }
    }
    if (choosing) Sheet("Example feed", { choosing = false }) {
        for (source in Source.entries.filter { it in demo.sources }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Symbol(source.mark, source.tint)
                Text(source.title, style = Heading)
            }
            Viewer.entries.filter { it.source == source }.forEach { route ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(route == viewer, role = Role.RadioButton) {
                        if (route != viewer) {
                            viewer = route
                            sessionSeconds = 0
                            next()
                        }
                        choosing = false
                    }.padding(start = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(route.label, Modifier.weight(1f), style = Body,
                        color = if (viewer == route) Peach else Cream)
                    if (route == viewer) Symbol(Mark.Check, Peach, 18)
                }
            }
            Gap(12)
        }
    }
}

@Composable
fun SampleClip(modifier: Modifier, clip: Int, replay: Int, total: Int?, reducedMotion: Boolean, next: () -> Unit,
               pending: Boolean) {
    val advance by rememberUpdatedState(next)
    Box(modifier.clip(RoundedCornerShape(26.dp)).pointerInput(Unit) {
        var distance = 0f
        detectVerticalDragGestures(
            onDragStart = { distance = 0f },
            onDragEnd = { if (distance < -44.dp.toPx()) advance() },
        ) { change, amount -> change.consume(); distance += amount }
    }) {
        if (reducedMotion) {
            Landscape(Modifier.fillMaxSize(), clip)
        } else {
            AnimatedContent(clip to replay, transitionSpec = {
                if (initialState.first == targetState.first) fadeIn(tween(350)) togetherWith fadeOut()
                else slideInVertically(tween(250)) { it } togetherWith slideOutVertically(tween(250)) { -it }
            }, label = "Example video") { frame -> Landscape(Modifier.fillMaxSize(), frame.first) }
        }
        if (total != null) {
            CounterBadge(total, Badge(), Modifier.padding(16.dp), pending)
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Symbol(Mark.Up, Cream, 24)
            Gap(6)
            Text("Swipe up for the next clip", style = Label)
        }
    }
}

@Composable
fun CounterBadge(total: Int, badge: Badge, modifier: Modifier = Modifier, pending: Boolean = false) {
    Row(modifier.alpha(badge.opacity / 100f).clip(CircleShape).background(Night)
        .border(1.dp, Hairline, CircleShape).padding(horizontal = 11.dp, vertical = 6.dp)
        .clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = "${total.visits()} today" + if (pending) ", one pending" else ""
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        SunLogo(badge.size + 4)
        RollingNumber(total, Strong.copy(fontSize = badge.size.sp, lineHeight = (badge.size + 4).sp))
        if (pending) Text("+1…", style = Label, color = Peach)
    }
}

@Composable
fun ClipActions(replay: () -> Unit, next: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Action("Replay", Modifier.weight(1f), Mark.Replay, primary = false, onClick = replay)
        Action("Next clip", Modifier.weight(1.2f), Mark.Up, onClick = next)
    }
}

@Composable
fun Hint(hint: String) {
    Box(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(vertical = 6.dp),
        contentAlignment = Alignment.Center) {
        Text(hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Small,
            color = Mint, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Interruption(cue: Cue, demo: Counter, leave: () -> Unit, extend: () -> Unit) {
    val reminder = cue == Cue.Reminder
    Column(Modifier.fillMaxSize().background(Night.copy(alpha = .88f)).verticalScroll(rememberScrollState())
        .padding(20.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (cue == Cue.Quiet) Symbol(Mark.Moon, Lilac, 56) else SunLogo(64)
        Gap(20)
        Text(when (cue) {
            Cue.Quiet -> "Quiet hours"
            Cue.Reminder -> "Keep watching?"
            else -> "Time for a pause."
        }, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = Title, textAlign = TextAlign.Center)
        Gap(12)
        Text(when {
            cue == Cue.Quiet -> "Your quiet hours are active."
            demo.limits.goal == 0 -> "You planned a break from Reels and Shorts today."
            else -> "${demo.today.total.visits()} across Reels and Shorts.\nYour daily goal is ${demo.limits.goal}."
        }, style = Body, color = Cream, textAlign = TextAlign.Center)
        Gap(32)
        Action("Leave viewer", icon = Mark.Arrow, onClick = leave)
        Gap(12)
        Action(if (reminder) "Keep watching" else "Continue for 2 minutes", primary = false, onClick = extend)
    }
}
