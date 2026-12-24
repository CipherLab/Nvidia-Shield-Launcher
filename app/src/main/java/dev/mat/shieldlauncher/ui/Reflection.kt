package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Height of the mirror under each tile, the gap above it, and how bright it starts. */
val ReflectH = 54.dp
private val ReflectGap = 4.dp
private const val REFLECT_ALPHA = 0.4f
/** Where the mirror has faded out, as a share of its height; the rest runs off screen. */
private const val REFLECT_FADE_END = 0.65f
/** How far the mirror tilts away, like a glossy floor. */
private const val REFLECT_TILT = 25f

/**
 * Draws [content] with an upside-down copy under it that fades out and tilts away. The copy is
 * of the live tile, so its focus grow, outline and shine are mirrored too.
 *
 * All in one draw pass, in order: capture the tile, draw its reflection, then the tile on top
 * (the focused tile grows into the mirror's space, and its outline mustn't be drawn over).
 */
@Composable
fun Reflected(@Suppress("UNUSED_PARAMETER") width: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val tile = rememberGraphicsLayer()
    val mirror = rememberGraphicsLayer()
    Column(modifier) {
        Box(
            Modifier.drawWithContent {
                tile.record { this@drawWithContent.drawContent() }
                val w = size.width
                val h = size.height
                val mh = ReflectH.toPx()
                mirror.apply {
                    compositingStrategy = CompositingStrategy.Offscreen
                    clip = true
                    rotationX = REFLECT_TILT
                    pivotOffset = Offset(w / 2, 0f)
                    cameraDistance = 16f * density
                }
                mirror.record(IntSize(w.toInt(), mh.toInt())) {
                    // Flip: the tile's bottom edge meets the top of the mirror.
                    withTransform({ scale(1f, -1f, pivot = Offset.Zero); translate(0f, -h) }) { drawLayer(tile) }
                    drawRect(
                        Brush.verticalGradient(0f to Color.White.copy(alpha = REFLECT_ALPHA), REFLECT_FADE_END to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                }
                translate(0f, h + ReflectGap.toPx()) { drawLayer(mirror) }
                drawLayer(tile)
            },
        ) { content() }
        // Room for the mirror, which is drawn by the tile above.
        Spacer(Modifier.height(ReflectGap + ReflectH))
    }
}
