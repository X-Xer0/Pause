package dev.pause.app.ui

import android.app.TimePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pause.app.*
import dev.pause.app.service.supportsOverlays
import dev.pause.app.widget.TodayWidget
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, dismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = Panel,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Text(title, style = Title, modifier = Modifier.semantics { heading() })
            Gap(12)
            content()
            Gap(24)
        }
    }
}

@Composable
fun Stepper(value: Int, unit: String, max: Int, onValue: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Mark.Minus, "Decrease $unit", value > 0) { onValue(value - 1) }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally) {
            RollingNumber(value, Title.copy(fontSize = 52.sp, lineHeight = 62.sp), Peach)
            Text(unit, style = Small, color = Subtle)
        }
        RoundButton(Mark.Plus, "Increase $unit", value < max) { onValue(value + 1) }
    }
}

@Composable
fun LimitsScreen(counter: Counter, onSave: (Limits) -> Unit) {
    var draft by rememberSaveable(counter.limits) { mutableStateOf(counter.limits) }
    val quietValid = !draft.quiet || draft.start != draft.end
    Page("Daily limits", "One goal for Reels and Shorts combined.") {
        Section {
            Column(Modifier.background(Brush.verticalGradient(listOf(Peach.copy(.065f), Panel)))
                .padding(horizontal = 20.dp, vertical = 16.dp)) {
                Stepper(draft.goal, "${draft.goal.visitUnit()} per day", 10000) { draft = draft.copy(goal = it) }
                Slider(value = draft.goal.toFloat(), valueRange = 0f..maxOf(150f, draft.goal.toFloat()), onValueChange = {
                    draft = draft.copy(goal = it.roundToInt())
                }, modifier = Modifier.semantics { contentDescription = "Daily goal" })
                Text(when {
                    draft.mode == Mode.Count -> "Daily limit off"
                    draft.goal == 0 -> "Applies as soon as you open the viewer"
                    draft.goal <= counter.today.total -> "You’ve reached this limit today"
                    else -> "${draft.goal - counter.today.total} left today"
                }, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = Label, color = Peach)
            }
        }
        Gap(20)
        if (!supportsOverlays) {
            Section {
                Toggle("Show goal on Today", "Live badges and breaks need Android 5.1 or later.",
                    Mark.Target, draft.mode != Mode.Count) {
                    draft = draft.copy(mode = if (it) Mode.Remind else Mode.Count)
                }
            }
            Gap()
            Action("Save limits", icon = Mark.Check) { onSave(draft) }
            return@Page
        }
        Text("When you reach your limit", style = Heading)
        Gap(12)
        Section(Modifier.selectableGroup()) {
            Mode.entries.forEachIndexed { i, mode ->
                if (i > 0) HorizontalDivider(color = Hairline)
                val selected = draft.mode == mode
                val tint by animateColorAsState(if (selected) Peach.copy(.07f) else Panel,
                    tween(motionDuration(180)), label = "Limit mode")
                Option(mode.title, mode.detail, Modifier.background(tint)
                    .selectable(selected, role = Role.RadioButton) { draft = draft.copy(mode = mode) },
                    listOf(Mark.Week, Mark.Bell, Mark.Pause)[i], selected) {
                    RadioButton(selected, onClick = null)
                }
            }
        }
        Gap(20)
        Text("Scheduled breaks", style = Heading)
        Gap(12)
        Section(Modifier.animateContentSize(tween(motionDuration(220)))) {
            Toggle("Quiet hours", "Use your phone’s local time.", Mark.Moon, draft.quiet) {
                draft = draft.copy(quiet = it)
            }
            if (draft.quiet) {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeField("Start", draft.start) { draft = draft.copy(start = it) }
                    TimeField("End", draft.end) { draft = draft.copy(end = it) }
                }
                Gap(16)
            }
            HorizontalDivider(color = Hairline)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(Mark.Timer, Lilac)
                    Text("Session break", Modifier.weight(1f), style = Strong)
                    Text(if (draft.breakMinutes == 0) "Off" else "${draft.breakMinutes} min", style = Label, color = Peach)
                }
                Slider(draft.breakMinutes.toFloat(), { draft = draft.copy(breakMinutes = it.roundToInt()) },
                    valueRange = 0f..120f, steps = 23, modifier = Modifier.semantics { contentDescription = "Minutes per session" })
            }
        }
        Gap(14)
        Text(if (quietValid) "Pause can only cover players you verify in Settings. Other players get a badge reminder."
            else "Choose different start and end times.", style = Small, color = if (quietValid) Subtle else Coral)
        Gap()
        Action("Save limits", enabled = quietValid, icon = Mark.Check) { onSave(draft) }
    }
}

@Composable
private fun RowScope.TimeField(label: String, time: Int, change: (Int) -> Unit) {
    val context = LocalContext.current
    val formatted = String.format(Locale.ENGLISH, "%02d:%02d", time / 60, time % 60)
    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Raised)
        .clickable(role = Role.Button) {
            TimePickerDialog(context, { _, hour, minute -> change(hour * 60 + minute) },
                time / 60, time % 60, true).show()
        }.padding(12.dp)) {
        Text(label, style = Small, color = Subtle)
        Text(formatted, style = Heading, color = Peach)
    }
}

@Composable
fun Option(title: String, description: String, modifier: Modifier = Modifier, icon: Mark,
           active: Boolean = true, trailing: @Composable () -> Unit = { Symbol(Mark.Right, Subtle) }) {
    Row(modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val source = Source.entries.find { it.mark == icon }
        IconTile(icon, source?.tint ?: when {
            icon == Mark.Trash -> Coral
            !active -> Subtle
            icon == Mark.Moon || icon == Mark.Motion -> Lilac
            icon == Mark.Widget || icon == Mark.Export -> Mint
            else -> Peach
        })
        Column(Modifier.weight(1f)) {
            Text(title, style = Strong, color = if (icon == Mark.Trash) Coral else Cream)
            Text(description, style = Small, color = Subtle)
        }
        trailing()
    }
}

@Composable
private fun Toggle(title: String, caption: String, mark: Mark, checked: Boolean, onChange: (Boolean) -> Unit) {
    Option(title, caption, Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
        mark, checked) { Switch(checked, onCheckedChange = null) }
}

@Composable
fun Sources(chosen: Set<Source>, onChange: (Set<Source>) -> Unit) {
    Section {
        for (s in Source.entries) {
            if (s != Source.entries.first()) HorizontalDivider(color = Hairline)
            Toggle(s.title, s.detail, s.mark, s in chosen) { onChange(if (it) chosen + s else chosen - s) }
        }
    }
    if (chosen.isEmpty()) {
        Gap(8)
        Text("Choose at least one source.", style = Small, color = Peach)
    }
}

private val Corner.alignment get() = when (this) {
    Corner.TopLeft -> Alignment.TopStart
    Corner.TopRight -> Alignment.TopEnd
    Corner.BottomLeft -> Alignment.BottomStart
    Corner.BottomRight -> Alignment.BottomEnd
}

@Composable
fun Settings(counter: Counter, onChange: (Counter) -> Unit, onTour: () -> Unit, export: () -> Unit, reset: () -> Unit) {
    var showSources by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    Page("Settings", "Your data stays on this phone unless you export it.") {
        Section {
            Toggle("Counting", if (counter.tracking) "Requires Android Accessibility." else "Paused across all sources.",
                Mark.Pause, counter.tracking) { if (it && !counter.consent) onTour() else onChange(counter.copy(tracking = it)) }
            HorizontalDivider(color = Hairline)
            Option("Sources", "${counter.sources.size} of 3 enabled", Modifier.clickable { showSources = true }, Mark.Feed)
            HorizontalDivider(color = Hairline)
            val context = LocalContext.current
            Option("Add home screen widget", "Show today’s count on your launcher.",
                Modifier.clickable { TodayWidget.pin(context) }, Mark.Widget)
            HorizontalDivider(color = Hairline)
            Toggle("Reduce motion", "Skip counter and screen transitions.", Mark.Motion, counter.reducedMotion) {
                onChange(counter.copy(reducedMotion = it))
            }
        }
        if (supportsOverlays) {
            Gap(24)
            Text("Counter badge", style = Heading)
            Gap(12)
            BadgeSettings(counter, onChange)
        }
        Gap(24)
        Text("Viewer checks", style = Heading)
        Gap(8)
        Text(if (supportsOverlays) "Only enable interruptions after checking counts and ordinary screens on your phone. Recheck after updates. Chrome and mixed feeds stay reminder-only."
            else "On Android 5.0, check Today for your count. Live badges and breaks need Android 5.1 or later.", style = Small, color = Subtle)
        Gap(12)
        Section {
            Option("Check access", "Open setup and test each source.", Modifier.clickable(onClick = onTour), Mark.Play)
            if (counter.consent) {
                Option("Counting help", "Review Accessibility and background settings.", Modifier.clickable { help = true }, Mark.Settings)
            }
            if (supportsOverlays) for (source in counter.sources - Source.Chrome) {
                val verified = source in counter.approved
                if (verified || counter.today.count(source) > (if (source == Source.Instagram) counter.today.inline else 0)) {
                    Toggle(source.title, "I verified this viewer. Allow interruptions.", source.mark, verified) {
                        onChange(counter.copy(approved = if (it) counter.approved + source else counter.approved - source))
                    }
                } else Option(source.title, "Try a full-screen clip today to unlock verification.", icon = source.mark) {}
            }
        }
        Gap(24)
        Text("Privacy", style = Heading)
        Gap(12)
        Section {
            Option("Export CSV", "Save daily summaries to a location you choose.", Modifier.clickable(onClick = export), Mark.Export)
            Option("Erase all data", "Clear counts, settings and consent.", Modifier.clickable { confirmReset = true }, Mark.Trash)
        }
        Gap(24)
        PrivacyNote()
    }
    if (help) CountingHelp { help = false }
    if (showSources) {
        var chosen by rememberSaveable { mutableStateOf(counter.sources) }
        Sheet("Sources", { showSources = false }) {
            PrivacyNote()
            Gap()
            Sources(chosen) { chosen = it }
            Gap()
            Action("Save sources", enabled = chosen.isNotEmpty()) {
                onChange(counter.copy(sources = chosen))
                showSources = false
            }
        }
    }
    if (confirmReset) Sheet("Erase all data?", { confirmReset = false }) {
        Text("This permanently deletes local history and settings. Exported files are separate. Disable Pause in Accessibility to revoke system access.", color = Subtle, style = Body)
        Gap(24)
        Action("Erase everything", destructive = true) { confirmReset = false; reset() }
        Gap(8)
        Action("Cancel", primary = false) { confirmReset = false }
    }
}

@Composable
private fun BadgeSettings(counter: Counter, onChange: (Counter) -> Unit) {
    var badge by rememberSaveable(counter.badge) { mutableStateOf(counter.badge) }
    Section {
        Box(Modifier.fillMaxWidth().height(144.dp).padding(12.dp).clip(RoundedCornerShape(16.dp))) {
            Landscape(Modifier.matchParentSize(), 1)
            val alignment = badge.corner.alignment
            CounterBadge(counter.today.total, badge, Modifier.align(alignment).padding(8.dp))
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Badge position", style = Strong)
            Gap(8)
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Corner.entries.forEach { corner ->
                    val chosen = badge.corner == corner
                    Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (chosen) Peach.copy(.14f) else Raised)
                        .selectable(chosen, role = Role.RadioButton) { badge = badge.copy(corner = corner) }
                        .semantics { contentDescription = corner.name.replace(Regex("(?=[A-Z])"), " ").trim() },
                        contentAlignment = Alignment.Center) {
                        val ink = if (chosen) Peach else Subtle
                        Box(Modifier.size(26.dp, 20.dp).border(1.6.dp, ink, RoundedCornerShape(5.dp)).padding(4.dp)) {
                            Spacer(Modifier.align(corner.alignment).size(8.dp, 4.dp).background(ink, CircleShape))
                        }
                    }
                }
            }
            Gap(18)
            Text("Text size · ${badge.size} sp", style = Label)
            Slider(badge.size.toFloat(), { badge = badge.copy(size = it.roundToInt()) }, valueRange = 12f..24f,
                modifier = Modifier.semantics { contentDescription = "Badge text size" })
            Text("Opacity · ${badge.opacity}%", style = Label)
            Slider(badge.opacity.toFloat(), { badge = badge.copy(opacity = it.roundToInt()) }, valueRange = 40f..100f,
                modifier = Modifier.semantics { contentDescription = "Badge opacity" })
            if (badge != counter.badge) Action("Save badge") { onChange(counter.copy(badge = badge)) }
            Gap(12)
        }
    }
}

@Composable
fun PrivacyNote() {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Symbol(Mark.Shield, Mint, 20)
        Text("About screen access", style = Strong)
    }
    Gap(8)
    Text("Android Accessibility can expose sensitive text and controls, including other sites in Chrome. Pause checks selected apps for player controls and temporary clip markers. Chrome access is browser-wide. Only daily summaries and preferences are saved. No internet access. You can disable Pause in Android Accessibility anytime.",
        style = Small, color = Subtle)
}
