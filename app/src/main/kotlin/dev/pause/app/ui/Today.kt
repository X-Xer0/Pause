package dev.pause.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pause.app.*
import dev.pause.app.data.Dashboard
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun Int.signed() = if (this > 0) "+$this" else toString().replace("-", "−")
internal fun Int.visitUnit() = if (this == 1) "visit" else "visits"
internal fun Int.visits() = "$this ${visitUnit()}"

fun duration(seconds: Int): String {
    val minutes = seconds / 60
    return when {
        seconds in 1..59 -> "${seconds}s"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

@Composable
fun Today(state: Dashboard, adjust: (Int?) -> Unit, onFeed: () -> Unit, onSetup: () -> Unit) {
    val counter = state.counter
    var adjusting by rememberSaveable { mutableStateOf(false) }
    val today = counter.today
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val hero = (maxHeight - if (state.active) 374.dp else 422.dp).coerceIn(296.dp, 450.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)) {
            Box {
                SunriseCounter(counter, Modifier.fillMaxWidth().height(hero))
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, top = 6.dp, end = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Brand()
                    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Open setup", onClick = onSetup),
                        contentAlignment = Alignment.Center) {
                        val ink = if (state.active && state.uncertain == null) Mint else Peach
                        Row(Modifier.background(Panel, CircleShape).border(1.dp, Hairline, CircleShape)
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(ink, CircleShape))
                            Text(state.status, style = Label)
                            Symbol(Mark.Down, Subtle, 14)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                Stats(today)
                Gap(12)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Reels & Shorts", style = Heading)
                    Link("Adjust", Mark.Edit) { adjusting = true }
                }
                Breakdown(today, counter.sources)
                if (today.correction != 0 || counter.previousCorrection != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Manual adjustment  ${today.correction.signed()}", Modifier.weight(1f), style = Small, color = Subtle)
                        if (counter.previousCorrection != null) Link("Undo") { adjust(null) }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (state.active) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                    Link("Check sources", Mark.Shield, onSetup)
                    Spacer(Modifier.height(16.dp).width(1.dp).background(Hairline))
                    Link("Example feed", Mark.Play, onFeed)
                }
            } else {
                Action(if (counter.consent) "Resume setup" else "Set up counting",
                    Modifier.padding(start = 22.dp, top = 12.dp, end = 22.dp), Mark.Arrow, onClick = onSetup)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Link("Try the example feed", Mark.Play, onFeed)
                }
            }
        }
    }
    if (adjusting) Sheet("Adjust today’s count", { adjusting = false }) {
        Text("This changes your total. The counts for each app stay the same.", style = Body, color = Subtle)
        Gap()
        Stepper(today.total, "${today.total.visitUnit()} today", Int.MAX_VALUE) { adjust(it - today.total) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Manual adjustment  ${today.correction.signed()}", Modifier.weight(1f), style = Small)
            if (counter.previousCorrection != null) Link("Undo") { adjust(null) }
        }
        Gap()
        Action("Done") { adjusting = false }
    }
}

@Composable
private fun Stats(day: Day) {
    Section {
        Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(
            Peach.copy(.04f), Lilac.copy(.04f)))).padding(vertical = 15.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Metric(Mark.Clock, Peach, duration(day.seconds), "Est. viewing")
            Box(Modifier.width(1.dp).height(34.dp).background(Cream.copy(.12f)))
            Metric(Mark.Timer, Lilac, duration(day.longestSeconds), "Longest session")
        }
    }
}

@Composable
private fun RowScope.Metric(icon: Mark, tint: Color, value: String, caption: String) {
    Row(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally)) {
        Symbol(icon, tint, 21)
        Column(Modifier.weight(1f, fill = false)) {
            Text(value, style = Heading.copy(fontSize = 20.sp, lineHeight = 27.sp))
            Text(caption, style = Small, color = Subtle)
        }
    }
}

@Composable
fun IconTile(mark: Mark, tint: Color) {
    Box(Modifier.size(36.dp).background(tint.copy(alpha = .12f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center) {
        Symbol(mark, tint, 21)
    }
}

@Composable
private fun Breakdown(day: Day, sources: Set<Source> = Source.entries.toSet()) {
    for (source in listOf(Source.Instagram, Source.YouTube, Source.Chrome)) {
        val count = day.count(source)
        val enabled = source in sources
        val tint = if (enabled || count > 0) source.tint else Subtle
        val share by animateFloatAsState(count.toFloat() / day.detected.coerceAtLeast(1),
            tween(motionDuration(380)), label = "Detected share")
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            IconTile(source.mark, tint)
            Column(Modifier.weight(1f)) {
                Text(source.title, style = Body, color = if (enabled) Cream else Subtle)
                Gap(6)
                Box(Modifier.fillMaxWidth().height(4.dp).background(Raised, CircleShape)) {
                    Spacer(Modifier.fillMaxHeight().fillMaxWidth(share).background(tint, CircleShape))
                }
            }
            if (!enabled) Text("Off", style = Small, color = Subtle)
            Box(Modifier.widthIn(min = 26.dp), contentAlignment = Alignment.CenterEnd) {
                Text(count.toString(), style = Heading)
            }
        }
    }
}

@Composable
fun Week(state: Dashboard, openRecap: () -> Unit) {
    val records = state.history.week
    val days = records.map { it?.day }
    val end = state.history.date
    var selected by rememberSaveable(end) { mutableIntStateOf(6) }
    val format = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
    val weekDay = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    val mask = state.counter.sources.mask()
    val tracked = records.filterNotNull().filter { it.adequate(mask) }.map { it.day }
    val review = state.history.review(mask)
    val peak = (days.filterNotNull().maxOfOrNull { it.total } ?: 1).coerceAtLeast(1)
    val date = end.minusDays(6L - selected)
    Page("Last 7 days", "${end.minusDays(6).format(format)} – ${end.format(format)}",
        inline = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale > 370) {
        if (days.any { it != null }) {
            RecapLink(openRecap)
        } else {
            Text("Your recap starts with the first day you record.", style = Body, color = Peach)
        }
        Gap(14)
        Section {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 15.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily average", style = Strong)
                    Text(if (tracked.isEmpty()) "–" else tracked.map { it.total }.average().roundToInt().visits(),
                        style = Heading, color = Peach)
                }
                Gap(14)
                val reduced = LocalReducedMotion.current
                val reveal = remember { Animatable(if (reduced) 1f else 0f) }
                LaunchedEffect(reduced) { reveal.animateTo(1f, tween(if (reduced) 0 else 540)) }
                Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.Bottom) {
                    days.forEachIndexed { index, day ->
                        val name = end.minusDays(6L - index).format(weekDay)
                        val current = selected == index
                        val accent by animateColorAsState(if (current) Peach else Subtle,
                            tween(motionDuration(200)), label = "Selected weekday")
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .selectable(current, role = Role.Tab) { selected = index }
                            .semantics { contentDescription = "$name, ${day?.total?.visits() ?: "no data"}" }
                            .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(day?.total?.toString() ?: "–", style = Label, color = accent)
                            Gap(6)
                            Box(Modifier.width(22.dp).height(92.dp).background(Raised, CircleShape),
                                contentAlignment = Alignment.BottomCenter) {
                                if (day != null) Box(Modifier.fillMaxWidth()
                                    .height((day.total * 92f / peak * reveal.value).coerceAtLeast(3f).dp)
                                    .background(Brush.verticalGradient(if (current) listOf(Peach, Coral)
                                        else listOf(Color(0xFFA99BEC), Color(0xFF695DA7))), CircleShape))
                            }
                            Gap(8)
                            Text(name, style = Label, color = accent)
                        }
                    }
                }
                Gap(12)
                Text("Based on ${tracked.size} ${if (tracked.size == 1) "day" else "days"} with 20+ hours connected and matching sources." +
                    if (days.any { it == null }) " A dash means no data." else "",
                    Modifier.padding(horizontal = 4.dp), style = Small, color = Subtle)
            }
        }
        Gap(18)
        val day = days[selected]
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (selected == 6) "Today" else date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH)),
                style = Heading)
            if (day != null) Text(day.total.visits(), style = Heading, color = Peach)
        }
        Gap(6)
        if (day == null) {
            Text("No data for this day. It’s left out of the average.", style = Body, color = Subtle)
        } else {
            val row = records[selected]!!
            Text("${duration(row.observedSeconds)} connected · " +
                if (row.adequate(mask)) "Included in average" else "Outside average",
                style = Small, color = Subtle)
            Gap(12)
            Stats(day)
            Gap(6)
            Breakdown(day)
            if (day.correction != 0) Text("Manual adjustment  ${day.correction.signed()}", style = Small, color = Subtle)
        }
        Gap(20)
        Text("Weekly review", style = Heading)
        Gap(8)
        Text(if (review == null) "Track seven complete days with the same sources for a goal suggestion."
            else "Try ${review.first.visits()} per day, 90% of your median. Set your goal in Limits." +
                (review.second?.let { " Viewing time changed by ${it.signed()} min from the previous week." } ?: ""),
            style = Body, color = Subtle)
    }
}
