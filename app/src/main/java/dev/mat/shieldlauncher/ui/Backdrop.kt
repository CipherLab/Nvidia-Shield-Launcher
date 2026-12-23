package dev.mat.shieldlauncher.ui

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import dev.mat.shieldlauncher.apps.AppCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Richer colour, so a blurred banner glows rather than greys out. */
private val Saturate = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.6f) })

private val Base = Brush.linearGradient(listOf(Color(0xFF1B1F2A), Color(0xFF0E0F12), Color(0xFF0B0C0F)))

/** The focused app's banner, heavily blurred, under a vignette that keeps text readable. */
@Composable
fun Backdrop(focusedPkg: String?, catalog: AppCatalog, modifier: Modifier = Modifier) {
    val cache = remember { mutableMapOf<String, ImageBitmap>() }
    val image by produceState<ImageBitmap?>(null, focusedPkg) {
        val pkg = focusedPkg ?: return@produceState
        value = cache[pkg] ?: withContext(Dispatchers.Default) {
            catalog.tileArt(pkg)?.bitmap?.let { b: Bitmap -> Blur.backdrop(b).asImageBitmap() }
        }?.also { cache[pkg] = it }
    }
    // A very slow drift so the screen feels alive without being busy.
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(36_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "pan")
    // A slow "breathing" zoom on a different period, so the motion never visibly loops.
    val z by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(23_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "zoom")
    Box(modifier.fillMaxSize().background(Base)) {
        Crossfade(
            modifier = Modifier.graphicsLayer {
                val scale = 1.15f + 0.12f * z
                scaleX = scale; scaleY = scale
                translationX = (t - 0.5f) * size.width * 0.12f
                translationY = (0.5f - t) * size.height * 0.06f
            },
            targetState = image, animationSpec = tween(450), label = "backdrop") { img ->
            if (img != null) {
                Image(
                    img, contentDescription = null, contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High, alpha = 0.8f, modifier = Modifier.fillMaxSize(),
                    colorFilter = Saturate,
                )
            }
        }
        // Vignette: dark edges, a softer centre.
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    0f to Color(0x33000000), 0.6f to Color(0x99000000), 1f to Color(0xF2000000),
                    radius = 1400f,
                ),
            ),
        )
        // Extra shade behind the clock (top) and the rows (bottom).
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color(0x99000000), 0.35f to Color.Transparent, 0.65f to Color.Transparent, 1f to Color(0xB3000000)),
            ),
        )
    }
}
