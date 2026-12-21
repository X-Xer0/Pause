package dev.pause.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.pause.app.*
import dev.pause.app.data.Dashboard
import dev.pause.app.service.packageId
import dev.pause.app.service.supportsOverlays
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

@Composable
fun Tour(state: Dashboard, exit: () -> Unit, consent: (Set<Source>) -> Unit) {
    val context = LocalContext.current
    val counter = state.counter
    fun launch(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "Could not open this app. Try opening it manually.", Toast.LENGTH_LONG).show()
        }
    }
    var step by rememberSaveable { mutableIntStateOf(if (counter.setup) 2 else 1) }
    var chosen by rememberSaveable { mutableStateOf(counter.sources) }
    var help by rememberSaveable { mutableStateOf(false) }
    val back = { if (step == 1) exit() else step -= 1 }
    BackHandler { back() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val available = maxHeight
        val duration = motionDuration(230)
        AnimatedContent(step, transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (fadeIn(tween(duration)) + slideInHorizontally(tween(duration)) { direction * it / 9 }) togetherWith
                fadeOut(tween(duration / 2))
        }, label = "Setup step") { page ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = available)
                .padding(horizontal = 22.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { index ->
                        Box(Modifier.weight(1f).height(4.dp).background(if (index < page) Peach else Raised, CircleShape))
                    }
                    Text("$page of 3", color = Subtle, style = Small)
                }
                Gap(24)
                when (page) {
                    1 -> {
                        Text("How far did you scroll?", style = Title)
                        Gap(8)
                        Text("Count Reels and Shorts together. Watch a clip again and your count stays the same.", style = Body, color = Subtle)
                        Gap(16)
                        Example(counter.reducedMotion, Modifier.fillMaxWidth().height((available - 412.dp).coerceIn(245.dp, 448.dp)))
                    }
                    2 -> {
                        Text("Where do you scroll?", style = Title)
                        Gap(8)
                        Text("Choose which apps to include.", style = Body, color = Subtle)
                        Gap(24)
                        Sources(chosen) { chosen = it }
                        Gap(24)
                        PrivacyNote()
                    }
                    3 -> {
                        Text("Check the counter", style = Title)
                        Gap(8)
                        Text("${state.status} · Open a short video for a second, then come back to check the count.", style = Body, color = Subtle)
                        Gap(20)
                        Section {
                            for (source in chosen) {
                                val count = counter.today.count(source)
                                Option(source.title, when {
                                    !state.active -> "No connection · tap to open"
                                    state.uncertain == source -> "Uncertain · $count detected today"
                                    count == 0 -> "Needs testing · tap to open"
                                    else -> "$count detected today · tap to test"
                                }, Modifier.clickable {
                                    val url = if (source == Source.YouTube) "https://www.youtube.com/shorts/" else "https://www.instagram.com/reels/"
                                    launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(source.packageId))
                                }, icon = source.mark)
                            }
                        }
                        Gap(20)
                        if (Source.Chrome in chosen) Text("In Chrome, keep the address bar visible on a Reel or Short. Pause needs a clip link and player controls.", style = Small, color = Subtle)
                        Gap(12)
                        if (!supportsOverlays) Text("On Android 5.0, check Today for your count. Live badges and breaks need Android 5.1 or later.", style = Small, color = Subtle)
                        Link("Android Accessibility settings") { context.openAccessibility() }
                        Link("Counting help") { help = true }
                    }
                }
                Gap(16)
                Spacer(Modifier.weight(1f))
                Action(when (page) {
                    1 -> "Choose sources"
                    2 -> if (state.connected) "Agree and start counting" else "Agree and open Accessibility"
                    else -> "View today"
                }, enabled = page == 1 || chosen.isNotEmpty(), icon = Mark.Arrow) {
                    when (page) {
                        1 -> step++
                        2 -> {
                            consent(chosen)
                            step++
                            if (!state.connected) context.openAccessibility()
                        }
                        else -> exit()
                    }
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Link(if (page == 3 || counter.consent) "Close setup" else "Continue without access", onClick = exit)
                }
            }
        }
    }
    if (help) CountingHelp { help = false }
}

@Composable
private fun Example(reducedMotion: Boolean, modifier: Modifier) {
    var clip by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(1) }
    var replay by rememberSaveable { mutableIntStateOf(0) }
    var pending by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(clip, pending, lifecycle) {
        if (pending) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(DWELL_MS + if (reducedMotion) 0 else 250)
            total++
            pending = false
        }
    }
    val next = { replay = 0; clip++; pending = true }
    SampleClip(modifier, clip, replay, total, reducedMotion, next, pending)
    Hint(when {
        pending -> "Counting after one second…"
        replay != 0 -> "Replays don’t add a visit."
        total > 1 -> "One new visit counted."
        else -> "Try it here · Example clips only"
    })
    ClipActions({ replay++ }, next)
}
