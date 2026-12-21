package dev.pause.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pause.app.Counter
import dev.pause.app.Mode
import kotlin.math.*
import kotlin.random.Random

private data class Sky(
    val top: Color, val dusk: Color, val glow: Color, val light: Color,
    val peaks: Color, val hills: Color, val forest: Color,
)

private val skies = listOf(
    Sky(Night, Color(0xFF514477), Color(0xFFF47D80), Color(0xFFFFCE85),
        Color(0xFFC46578), Color(0xFF774568), Color(0xFF322847)),
    Sky(Color(0xFF101C38), Color(0xFF225B80), Color(0xFF60B9BD), Color(0xFFFFE5A3),
        Color(0xFF599197), Color(0xFF315F7A), Color(0xFF1D354E)),
    Sky(Color(0xFF1A1538), Color(0xFF644AA6), Color(0xFFCF85DA), Color(0xFFFFBF9F),
        Color(0xFFA66FB6), Color(0xFF5A438D), Color(0xFF332957)),
    Sky(Color(0xFF271B35), Color(0xFF8B416A), Color(0xFFFF8061), Color(0xFFFFD472),
        Color(0xFFC85956), Color(0xFF813551), Color(0xFF432843)),
)

// Use the width as our unit so the sun and stars stay round at any aspect ratio.
// Isolate the static illustration from the animated gauge on a separate layer.
@Composable
fun Landscape(modifier: Modifier, clip: Int = 0, header: Boolean = false) {
    Canvas(modifier.graphicsLayer { this.clip = true }) {
        if (size.minDimension <= 0f) return@Canvas
        val unit = size.width / 400f
        val h = size.height / unit
        val lake = h * if (header) .185f else .32f
        val horizon = h - lake
        val sky = skies[clip % skies.size]
        val random = Random(232 + clip)
        val x = if (header) 200f else listOf(222f, 158f, 252f, 186f)[clip % 4]
        val radius = if (header) min(24f, h * .063f) else min(55f, h * .135f)
        val sun = Offset(x, horizon - if (header) radius * .22f else horizon * .42f)
        val gold = Color(0xFFFFF0BC)
        scale(unit, unit, Offset.Zero) {
            drawRect(Brush.verticalGradient(0f to sky.top, (if (header) .24f else 0f) to sky.top,
                (if (header) .66f else .45f) to sky.dusk, .88f to sky.glow, 1f to sky.light, endY = horizon),
                size = Size(400f, h))
            repeat(125) {
                val px = random.nextFloat() * 400f
                val py = random.nextFloat() * horizon * .82f
                val alpha = if (header && abs(px - 200) < 108) .25f else .76f
                val color = Cream.copy(alpha = random.nextFloat() * alpha)
                val point = Offset(px, py)
                drawCircle(color, .3f + random.nextFloat() * .72f, point)
                if (it % 11 == 0) {
                    drawLine(color, point - Offset(0f, 2.7f), point + Offset(0f, 2.7f), .6f)
                    drawLine(color, point - Offset(2f, 0f), point + Offset(2f, 0f), .6f)
                }
            }
            val glow = radius * if (header) 4.3f else 3.3f
            drawCircle(Brush.radialGradient(listOf(gold.copy(.86f), sky.light.copy(.4f), sky.glow.copy(0f)),
                sun, glow), glow, sun)
            drawCircle(Brush.verticalGradient(listOf(Cream, gold), sun.y - radius, sun.y + radius), radius, sun)
            if (header) {
                // Preserve contrast under the remaining count even on a short display.
                val center = Offset(200f, h * .585f)
                drawCircle(Brush.radialGradient(listOf(Night.copy(.63f), Night.copy(.44f), Night.copy(0f)),
                    center, h * .22f), h * .22f, center)
            }
            repeat(28) {
                val start = random.nextFloat() * 400
                val cy = horizon * (.71f + .28f * random.nextFloat())
                val length = 12 + 68 * random.nextFloat()
                if (header && start < 275 && start + length > 125) return@repeat
                drawOval(gold.copy(alpha = .09f + .12f * random.nextFloat()), Offset(start, cy),
                    Size(length, .5f + random.nextFloat() * 1.8f))
            }
            if (!header) {
                val birds = if (x > 200) 75f else 269f
                listOf(0f to 0f, 29f to -16f, 51f to 5f).forEachIndexed { index, (dx, dy) ->
                    translate(birds + dx, sun.y * .86f + dy) {
                        scale(1.15f - index * .18f, pivot = Offset.Zero) {
                            val wings = Path().apply {
                                quadraticTo(7f, 0f, 10f, 5f)
                                quadraticTo(14f, 0f, 20f, -1f)
                            }
                            drawPath(wings, sky.forest, style = Stroke(2f, cap = StrokeCap.Round))
                        }
                    }
                }
            }
            translate(0f, horizon) {
                scale(1f, min(1.8f, horizon / if (header) 340f else 245f), Offset.Zero) {
                    ridge(sky.peaks, 0f,-80f, 42f,-56f, 63f,-62f, 83f,-48f, 99f,-51f,
                        114f,-38f, 131f,-33f, 148f,-21f, 159f,-23f, 194f,-3f, 202f,0f, 228f,-10f,
                        254f,-31f, 268f,-28f, 299f,-54f, 318f,-46f, 332f,-62f, 347f,-67f, 375f,-94f, 400f,-72f)
                    ridge(sky.hills, 0f,-71f, 28f,-81f, 57f,-56f, 78f,-49f, 96f,-33f, 120f,-29f,
                        156f,-11f, 177f,-7f, 191f,0f, 207f,0f, 243f,-10f, 272f,-29f, 284f,-25f,
                        315f,-41f, 337f,-44f, 361f,-65f, 373f,-61f, 400f,-80f)
                    ridge(sky.forest, 0f,-54f, 42f,-38f, 92f,-19f, 119f,-15f, 172f,0f,
                        228f,0f, 271f,-11f, 301f,-16f, 354f,-40f, 400f,-52f)
                }
            }
            drawRect(Brush.verticalGradient(0f to sky.light, .24f to sky.glow, .67f to sky.hills,
                1f to Night, startY = horizon, endY = h), Offset(0f, horizon), Size(400f, lake))
            repeat(225) {
                val k = random.nextFloat()
                val spread = if (it % 3 == 0) 400f else radius * (1.3f + k)
                val px = x + (random.nextFloat() - .5f) * spread
                val py = horizon + lake * k
                drawLine(gold.copy(alpha = (.26f + .74f * random.nextFloat()) * (1 - k)),
                    Offset(px - 5f, py), Offset(px + 16f * random.nextFloat(), py), .4f + 1.8f * random.nextFloat())
            }
            for (side in listOf(1f, -1f)) {
                translate(if (side > 0) 0f else 400f, horizon) {
                    scale(side, 1f, Offset.Zero) {
                        val reach = if (side > 0) 122f else 105f
                        val depth = min(h * .25f, 120f)
                        // Silhouettes grow taller and more widely spaced in the foreground.
                        for (i in 0..1) {
                            val width = reach * if (i == 0) 1.2f else .84f
                            val slope = if (i == 0) .39f else .32f
                            val bottom = lake * if (i == 0) .045f else .19f
                            val ink = if (i == 0) lerp(sky.forest, Night, .42f) else Night
                            val land = Path().apply {
                                moveTo(0f, -depth * slope)
                                quadraticTo(width * .6f, bottom, width, bottom)
                                lineTo(0f, bottom + lake * .08f)
                                close()
                            }
                            drawPath(land, ink)
                            repeat(100) {
                                val f = random.nextFloat()
                                val taper = 1f - f
                                pine(width * f, bottom - (depth * slope + bottom) * taper * taper * .85f,
                                    depth * (.08f + random.nextFloat() * if (i == 0) .26f else .72f) * taper, ink)
                            }
                        }
                        val bend = if (side > 0) .46f else .61f
                        val bank = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(reach * .35f, lake * .23f)
                            lineTo(reach * .21f, lake * .26f)
                            quadraticTo(reach, lake * (bend - .09f), reach * 1.21f, lake * bend)
                            lineTo(reach * .76f, lake * (bend + .06f))
                            quadraticTo(145f, lake * .72f, 205f, lake)
                            lineTo(0f, lake)
                            close()
                        }
                        drawPath(bank, Night)
                    }
                }
            }
            drawRect(Brush.verticalGradient(listOf(Night.copy(0f), Night), horizon + lake * .28f, h),
                Offset(0f, horizon), Size(400f, lake))
        }
    }
}

private fun DrawScope.ridge(color: Color, vararg points: Float) {
    val path = Path().apply {
        moveTo(0f, 0f)
        for (i in points.indices step 2) lineTo(points[i], points[i + 1])
        lineTo(400f, 0f)
        close()
    }
    drawPath(path, Brush.verticalGradient(listOf(color, lerp(color, Coral, .16f)), -80f, 0f))
}

private fun DrawScope.pine(x: Float, y: Float, height: Float, color: Color) {
    val tree = Path().apply {
        moveTo(x, y - height)
        for (i in 1..5) {
            lineTo(x + height * .032f * i, y - height * (5 - i) / 6)
            lineTo(x + height * .012f * i, y - height * (5 - i) / 6)
        }
        lineTo(x, y + 1f)
        for (i in 5 downTo 1) {
            lineTo(x - height * .012f * i, y - height * (5 - i) / 6)
            lineTo(x - height * .032f * i, y - height * (5 - i) / 6)
        }
        close()
    }
    drawPath(tree, color)
}

@Composable
fun SunriseCounter(counter: Counter, modifier: Modifier) {
    val total = counter.today.total
    val hasGoal = counter.limits.mode != Mode.Count
    val goal = counter.limits.goal
    val description = when {
        !hasGoal -> "${total.visitUnit()} today"
        total >= goal -> "Daily limit reached"
        else -> "${goal - total} of $goal left"
    }
    val reduced = LocalReducedMotion.current
    val target = if (goal == 0) 1f else (total.toFloat() / goal).coerceIn(0f, 1f)
    val progress = remember { Animatable(if (reduced) target else 0f) }
    LaunchedEffect(target, reduced, hasGoal) {
        if (reduced || !hasGoal) progress.snapTo(target)
        else progress.animateTo(target, tween(720, easing = FastOutSlowInEasing))
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        Landscape(Modifier.fillMaxSize(), header = true)
        val radius = minOf(maxHeight * .294f, maxWidth * .345f)
        val centerY = maxHeight * .49f
        Canvas(Modifier.fillMaxSize()) {
            val r = radius.toPx()
            val center = Offset(size.width / 2f, centerY.toPx())
            fun point(index: Float, distance: Float): Offset {
                val radians = Math.toRadians(150.0 + 240 * index)
                return center + Offset(cos(radians).toFloat(), sin(radians).toFloat()) * distance
            }
            for (i in 0..60) {
                val t = i / 60f
                val major = i % 5 == 0
                val ink = if (hasGoal && t <= progress.value) Peach else Cream.copy(if (major) .65f else .28f)
                drawLine(ink, point(t, r * 1.07f), point(t, r * if (major) 1.14f else 1.1f),
                    if (major) 1.6.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
            }
            if (hasGoal) {
                val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                val start = center - Offset(r, r)
                val size = Size(2 * r, 2 * r)
                drawArc(Cream.copy(.18f), 150f, 240f, false, start, size, style = stroke)
                drawArc(Brush.horizontalGradient(listOf(Coral, Peach, Color(0xFFFFE9A1)), start.x, start.x + r * 2),
                    150f, 240f * progress.value, false, start, size, style = stroke)
                val end = point(progress.value, r)
                drawCircle(Peach.copy(.2f), 12.dp.toPx(), end)
                drawCircle(Cream, 6.dp.toPx(), end)
            }
        }
        val density = LocalDensity.current
        val fontSize = with(density) {
            (radius * min(.84f, 2.45f / total.toString().length)).toSp()
        }
        Column(Modifier.offset(y = centerY - maxHeight / 2).clearAndSetSemantics {
            contentDescription = "Today, ${total.visits()}" + if (hasGoal) ", $description" else ""
        }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (hasGoal) "TODAY" else "REELS & SHORTS", Modifier.offset(y = radius * .06f), style = Label.copy(letterSpacing = 2.sp), color = Peach)
            RollingNumber(total, Title.copy(fontSize = fontSize, lineHeight = fontSize * 1.08,
                letterSpacing = fontSize * -.055))
            Text(description, Modifier.offset(y = -radius * .115f), style = Strong)
        }
    }
}
