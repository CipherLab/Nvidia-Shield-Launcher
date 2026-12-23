package dev.mat.shieldlauncher.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.ui.theme.Background
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How much of the screen the artwork covers, from the top (the Deck's "hero" band). */
const val HeroFraction = 0.74f

/**
 * The focused app's banner as big artwork across the top, fading into the background behind
 * the row, like the Steam Deck's library hero. Apps with only an icon get a soft blur of it.
 */
@Composable
fun Backdrop(focusedPkg: String?, catalog: AppCatalog, modifier: Modifier = Modifier) {
    val cache = remember { mutableMapOf<String, ImageBitmap>() }
    val image by produceState<ImageBitmap?>(null, focusedPkg) {
        val pkg = focusedPkg ?: return@produceState
        value = cache[pkg] ?: withContext(Dispatchers.Default) {
            (catalog.heroArt(pkg) ?: catalog.tileArt(pkg)?.bitmap?.let { Blur.backdrop(it) })?.asImageBitmap()
        }?.also { cache[pkg] = it }
    }
    // A slow drift and "breathing" zoom on different periods, so it never visibly loops.
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(36_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "pan")
    val z by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(23_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "zoom")

    Box(modifier.fillMaxSize().background(Background)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(HeroFraction).clipToBounds()) {
            Crossfade(
                targetState = image, animationSpec = tween(450), label = "hero",
                modifier = Modifier.graphicsLayer {
                    val scale = 1.04f + 0.06f * z
                    scaleX = scale; scaleY = scale
                    translationX = (t - 0.5f) * size.width * 0.03f
                },
            ) { img ->
                if (img != null) {
                    Image(
                        img, contentDescription = null, contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High, modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            // Shade under the status bar, and a long fade into the background at the bottom.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color(0x80000000), 0.22f to Color(0x14000000), 0.5f to Color(0x22000000),
                        0.82f to Background.copy(alpha = 0.85f), 1f to Background,
                    ),
                ),
            )
            // Darker on the left, behind the title.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(0f to Color(0x8C000000), 0.5f to Color.Transparent),
                ),
            )
        }
    }
}
