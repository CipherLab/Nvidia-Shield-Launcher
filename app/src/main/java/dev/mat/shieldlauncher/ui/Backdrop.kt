package dev.mat.shieldlauncher.ui

import android.graphics.Bitmap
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
 * The artwork behind home, in order of preference:
 * - [music]: the album art of what's playing, lightly blurred;
 * - the owner's own art for the focused app (`assets/art`), sharp;
 * - the focused app's banner, blurred.
 * It fills the top [fraction] of the screen and fades into the background below.
 */
@Composable
fun Backdrop(
    focusedPkg: String?,
    catalog: AppCatalog,
    modifier: Modifier = Modifier,
    music: Bitmap? = null,
    fraction: Float = HeroFraction,
) {
    val cache = remember { mutableMapOf<String, ImageBitmap>() }
    val image by produceState<ImageBitmap?>(null, focusedPkg, music) {
        value = withContext(Dispatchers.Default) {
            // Album art is lightly blurred, cropped to the screen's shape first so it isn't stretched.
            if (music != null) return@withContext Blur.backdrop(cropTo16x9(music), 256, 144, 2).asImageBitmap()
            val pkg = focusedPkg ?: return@withContext null
            cache[pkg] ?: (
                catalog.customHero(pkg)
                    ?: (catalog.heroArt(pkg) ?: catalog.tileArt(pkg)?.bitmap)?.let { Blur.backdrop(it, 96, 54, 3) }
                )?.asImageBitmap()?.also { cache[pkg] = it }
        } ?: value
    }
    // A slow drift and "breathing" zoom on different periods, so it never visibly loops.
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(36_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "pan")
    val z by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(23_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "zoom")

    Box(modifier.fillMaxSize().background(Background)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(fraction).clipToBounds()) {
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
            // Shade under the clock, and a long fade into the background at the bottom.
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

/** The middle band of a (usually square) image, at 16:9. */
private fun cropTo16x9(b: Bitmap): Bitmap {
    val h = minOf(b.height, b.width * 9 / 16)
    return Bitmap.createBitmap(b, 0, (b.height - h) / 2, b.width, h)
}
