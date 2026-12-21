package dev.pause.app.ui

import androidx.compose.foundation.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.pause.app.*
import dev.pause.app.data.Dashboard
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun Int.signed() = if (this > 0) "+$this" else toString().replace("-", "−")
fun duration(seconds: Int) = if (seconds in 1..59) "${seconds}s" else "${seconds / 60} min"

@Composable
fun Today(state: Dashboard, adjust: (Int?) -> Unit, onFeed: () -> Unit, onSetup: () -> Unit) {
    val counter = state.counter
    var adjusting by rememberSaveable { mutableStateOf(false) }
    val today = counter.today
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val hero = (maxHeight - 376.dp).coerceIn(280.dp, 416.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)) {
            Box {
                SunriseCounter(counter.copy(tracking = state.active), Modifier.fillMaxWidth().height(hero))
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, top = 8.dp, end = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Brand()
                    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape)
                        .clickable(role = Role.Button) { onSetup() }, contentAlignment = Alignment.Center) {
                        Row(Modifier.clip(CircleShape).background(Panel).padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).background(if (state.active) Mint else Peach, CircleShape))
                            Text(state.status, style = Label)
                            Symbol(Mark.Down, Subtle, 14)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                Stats(today)
                Gap(8)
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
            Action(if (state.active) "Check sources" else "Set up counting",
                Modifier.padding(horizontal = 22.dp, vertical = 8.dp), Mark.Arrow, onClick = onSetup)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Link("Try the example feed", Mark.Play, onFeed)
            }
        }
    }
    if (adjusting) Sheet("Adjust today’s count", { adjusting = false }) {
        Text("Keep the original ${today.detected} visits in the breakdown. Adjustments only change your total.",
            style = Body, color = Subtle)
        Gap()
        Stepper(today.total, "visits today", Int.MAX_VALUE) { adjust(it - today.total) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Manual adjustment  ${today.correction.signed()}", Modifier.weight(1f), style = Small)
            if (counter.previousCorrection != null) Link("Undo") { adjust(null) }
        }
        Gap()
        Action("Done") { adjusting = false }
    }
}

@Composable
fun Stats(day: Day) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel)
        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Metric(Mark.Clock, duration(day.seconds), "Est. viewing")
        Box(Modifier.width(1.dp).height(32.dp).background(Hairline))
        Metric(Mark.Timer, duration(day.longestSeconds), "Longest session")
    }
}

@Composable
private fun RowScope.Metric(icon: Mark, value: String, caption: String) {
    Row(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
        Symbol(icon, Peach, 20)
        Column(Modifier.weight(1f, fill = false)) {
            Text(value, style = Heading)
            Text(caption, style = Small, color = Subtle)
        }
    }
}

@Composable
fun Breakdown(day: Day, sources: Set<Source> = Source.entries.toSet()) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp).height(6.dp)
        .clip(CircleShape).background(Panel), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (source in Source.entries) {
            val amount = day.count(source)
            if (amount > 0) Box(Modifier.fillMaxHeight().weight(amount.toFloat()).background(source.tint, CircleShape))
        }
    }
    for (source in Source.entries) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Symbol(source.mark, source.tint, 22)
            Text(source.title, Modifier.weight(1f), style = Body)
            if (source !in sources) Text("Off", style = Small, color = Subtle)
            Text(day.count(source).toString(), style = Strong)
        }
        if (source != Source.entries.last()) HorizontalDivider(color = Panel)
    }
}

@Composable
fun Week(state: Dashboard, openRecap: () -> Unit) {
    val records = state.history.week
    val days = records.map { it?.day }
    val end = state.history.date
    var selected by rememberSaveable { mutableIntStateOf(6) }
    val format = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
    val weekDay = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    val mask = state.counter.sources.mask()
    val tracked = records.filterNotNull().filter { it.adequate(mask) }.map { it.day }
    val review = state.history.review(mask)
    val max = (days.filterNotNull().maxOfOrNull { it.total } ?: 1).coerceAtLeast(1)
    val date = end.minusDays(6L - selected)
    Page("Last 7 days", "${end.minusDays(6).format(format)} – ${end.format(format)}") {
        if (days.any { it != null }) {
            RecapLink(openRecap)
            Gap(16)
        } else {
            Text("Your weekly recap starts with your first recorded day.", style = Body, color = Peach)
            Gap(16)
        }
        Section {
            Column(Modifier.padding(16.dp)) {
                Text("Daily average", style = Small, color = Subtle)
                Text(if (tracked.isEmpty()) "–" else "${tracked.map { it.total }.average().roundToInt()} visits", style = Title)
                Gap(18)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    days.forEachIndexed { index, day ->
                        val name = end.minusDays(6L - index).format(weekDay)
                        val accent = if (selected == index) Peach else Subtle
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .selectable(selected == index, role = Role.Tab) { selected = index }
                            .semantics { contentDescription = "$name, ${day?.let { "${it.total} visits" } ?: "unobserved"}" }
                            .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(day?.total?.toString() ?: "–", style = Label, color = accent)
                            Gap(6)
                            Box(Modifier.width(19.dp).height(94.dp).background(Raised, CircleShape),
                                contentAlignment = Alignment.BottomCenter) {
                                if (day != null) Box(Modifier.fillMaxWidth().height((day.total * 94f / max)
                                    .coerceAtLeast(3f).dp).background(if (selected == index) Peach else Color(0xFF967467), CircleShape))
                            }
                            Gap(8)
                            Text(name, style = Label, color = accent)
                        }
                    }
                }
                Gap(12)
                Text("Average of ${tracked.size} days with 20+ hours connected and matching sources. A dash means no data.", style = Small, color = Subtle)
            }
        }
        Gap(24)
        val day = days[selected]
        Text(if (selected == 6) "Today" else date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH)),
            style = Heading)
        Gap(12)
        if (day == null) {
            Text("No tracking data for this day. It’s left out of the average.", style = Body, color = Subtle)
        } else {
            val row = records[selected]!!
            Text("${duration(row.observedSeconds)} connected · " +
                if (row.adequate(mask)) "Comparable" else "Partial or different sources",
                style = Small, color = Subtle)
            Gap(12)
            Stats(day)
            Gap(12)
            Breakdown(day)
            if (day.correction != 0) Text("Manual adjustment  ${day.correction.signed()}", style = Small, color = Subtle)
        }
        Gap(20)
        Text("Weekly review", style = Heading)
        Gap(8)
        Text(if (review == null) "Track seven full days with the same sources for a goal suggestion."
            else "Suggested goal · ${review.first} per day, based on 90% of your median. Edit it in Limits." +
                (review.second?.let { " Viewing time changed by ${it.signed()} min from the previous week." } ?: ""),
            style = Body, color = Subtle)
    }
}
