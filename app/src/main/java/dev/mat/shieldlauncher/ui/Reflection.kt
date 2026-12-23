package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Height of the mirror under each tile, the gap above it, and how bright it starts. */
val ReflectH = 54.dp
private val ReflectGap = 4.dp
private const val REFLECT_ALPHA = 0.4f
/** How far the mirror tilts away, like a glossy floor. */
private const val REFLECT_TILT = 25f

/**
 * Draws [content] with an upside-down copy under it that fades out and tilts away. The copy is
 * of the live tile, so its focus grow, outline and shine are mirrored too.
 */
@Composable
fun Reflected(width: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    Column(modifier) {
        Box(Modifier.drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }) { content() }
        Spacer(Modifier.height(ReflectGap))
        Box(
            Modifier.size(width, ReflectH)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    rotationX = REFLECT_TILT
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    cameraDistance = 16f * density
                }
                .clipToBounds()
                .drawWithContent {
                    val h = layer.size.height.toFloat()
                    // Flip: the tile's bottom edge meets the top of the mirror.
                    withTransform({ scale(1f, -1f, pivot = Offset.Zero); translate(0f, -h) }) { drawLayer(layer) }
                    drawRect(
                        Brush.verticalGradient(0f to Color.White.copy(alpha = REFLECT_ALPHA), 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
    }
}
