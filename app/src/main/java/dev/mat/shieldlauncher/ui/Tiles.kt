package dev.mat.shieldlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.mat.shieldlauncher.apps.TileArt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.sound.UiSounds
import dev.mat.shieldlauncher.apps.InstalledApp

/** Square corners, like the Deck's tiles. */
val TileShape = RectangleShape

// The SHIELD lays out at 960x540 dp.
val AppTileW = 152.dp
val AppTileH = 86.dp
val EdgePad = 40.dp

/**
 * Shared look for focusable tiles, after the Steam Deck: on focus the tile grows a little,
 * a diagonal shine wipes across it once, and its outline pulses for as long as it stays focused.
 */
@Composable
fun FocusTile(
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    focusScale: Float = 1.08f,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Shine: 0 to 1 once each time the tile takes focus.
    val shine = remember { Animatable(1f) }
    LaunchedEffect(focused) {
        if (focused) UiSounds.moved()
        if (focused) { shine.snapTo(0f); shine.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    }
    // Outline pulse, only running on the focused tile.
    val pulse = if (focused) {
        rememberInfiniteTransition(label = "pulse")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = EaseInOutSine), RepeatMode.Reverse), label = "pulse")
    } else null
    Surface(
        onClick = { UiSounds.selected(); onClick() },
        onLongClick = onLongClick,
        interactionSource = interaction,
        modifier = modifier.size(width, height),
        shape = ClickableSurfaceDefaults.shape(TileShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = focusScale),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0xFF1A1C21),
            focusedContainerColor = Color(0xFF2A2D35),
            contentColor = Color(0xFFF2F2F5),
            focusedContentColor = Color.White,
        ),
    ) {
        Box(
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                val p = shine.value
                if (focused && p < 1f) {
                    // A soft band along x + y = const, swept from the top-left corner to the bottom-right.
                    val band = size.width * 0.35f
                    val a = -2 * band + p * (size.width + size.height + 2 * band)
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.22f), 1f to Color.Transparent,
                            start = Offset(a, 0f), end = Offset(a + band, band),
                        ),
                    )
                }
                pulse?.let {
                    val stroke = 2.dp.toPx()
                    drawRect(
                        Color.White.copy(alpha = 0.45f + 0.55f * it.value),
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(stroke),
                    )
                }
            },
        ) { content() }
    }
}

@Composable
fun AppTile(
    app: InstalledApp, catalog: AppCatalog, onClick: () -> Unit, onLongClick: (() -> Unit)?, modifier: Modifier = Modifier,
    width: Dp = AppTileW, height: Dp = AppTileH, focusScale: Float = 1.08f, capsule: Boolean = false,
) {
    val art by produceState<TileArt?>(null, app.packageName) {
        value = withContext(Dispatchers.IO) { catalog.tileArt(app.packageName) }
    }
    // The owner's own art for this tile's shape, if they've added some (assets/art).
    val wide = width > height * 1.2f
    val own by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, app.packageName, capsule, wide) {
        value = withContext(Dispatchers.IO) {
            when {
                capsule -> catalog.customCapsule(app.packageName)
                wide -> catalog.customWide(app.packageName)
                else -> null
            }?.asImageBitmap()
        }
    }
    FocusTile(width, height, onClick, modifier, onLongClick, focusScale = focusScale) {
        val a = art
        val o = own
        when {
            o != null -> Image(o, contentDescription = app.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            a != null && a.isBanner && capsule -> BannerCapsule(a, app.label)
            a != null && a.isBanner -> Image(
                a.bitmap.asImageBitmap(), contentDescription = app.label,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            else -> Column(
                Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (a != null) Image(a.bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
                Text(
                    app.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** A tall Steam-style capsule from a wide banner: the banner's top and bottom edges carried to the ends. */
@Composable
private fun BannerCapsule(art: TileArt, label: String) {
    val img by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, art) {
        value = withContext(Dispatchers.Default) {
            val b = art.bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            val w = b.width; val h = b.height
            val outH = maxOf(h, (w * (RowTileH.value / CapsuleW.value)).toInt())
            val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
            android.graphics.Bitmap.createBitmap(EdgeExtend.rows(px, w, h, outH), w, outH, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    img?.let {
        Image(it, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}
