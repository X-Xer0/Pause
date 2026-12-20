@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package dev.pause.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pause.app.R
import dev.pause.app.Source

val Night = Color(0xFF111014)
val Panel = Color(0xFF211F25)
val Raised = Color(0xFF302C32)
val Hairline = Color(0xFF37333A)
val Cream = Color(0xFFFFF7EC)
val Subtle = Color(0xFFBEB6B9)
val Peach = Color(0xFFFFB57E)
val Mint = Color(0xFF93D7C5)
val Coral = Color(0xFFFF857C)
val Cocoa = Color(0xFF331B10)

val Source.tint get() = when (this) {
    Source.Instagram -> Peach
    Source.Chrome -> Mint
    Source.YouTube -> Coral
}

private val Manrope = FontFamily(
    Font(R.font.manrope, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.manrope, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(720))),
)
val Title = TextStyle(Manrope, FontWeight.Bold, 30, 37, -1f)
val Heading = TextStyle(Manrope, FontWeight.Bold, 18, 25, -0.4f)
val Body = TextStyle(Manrope, FontWeight.Medium, 15, 22)
val Strong = Body.copy(fontWeight = FontWeight.Bold)
val Small = TextStyle(Manrope, FontWeight.Medium, 13, 19)
val Label = Small.copy(fontWeight = FontWeight.Bold)

private fun TextStyle(font: FontFamily, weight: FontWeight, size: Int, height: Int, spacing: Float = 0f) =
    TextStyle(fontFamily = font, fontSize = size.sp, lineHeight = height.sp, fontWeight = weight,
        letterSpacing = spacing.sp, fontFeatureSettings = "tnum")

private val colors = darkColorScheme(
    background = Night, surface = Night, onBackground = Cream, onSurface = Cream, onSurfaceVariant = Subtle,
    primary = Peach, onPrimary = Cocoa, secondary = Mint, outline = Subtle, outlineVariant = Hairline,
    surfaceContainer = Panel, surfaceContainerHigh = Raised, primaryContainer = Raised,
)

@Composable
fun PauseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = Typography(
        bodyLarge = Body, bodyMedium = Body, bodySmall = Small, titleLarge = Heading,
        labelLarge = Strong, labelMedium = Label,
    )) {
        Surface(color = Night, modifier = Modifier.fillMaxSize(), content = content)
    }
}

// All icon paths share a 24-unit grid and round terminals.
enum class Mark(val data: String) {
    Sun("M2 15H22 M6 18.5H18 M10 22H14 M5 13A7 7 0 0 1 19 13 M12 1V3 M3.5 4.2L5 5.7 M20.5 4.2L19 5.7 M1 10L2.4 10.4 M23 10L21.6 10.4 M10.5 10V12.8 M13.5 10V12.8"),
    Week("M4 20V13 M9.3 20V7 M14.7 20V11 M20 20V3"),
    Target("M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12 M17 12A5 5 0 1 1 7 12A5 5 0 1 1 17 12 M12 12h.1"),
    Settings("M3 7H7 M13 7H21 M3 17H12 M18 17H21 M13 7a3 3 0 1 1-6 0a3 3 0 1 1 6 0 M18 17a3 3 0 1 1-6 0a3 3 0 1 1 6 0"),
    Instagram("M8 3H16Q21 3 21 8V16Q21 21 16 21H8Q3 21 3 16V8Q3 3 8 3Z M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0 M17 7h.15"),
    Chrome("M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12 M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0M12 8H21 M8.5 14L4 6 M15.5 14L11 22"),
    YouTube("M2.4 8.3Q2.7 5.7 5.5 5.4Q12 4.7 18.5 5.4Q21.3 5.7 21.6 8.3Q22.2 12 21.6 15.7Q21.3 18.3 18.5 18.6Q12 19.3 5.5 18.6Q2.7 18.3 2.4 15.7Q1.8 12 2.4 8.3Z M10 9L15 12L10 15Z"),
    Clock("M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12 M12 6V12L16 14.5"),
    Timer("M20.5 13.5A8.5 8.5 0 1 1 3.5 13.5A8.5 8.5 0 1 1 20.5 13.5 M10 1.8H14 M12 13.5L15.5 10 M18 7L20 5"),
    Edit("M4 16L16.8 3.2Q18.2 1.8 19.7 3.3L20.7 4.3Q22.2 5.8 20.8 7.2L8 20L3 21Z M14.5 5.5L18.5 9.5"),
    Arrow("M3 12H21 M14 5L21 12L14 19"), Back("M21 12H3 M10 5L3 12L10 19"),
    Right("M9 6L15 12L9 18"), Down("M6 9L12 15L18 9"), Up("M12 21V3 M5 10L12 3L19 10"),
    Replay("M4 5V11H10 M4 11A8.5 8.5 0 1 1 5.4 17"),
    Pause("M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12 M9.8 8V16 M14.2 8V16"),
    Check("M4 12L10 18L20 6"), Plus("M5 12H19 M12 5V19"), Minus("M5 12H19"),
    Moon("M21 14A10 10 0 0 1 10 3A9.5 9.5 0 1 0 21 14Z"),
    Play("M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12 M10 8L16 12L10 16Z"),
    Shield("M12 2Q17 5 21 5V11Q21 18 12 22Q3 18 3 11V5Q7 5 12 2Z M8.5 12L11 14.5L16 9"),
    Feed("M8 2H16Q19 2 19 5V19Q19 22 16 22H8Q5 22 5 19V5Q5 2 8 2Z M9 11L12 8L15 11 M12 8V16"),
}

val Source.mark get() = when (this) {
    Source.Instagram -> Mark.Instagram
    Source.Chrome -> Mark.Chrome
    Source.YouTube -> Mark.YouTube
}

@Composable
fun Symbol(mark: Mark, color: Color = Cream, size: Int = 22, weight: Float = 1.8f) {
    val path = remember(mark) { PathParser().parsePathString(mark.data).toPath() }
    Canvas(Modifier.size(size.dp)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(weight, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Symbol(Mark.Sun, Peach, 29, 1.55f)
        Text("Pause", style = Title.copy(fontSize = 24.sp, lineHeight = 32.sp))
    }
}

@Composable
fun Action(text: String, modifier: Modifier = Modifier, icon: Mark? = null, primary: Boolean = true,
           enabled: Boolean = true, onClick: () -> Unit) {
    val ink = when {
        !enabled -> Subtle
        primary -> Cocoa
        else -> Cream
    }
    val bg = if (primary && enabled) Brush.verticalGradient(listOf(Color(0xFFFFCD99), Peach))
        else SolidColor(Raised)
    Row(modifier.fillMaxWidth().heightIn(min = 54.dp).clip(CircleShape).background(bg)
        .clickable(enabled, role = Role.Button, onClick = onClick).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f, fill = false), color = ink, style = Strong, textAlign = TextAlign.Center)
        if (icon != null) Symbol(icon, ink, 19, 2f)
    }
}

@Composable
fun RoundButton(icon: Mark, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(Panel)
        .semantics { contentDescription = label }
        .clickable(enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Symbol(icon, if (enabled) Cream else Subtle.copy(alpha = 0.4f))
    }
}

@Composable
fun Link(text: String, icon: Mark? = null, onClick: () -> Unit) {
    Row(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (icon != null) Symbol(icon, Peach, 16)
        Text(text, style = Label, color = Peach)
    }
}

@Composable
fun Gap(height: Int = 16) = Spacer(Modifier.height(height.dp))

@Composable
fun Section(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Panel), content = content)
}

@Composable
fun Page(title: String, intro: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Gap(24)
        Text(title, style = Title)
        Gap(6)
        Text(intro, style = Body, color = Subtle)
        Gap(24)
        content()
        Gap(24)
    }
}
