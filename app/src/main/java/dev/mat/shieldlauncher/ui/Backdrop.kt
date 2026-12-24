package dev.mat.shieldlauncher.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.conflate
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
 * - [music]: the album art of what's playing, or the selected episode's picture, lightly blurred;
 * - the owner's own art for the focused app (`assets/art`), lightly blurred;
 * - the focused app's banner, blurred.
 * It fills the top [fraction] of the screen and fades into the background below.
 */
@Composable
fun Backdrop(
    focusedPkg: String?,
    catalog: AppCatalog,
    modifier: Modifier = Modifier,
    music: Bitmap? = null,
    /** Width [music] is shrunk to before blurring: larger keeps more detail. */
    musicDetail: Int = 256,
    fraction: Float = HeroFraction,
) {
    val cache = remember { mutableMapOf<String, ImageBitmap>() }
    val image by produceState<ImageBitmap?>(null, focusedPkg, music) {
        value = withContext(Dispatchers.Default) {
            // Album art is lightly blurred, cropped to the screen's shape first so it isn't stretched.
            if (music != null) return@withContext Blur.backdrop(cropTo16x9(music), musicDetail, musicDetail * 9 / 16, 2).asImageBitmap()
            val pkg = focusedPkg ?: return@withContext null
            cache[pkg] ?: (
                // Own art: a light blur, keeping its shape. Banners: the heavier blur.
                catalog.customHero(pkg)?.let { Blur.backdrop(it, 640, maxOf(1, 640 * it.height / it.width), 2) }
                    ?: (catalog.heroArt(pkg) ?: catalog.tileArt(pkg)?.bitmap)?.let { Blur.backdrop(it, 96, 54, 3) }
                )?.asImageBitmap()?.also { cache[pkg] = it }
        } ?: value
    }
    var under by remember { mutableStateOf<ImageBitmap?>(null) }
    var over by remember { mutableStateOf<ImageBitmap?>(null) }
    val fadeIn = remember { Animatable(1f) }
    // Each fade runs to the end before the next starts; skipping quickly across tiles just
    // fades to the latest one (conflate drops the ones in between). Interrupting a fade halfway
    // made the half-shown image snap to full strength.
    LaunchedEffect(Unit) {
        snapshotFlow { image }.filterNotNull().conflate().collect { next ->
            if (next == over) return@collect
            under = over
            over = next
            fadeIn.snapTo(0f)
            fadeIn.animateTo(1f, tween(450))
            under = null
        }
    }
    // A slow drift and "breathing" zoom on different periods, so it never visibly loops.
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(26_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "pan")
    val z by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(17_000, easing = EaseInOutSine), RepeatMode.Reverse), label = "zoom")

    Box(modifier.fillMaxSize().background(Background)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(fraction).clipToBounds()) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    // Always at least 10% oversize, so drifting 4% either way never shows an edge.
                    val scale = 1.10f + 0.10f * z
                    scaleX = scale; scaleY = scale
                    translationX = (t - 0.5f) * size.width * 0.08f
                    translationY = (0.5f - t) * size.height * 0.05f
                },
            ) {
                // The old image stays fully visible underneath while the new one fades in on top,
                // so the dark background never shows through mid-change (a plain crossfade dims).
                under?.let { HeroImage(it, 1f) }
                over?.let { HeroImage(it, fadeIn.value) }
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

@Composable
private fun HeroImage(img: ImageBitmap, alpha: Float) {
    Image(
        img, contentDescription = null, contentScale = ContentScale.Crop, alpha = alpha,
        filterQuality = FilterQuality.High, modifier = Modifier.fillMaxSize(),
    )
}
