package dev.pause.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pause.app.Counter
import dev.pause.app.Mode
import kotlin.math.*
import kotlin.random.Random

private data class Sky(
    val top: Color, val middle: Color, val light: Color, val sun: Color,
    val peaks: Color, val hills: Color, val forest: Color, val shore: Color,
)

private val skies = listOf(
    Sky(Night, Color(0xFF462B3D), Color(0xFFFF946B), Color(0xFFFFE2A0),
        Color(0xFFB75F5D), Color(0xFF743E50), Color(0xFF3A2638), Night),
    Sky(Color(0xFF10192E), Color(0xFF1A5069), Color(0xFF8ED7CB), Color(0xFFFFE7BA),
        Color(0xFF508898), Color(0xFF30576F), Color(0xFF1B314A), Color(0xFF0D1628)),
    Sky(Color(0xFF241B36), Color(0xFF81538C), Color(0xFFFF9D95), Color(0xFFFFE8C3),
        Color(0xFFB06487), Color(0xFF683D70), Color(0xFF38254F), Color(0xFF201937)),
    Sky(Color(0xFF271F2B), Color(0xFF9C4440), Color(0xFFFFB559), Color(0xFFFFE899),
        Color(0xFFC86646), Color(0xFF893B43), Color(0xFF4B2A3A), Color(0xFF231A2A)),
)

// Draw the same lake in a wide, low sunrise and in portrait example clips.
@Composable
fun Landscape(modifier: Modifier, clip: Int = 0, header: Boolean = false) {
    Canvas(modifier) {
        val h = if (header) 360f else 640f
        val sky = skies[clip % skies.size]
        val horizon = if (header) 307f else 390f
        val x = if (header) 200f else listOf(223f, 164f, 249f, 183f)[clip % 4]
        val y = if (header) 303f else 224f + 18 * (clip % 3)
        val random = Random(232 + clip)
        scale(size.width / 400f, size.height / h, Offset.Zero) {
            drawRect(Brush.verticalGradient(
                0f to sky.top, (if (header) .39f else .08f) to sky.top, .69f to sky.middle,
                .84f to (if (header) Color(0xFF6D3844) else lerp(sky.middle, sky.light, .48f)),
                1f to sky.light, endY = horizon
            ), size = Size(400f, h))
            repeat(116) {
                val p = Offset(random.nextFloat() * 400, random.nextFloat() * (horizon - 70))
                drawCircle(Cream.copy(alpha = .12f + random.nextFloat() * .56f),
                    .22f + random.nextFloat() * .67f, p)
            }
            val center = Offset(x, y)
            val radius = if (header) 22f else 57f
            drawCircle(Brush.radialGradient(listOf(sky.sun.copy(alpha = .82f), sky.light.copy(alpha = .28f),
                sky.light.copy(alpha = 0f)), center, radius * 3.4f), radius * 3.4f, center)
            drawCircle(sky.sun, radius, center)
            repeat(24) {
                val start = random.nextFloat() * 400
                val cy = horizon - random.nextFloat() * (if (header) 57 else 126)
                drawLine(sky.sun.copy(alpha = .14f), Offset(start, cy),
                    Offset(start + 7f + random.nextFloat() * 60, cy), .4f + random.nextFloat())
            }

            // A high ridge, a lower ridge and two forested banks, with a gap for the sun.
            translate(0f, horizon) {
                scale(1f, if (header) 1f else 1.9f, Offset.Zero) {
                    ridge(sky.peaks, 0f, -83f, 29f, -69f, 43f, -70f, 67f, -55f, 98f, -65f, 113f, -55f,
                        121f, -53f, 148f, -31f, 163f, -28f, 187f, -8f, 207f, -1f, 237f, -22f, 254f, -24f,
                        289f, -55f, 313f, -45f, 358f, -82f, 379f, -69f, 400f, -88f)
                    ridge(sky.hills, 0f, -57f, 38f, -74f, 51f, -61f, 60f, -57f, 75f, -45f, 96f, -39f,
                        109f, -29f, 139f, -24f, 154f, -14f, 195f, 0f, 239f, -9f, 272f, -31f, 304f, -37f,
                        340f, -56f, 369f, -59f, 400f, -75f)
                    ridge(sky.forest, 0f, -61f, 85f, -21f, 115f, -18f, 162f, 0f, 257f, 0f,
                        314f, -18f, 344f, -23f, 400f, -50f)
                    for (side in listOf(1f, -1f)) {
                        translate(if (side > 0) 0f else 400f, 0f) {
                            scale(side, 1f, Offset.Zero) {
                                repeat(100) {
                                    val px = it * 1.4f
                                    pine(px, -((140 - px) / 3.2f) + 3,
                                        (3f + random.nextFloat() * 16) * (1 - px / 160), sky.forest)
                                }
                            }
                        }
                    }
                }
            }
            val lake = h - horizon
            drawRect(Brush.verticalGradient(listOf(sky.light, sky.hills, sky.shore), horizon, h),
                Offset(0f, horizon), Size(400f, lake))
            repeat(136) {
                val k = random.nextFloat()
                val px = x + (random.nextFloat() - .5f) * (radius * (1 + k) + if (it % 3 == 0) 220 else 0)
                val py = horizon + lake * k
                drawLine(sky.sun.copy(alpha = (.2f + .7f * random.nextFloat()) * (1 - k)),
                    Offset(px - 5f, py), Offset(px + 15f * random.nextFloat(), py), .3f + 1.7f * random.nextFloat())
            }
            for (side in listOf(1f, -1f)) {
                translate(if (side > 0) 0f else 400f, horizon) {
                    scale(side, 1f, Offset.Zero) {
                        val reach = if (side > 0) 109f else 86f
                        val bank = Path().apply {
                            moveTo(0f, -29f)
                            lineTo(reach, lake * .12f)
                            lineTo(reach * .69f, lake * .16f)
                            lineTo(reach * 1.5f, lake * .28f)
                            lineTo(reach * .8f, lake * .41f)
                            lineTo(200f, lake * .87f)
                            lineTo(200f, lake)
                            lineTo(0f, lake)
                            close()
                        }
                        drawPath(bank, sky.shore)
                        repeat(56) {
                            val f = random.nextFloat()
                            pine(f * reach, -22f + f * (lake * .12f + 23),
                                (9 + random.nextFloat() * (if (header) 42 else 104)) * (1f - f), sky.shore)
                        }
                    }
                }
            }
            drawRect(Brush.verticalGradient(listOf(sky.shore.copy(alpha = 0f), sky.shore),
                horizon + lake * .2f, h), Offset(0f, horizon), Size(400f, lake))
            if (!header) {
                val birds = if (x > 200) 84f else 249f
                listOf(0f to 0f, 30f to -19f, 46f to 7f).forEachIndexed { index, (dx, dy) ->
                    translate(birds + dx, y - 48 + dy) {
                        scale(1.15f - index * .2f, pivot = Offset.Zero) {
                            val wings = Path().apply {
                                quadraticTo(9f, 0f, 12f, 6f)
                                quadraticTo(14f, -1f, 23f, -2f)
                            }
                            drawPath(wings, sky.forest, style = Stroke(2.25f, cap = StrokeCap.Round))
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.ridge(color: Color, vararg points: Float) {
    val ridge = Path().apply {
        moveTo(0f, 0f)
        for (i in points.indices step 2) lineTo(points[i], points[i + 1])
        lineTo(400f, 0f)
        close()
    }
    drawPath(ridge, color)
}

private fun DrawScope.pine(x: Float, y: Float, height: Float, color: Color) {
    val tree = Path().apply {
        moveTo(x, y - height)
        for (i in 1..4) {
            lineTo(x + height * .045f * i, y - height * (4 - i) / 5)
            lineTo(x + height * .018f * i, y - height * (4 - i) / 5)
        }
        for (i in 4 downTo 1) {
            lineTo(x - height * .018f * i, y - height * (4 - i) / 5)
            lineTo(x - height * .045f * i, y - height * (4 - i) / 5)
        }
        close()
    }
    drawPath(tree, color)
}

@Composable
fun SunriseCounter(counter: Counter, modifier: Modifier) {
    val total = counter.today.total
    val hasGoal = counter.limits.mode != Mode.Count
    val goal = if (hasGoal) counter.limits.goal else max(20, total)
    val dots = goal.coerceIn(1, 60)
    val description = when {
        !counter.tracking -> "Counting paused"
        !hasGoal -> "Counting only"
        total >= goal -> "Goal reached"
        else -> "${goal - total} of $goal left"
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        Landscape(Modifier.fillMaxSize(), header = true)
        val radius = minOf(maxHeight * .33f, maxWidth * .36f)
        val centerY = maxHeight * .55f
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until dots) {
                val angle = Math.toRadians(if (dots == 1) 270.0 else 155.0 + 230.0 * i / (dots - 1))
                val active = goal == 0 || i.toLong() * goal < total.toLong() * dots
                val point = Offset(size.width / 2f + radius.toPx() * cos(angle).toFloat(),
                    centerY.toPx() + radius.toPx() * sin(angle).toFloat())
                val r = (radius.toPx() * min(.046f, 1.3f / dots)).coerceAtLeast(1.6.dp.toPx())
                val color = lerp(Color(0xFFFF9471), Color(0xFFFFD493), (i.toFloat() / dots * 1.4f).coerceAtMost(1f))
                if (active) {
                    drawCircle(color.copy(alpha = .08f), r * 1.6f, point)
                    drawCircle(color, r, point)
                } else {
                    drawCircle(Night.copy(alpha = .46f), r, point)
                    drawCircle(Cream.copy(alpha = .54f), r, point, style = Stroke(1.2.dp.toPx()))
                }
            }
        }
        val density = LocalDensity.current
        val fontSize = with(density) { (radius * when (total.toString().length) {
            1, 2 -> .75f
            3 -> .59f
            else -> .44f
        }).toSp() }
        Column(Modifier.offset(y = centerY - maxHeight / 2), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("TODAY", style = Label.copy(letterSpacing = 2.sp), color = Cream)
            Text(total.toString(), style = Title.copy(fontSize = fontSize, lineHeight = fontSize * 1.12,
                letterSpacing = fontSize * -.06))
            Text(description, Modifier.offset(y = (-8).dp), style = Strong, color = Cream)
        }
    }
}
