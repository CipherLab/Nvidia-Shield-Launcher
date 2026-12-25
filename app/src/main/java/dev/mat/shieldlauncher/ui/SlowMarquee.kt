package dev.mat.shieldlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * Scrolls one-line text that doesn't fit: waits, passes through once, waits again. Short text stays
 * still. Moves on [SlowClock], as Compose's own marquee redraws the screen 60 times a second.
 * [text] restarts it when it changes.
 */
@Composable
fun Modifier.slowMarquee(text: String): Modifier {
    // First drawn at, and the text's full width. Only used while drawing.
    val state = remember(text) { longArrayOf(-1L, 0L) }
    return clipToBounds()
        .drawWithContent {
            val full = state[1].toFloat()
            if (full <= size.width) { drawContent(); return@drawWithContent }
            val now = SlowClock.now()
            if (state[0] < 0) state[0] = now
            val loop = full + SlowMarquee.GAP.toPx()
            val x = SlowMarquee.offset(now - state[0], loop, SlowMarquee.SPEED.toPx())
            translate(left = -x) { this@drawWithContent.drawContent() }
            if (x > 0f) translate(left = loop - x) { this@drawWithContent.drawContent() }
        }
        .layout { measurable, constraints ->
            val p = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
            state[1] = p.width.toLong()
            layout(p.width.coerceIn(constraints.minWidth, constraints.maxWidth), p.height) { p.placeRelative(0, 0) }
        }
}

object SlowMarquee {
    internal val GAP = 48.dp
    /** Per second. */
    internal val SPEED = 30.dp
    private const val WAIT_MS = 2_500L

    /** How far the text has moved after [ms]: still for a moment, then once through [loop] px, and again. */
    fun offset(ms: Long, loop: Float, pxPerSecond: Float): Float {
        val travelMs = (loop / pxPerSecond * 1000).toLong().coerceAtLeast(1)
        val at = ms % (WAIT_MS + travelMs) - WAIT_MS
        return if (at <= 0) 0f else at / 1000f * pxPerSecond
    }
}
