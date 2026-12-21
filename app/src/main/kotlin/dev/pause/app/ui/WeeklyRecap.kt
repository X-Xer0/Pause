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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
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

private val colors = listOf(Peach, Mint, Lilac, Coral)
private val calendarDay = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

@Composable
fun RecapLink(open: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Peach)
        .clickable(role = Role.Button, onClick = open)) {
        RecordArt(Modifier.matchParentSize())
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
            Link("Close", Mark.Close, onClick = close)
        }
        HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f)) { page ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp).clip(RoundedCornerShape(30.dp))
                .background(Brush.verticalGradient(listOf(lerp(colors[page], Cream, .44f), colors[page])))) {
                val artHeight = maxHeight * .32f
                val bodyHeight = maxHeight - artHeight
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)) {
                    Column(Modifier.fillMaxWidth().heightIn(min = bodyHeight).padding(start = 24.dp, top = 24.dp, end = 24.dp)) {
                        val end = history.date
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Symbol(Mark.Sun, Night, 23)
                                Text("Pause", style = Heading, color = Night)
                            }
                            Text("${end.minusDays(6).format(calendarDay)} – ${end.format(calendarDay)}",
                                color = Night, style = Label)
                        }
                        Gap(22)
                        Spacer(Modifier.weight(1f))
                        when (page) {
                            0 -> {
                                Headline("This week")
                                BigNumber(recap.total.toString())
                                Headline(recap.total.visitUnit())
                                Gap()
                                Note("Reels and Shorts across ${recap.daysRecorded} of 7 days, including partial days.")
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
                    }
                    SunsetPrint(Modifier.fillMaxWidth().height(artHeight), page)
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
        "  ·  ${peak.visits()}")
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
        text.length < 4 -> 102
        text.length < 7 -> 60
        else -> 44
    }
    Text(text, style = Title.copy(fontSize = size.sp, lineHeight = (size + 8).sp, letterSpacing = (-2).sp),
        color = Night)
}

// Grooves radiate out from the corner, leaving the middle clear for the story.
@Composable
private fun RecordArt(modifier: Modifier) {
    Canvas(modifier) {
        val unit = size.width / 100f
        val center = Offset(size.width * .92f, size.height / 2)
        val ink = Night.copy(alpha = .20f)
        repeat(10) {
            drawCircle(ink, unit * (9 + 2.3f * it), center, style = Stroke(unit * .7f))
        }
        for (side in listOf(-1, 1)) {
            val x = center.x + side * unit * 1.45f
            drawLine(Night, Offset(x, center.y - unit * 2.4f), Offset(x, center.y + unit * 2.4f),
                unit * 1.9f, StrokeCap.Round)
        }
    }
}

// Each story has its own palette and sun position. The ridges share the counter’s horizon.
@Composable
private fun SunsetPrint(modifier: Modifier, page: Int) {
    Canvas(modifier) {
        val unit = size.width / 400f
        val sun = Offset(size.width * listOf(.64f, .38f, .72f, .52f)[page], size.height * .55f)
        val radius = minOf(size.height * .37f, size.width * .19f)
        repeat(4) {
            drawCircle(Cream.copy(.38f), radius * (1.1f + it * .14f), sun, style = Stroke(unit * 1.3f))
        }
        drawCircle(Cream, radius, sun)
        scale(unit, size.height / 180f, Offset.Zero) {
            fun hills(tint: Float, vararg points: Float) {
                val ridge = Path().apply {
                    moveTo(0f, 180f)
                    for (i in points.indices step 2) lineTo(points[i], points[i + 1])
                    lineTo(400f, 180f)
                    close()
                }
                drawPath(ridge, lerp(colors[page], Night, tint))
            }
            hills(.24f, 0f,65f, 44f,48f, 100f,91f, 150f,68f, 222f,103f, 258f,95f, 310f,111f,
                365f,64f, 400f,82f)
            hills(.48f, 0f,72f, 41f,86f, 79f,76f, 127f,105f, 168f,97f, 240f,125f, 279f,121f,
                326f,98f, 350f,91f, 400f,63f)
            hills(.72f, 0f,111f, 67f,105f, 138f,130f, 196f,124f, 258f,149f, 314f,131f, 400f,86f)
            hills(.91f, 0f,103f, 88f,133f, 180f,145f, 217f,162f, 289f,152f, 361f,136f, 400f,131f)
        }
    }
}
