package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.tv.material3.Border
import androidx.tv.material3.Glow
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.InstalledApp

/** Square corners, like the Deck's tiles. */
val TileShape = RectangleShape

// The SHIELD lays out at 960x540 dp.
val AppTileW = 152.dp
val AppTileH = 86.dp
val EdgePad = 40.dp

/** Shared look for focusable tiles: slight grow and a light outline on focus. */
@Composable
fun FocusTile(
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    focusScale: Float = 1.08f,
    glow: Color? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.size(width, height),
        shape = ClickableSurfaceDefaults.shape(TileShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = focusScale),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0xFF1A1C21),
            focusedContainerColor = Color(0xFF2A2D35),
            contentColor = Color(0xFFF2F2F5),
            focusedContentColor = Color.White,
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.9f)), shape = TileShape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(elevationColor = (glow ?: Color.White).copy(alpha = 0.7f), elevation = 20.dp),
        ),
    ) { content() }
}

@Composable
fun AppTile(
    app: InstalledApp, catalog: AppCatalog, onClick: () -> Unit, onLongClick: (() -> Unit)?, modifier: Modifier = Modifier,
    width: Dp = AppTileW, height: Dp = AppTileH, focusScale: Float = 1.08f, capsule: Boolean = false,
) {
    val art by produceState<TileArt?>(null, app.packageName) {
        value = withContext(Dispatchers.IO) { catalog.tileArt(app.packageName) }
    }
    FocusTile(width, height, onClick, modifier, onLongClick, focusScale = focusScale, glow = art?.let { Color(it.accent) }) {
        val a = art
        when {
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
