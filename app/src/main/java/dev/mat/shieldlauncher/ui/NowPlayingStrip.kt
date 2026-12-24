package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.tv.material3.LocalContentColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.media.NowPlaying
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary

@Composable
fun NowPlayingStrip(np: NowPlaying?, onOpen: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    if (np == null) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            onClick = onOpen,
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(24.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = PillColor, focusedContainerColor = PillFocusedColor,
                contentColor = TextPrimary, focusedContentColor = Color.White,
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        ) {
            Row(Modifier.padding(6.dp).padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                np.art?.let {
                    Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)))
                } ?: Text("♪", fontSize = 18.sp, modifier = Modifier.padding(start = 10.dp))
                // Narrow; a title or artist that doesn't fit scrolls slowly instead of being cut off.
                Column(Modifier.width(170.dp)) {
                    Text(np.title, maxLines = 1, fontSize = 15.sp, modifier = Modifier.scrolling())
                    np.artist?.let { Text(it, maxLines = 1, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.scrolling()) }
                }
            }
        }
        RoundButton(onToggle) { Text(if (np.isPlaying) "❚❚" else "▶", fontSize = 16.sp) }
        // Nothing to skip in until the app has something loaded again.
        if (np.live) RoundButton(onNext) { NextIcon(LocalContentColor.current) }
    }
}

@Composable
private fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PillColor, focusedContainerColor = PillFocusedColor,
            contentColor = TextPrimary, focusedContentColor = Color.White,
        ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
    }
}

/** "Next track": two triangles and a bar. */
@Composable
private fun NextIcon(color: Color) {
    Canvas(Modifier.size(16.dp, 12.dp)) {
        val w = size.width; val h = size.height
        val tri = w * 0.4f
        for (x0 in listOf(0f, tri)) {
            drawPath(Path().apply { moveTo(x0, 0f); lineTo(x0 + tri, h / 2); lineTo(x0, h); close() }, color)
        }
        drawRect(color, topLeft = Offset(w - w * 0.14f, 0f), size = Size(w * 0.14f, h))
    }
}

/** Marquee for text that overflows: waits, then scrolls slowly, forever. Short text stays still. */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.scrolling() = basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 2000, velocity = 30.dp)

/** See-through fills for the top-right controls: a dark tint, and a light one when selected. */
internal val PillColor = Color(0x73101216)
internal val PillFocusedColor = Color(0x4DFFFFFF)
