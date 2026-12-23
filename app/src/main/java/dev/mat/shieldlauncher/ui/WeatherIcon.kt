package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.mat.shieldlauncher.weather.Condition
import kotlin.math.cos
import kotlin.math.sin

/** Thin line icons in the text colour, drawn on a 24-unit grid. */
@Composable
fun WeatherIcon(condition: Condition, size: Dp = 26.dp, color: Color = Color(0xFFF2F2F5), modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val u = this.size.width / 24f
        val stroke = Stroke(width = 1.6f * u, cap = StrokeCap.Round)
        when (condition) {
            Condition.CLEAR -> sun(Offset(12 * u, 12 * u), 4.5f * u, u, color, stroke)
            Condition.PARTLY_CLOUDY -> {
                sun(Offset(9 * u, 8.5f * u), 3.2f * u, u * 0.75f, color, stroke)
                cloud(u, color, stroke, dy = 2f * u)
            }
            Condition.CLOUDY -> cloud(u, color, stroke)
            Condition.FOG -> listOf(9f, 13f, 17f).forEachIndexed { i, y ->
                drawLine(color, Offset((4 + i) * u, y * u), Offset((20 - i) * u, y * u), stroke.width, StrokeCap.Round)
            }
            Condition.RAIN -> {
                cloud(u, color, stroke, dy = -3f * u)
                listOf(8f, 12f, 16f).forEach { x -> drawLine(color, Offset(x * u, 17 * u), Offset((x - 1.5f) * u, 21 * u), stroke.width, StrokeCap.Round) }
            }
            Condition.SNOW -> {
                cloud(u, color, stroke, dy = -3f * u)
                listOf(8f, 12f, 16f).forEach { x -> drawCircle(color, 1.1f * u, Offset(x * u, 19 * u)) }
            }
            Condition.STORM -> {
                cloud(u, color, stroke, dy = -3f * u)
                val bolt = Path().apply {
                    moveTo(13 * u, 15 * u); lineTo(10.5f * u, 19 * u); lineTo(13 * u, 19 * u); lineTo(11 * u, 23 * u)
                }
                drawPath(bolt, color, style = stroke)
            }
        }
    }
}

private fun DrawScope.sun(c: Offset, r: Float, u: Float, color: Color, stroke: Stroke) {
    drawCircle(color, r, c, style = stroke)
    for (i in 0 until 8) {
        val a = Math.toRadians(i * 45.0)
        val from = Offset(c.x + cos(a).toFloat() * (r + 2.2f * u), c.y + sin(a).toFloat() * (r + 2.2f * u))
        val to = Offset(c.x + cos(a).toFloat() * (r + 4f * u), c.y + sin(a).toFloat() * (r + 4f * u))
        drawLine(color, from, to, stroke.width, StrokeCap.Round)
    }
}

private fun DrawScope.cloud(u: Float, color: Color, stroke: Stroke, dy: Float = 0f) {
    // Two bumps and a flat base.
    val p = Path().apply {
        moveTo(7 * u, 18 * u + dy)
        arcTo(androidx.compose.ui.geometry.Rect(Offset(3 * u, 11 * u + dy), Size(7 * u, 7 * u)), 90f, 180f, false)
        arcTo(androidx.compose.ui.geometry.Rect(Offset(7 * u, 6 * u + dy), Size(9 * u, 9 * u)), 200f, 160f, false)
        arcTo(androidx.compose.ui.geometry.Rect(Offset(14 * u, 10 * u + dy), Size(8 * u, 8 * u)), 270f, 180f, false)
        close()
    }
    drawPath(p, color, style = stroke)
}
