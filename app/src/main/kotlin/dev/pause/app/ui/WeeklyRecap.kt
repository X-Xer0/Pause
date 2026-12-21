package dev.pause.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pause.app.History
import dev.pause.app.Recap
import dev.pause.app.recap
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val colors = listOf(Peach, Mint, Color(0xFFC6B7FF), Coral)
private val calendarDay = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

@Composable
fun RecapLink(open: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Peach)
        .clickable(role = Role.Button, onClick = open)) {
        RecordArt(Modifier.matchParentSize(), 0)
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Symbol(Mark.Play, Night, 26)
            Text("Play weekly recap", style = Heading, color = Night)
        }
    }
}

@Composable
fun WeeklyRecap(history: History, reducedMotion: Boolean, close: () -> Unit) {
    val recap = remember(history) { history.recap() }
    val pager = rememberPagerState { colors.size }
    val scope = rememberCoroutineScope()
    val step = pager.currentPage
    fun go(page: Int) {
        scope.launch {
            if (reducedMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page)
        }
    }
    BackHandler(onBack = close)
    Column(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            colors.forEachIndexed { index, color ->
                Spacer(Modifier.weight(1f).height(4.dp).background(if (index <= step) color else Raised, CircleShape))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Weekly recap  ·  ${step + 1} of 4", style = Strong)
            Link("Close", onClick = close)
        }
        HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f)) { page ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp).clip(RoundedCornerShape(30.dp))
                .background(colors[page])) {
                RecordArt(Modifier.matchParentSize(), page)
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(24.dp)) {
                    val end = history.date
                    Text("${end.minusDays(6).format(calendarDay)} – ${end.format(calendarDay)}",
                        color = Night, style = Label)
                    Gap(42)
                    Spacer(Modifier.weight(1f))
                    when (page) {
                        0 -> {
                            Headline("Your week in scrolls")
                            BigNumber(recap.total.toString())
                            Headline(if (recap.total == 1) "visit" else "visits")
                            Gap()
                            Note("Reels and Shorts · ${recap.daysRecorded} of 7 days recorded. " +
                                "Partial days are included.")
                            if (recap.correction != 0) Note("Manual adjustment  ${recap.correction.signed()}")
                        }
                        1 -> {
                            Headline("Time in the feed")
                            BigNumber(duration(recap.seconds))
                            Note("Estimated viewing time")
                            Gap(28)
                            Headline(duration(recap.longestSeconds))
                            Note("Longest session")
                        }
                        2 -> SourcesStory(recap)
                        3 -> DailyStory(recap, end)
                    }
                    Spacer(Modifier.weight(1f))
                    Gap(24)
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Symbol(Mark.Sun, Night, 24)
                        Text("Pause", style = Strong, color = Night)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundButton(Mark.Back, "Previous story", step > 0) { go(step - 1) }
            val last = step == colors.lastIndex
            Action(if (last) "Back to week" else "Next", Modifier.weight(1f), if (last) Mark.Check else Mark.Arrow) {
                if (last) close() else go(step + 1)
            }
        }
    }
}

@Composable
private fun SourcesStory(recap: Recap) {
    Headline("Your mix")
    Gap(12)
    if (recap.ranking.isEmpty()) {
        Note("No automatic detections this week. Manual adjustments stay separate.")
        return
    }
    Note("Detected visits by source")
    Gap(20)
    recap.ranking.forEach { (source, count) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Symbol(source.mark, Night)
            Text(source.title, Modifier.weight(1f), style = Strong, color = Night)
            Text(count.toString(), style = Heading, color = Night)
        }
        Gap(6)
        Box(Modifier.fillMaxWidth().height(10.dp).background(Night.copy(alpha = .13f), CircleShape)) {
            Spacer(Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / recap.ranking.first().second)
                .background(Night, CircleShape))
        }
        Gap(20)
    }
}

@Composable
private fun DailyStory(recap: Recap, end: LocalDate) {
    val peak = recap.days.filterNotNull().maxOrNull() ?: 0
    Headline(if (peak > 0) "Most visits" else "Day by day")
    Gap(8)
    if (peak > 0) Note(recap.peakDates.joinToString(", ") { it.format(weekday) } +
        "  ·  $peak " + if (peak == 1) "visit" else "visits")
    Gap(28)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        recap.days.forEachIndexed { index, count ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(count?.toString() ?: "–", style = Label, color = Night)
                Gap(6)
                Spacer(Modifier.width(18.dp).height((4 + (count ?: 0) * 92f / peak.coerceAtLeast(1)).dp)
                    .background(if (count == null) Night.copy(alpha = .18f) else Night, CircleShape))
                Gap(6)
                Text(end.minusDays(6L - index).format(weekday), style = Label, color = Night)
            }
        }
    }
    if (recap.daysRecorded < 7) {
        Gap(18)
        Note("A dash means Pause has no data for that day.")
    }
}

@Composable
private fun Headline(text: String) = Text(text, Modifier.semantics { heading() }, style = Title, color = Night)

@Composable
private fun Note(text: String) = Text(text, style = Body, color = Night)

@Composable
private fun BigNumber(text: String) {
    val size = when {
        text.length < 4 -> 90
        text.length < 7 -> 62
        else -> 44
    }
    Text(text, style = Title.copy(fontSize = size.sp, lineHeight = (size + 8).sp, letterSpacing = (-2).sp),
        color = Night)
}

// Grooves radiate out from the corner, leaving the middle clear for the story.
@Composable
private fun RecordArt(modifier: Modifier, page: Int) {
    Canvas(modifier) {
        val unit = size.width / 100f
        val center = Offset(size.width * .89f, minOf(size.height / 2, unit * 12))
        val ink = Night.copy(alpha = .20f)
        repeat(10) {
            drawCircle(ink, unit * (9 + 2.3f * it), center, style = Stroke(unit * .7f))
        }
        rotate(25f + page * 35f, center) {
            for (side in listOf(-1, 1)) {
                val x = center.x + side * unit * 2f
                drawLine(Night, Offset(x, center.y - unit * 4f), Offset(x, center.y + unit * 4f), unit * 2.5f)
            }
        }
    }
}
