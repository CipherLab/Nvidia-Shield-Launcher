package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import android.graphics.Bitmap
import androidx.compose.runtime.produceState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import dev.mat.shieldlauncher.history.ContinueCard
import dev.mat.shieldlauncher.plex.PlexParser
import kotlin.math.roundToInt
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary
import java.io.File

/**
 * The top-right card: the last show watched, or the episode after it. Select opens the exact
 * episode when the app published a link to it, else the app; long-press offers Remove.
 */
@Composable
fun ContinueStrip(
    card: ContinueCard, appLabel: String?, artDir: File, onOpen: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier,
    onFocus: (Boolean) -> Unit = {},
) {
    val art = card.art(artDir)
    Surface(
        onClick = onOpen,
        onLongClick = onLongClick,
        modifier = modifier.onFocusChanged { onFocus(it.isFocused) },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(24.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PillColor, focusedContainerColor = PillFocusedColor,
            contentColor = TextPrimary, focusedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Row(
            Modifier.padding(6.dp).padding(end = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (art != null) {
                AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp, 36.dp).clip(RoundedCornerShape(10.dp)))
            } else {
                Text("▶", fontSize = 16.sp, modifier = Modifier.padding(start = 10.dp))
            }
            Column(Modifier.width(200.dp)) {
                // "CONTINUE · 12 MIN LEFT", "UP NEXT", or "OPEN HULU" when there's no link to the episode.
                val label = when (card.kind) {
                    ContinueCard.Kind.Resume -> listOfNotNull(
                        stringResource(R.string.continue_label),
                        card.msLeft?.let { stringResource(R.string.time_left, PlexParser.formatMinutes((it / 60_000.0).roundToInt().coerceAtLeast(1))) },
                    ).joinToString("  ·  ")
                    ContinueCard.Kind.UpNext -> stringResource(R.string.up_next)
                    ContinueCard.Kind.OpenApp -> stringResource(R.string.open_app, appLabel.orEmpty()).trim()
                }
                Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Medium, color = TextSecondary, letterSpacing = 1.sp, maxLines = 1)
                Text(card.title, maxLines = 1, softWrap = false, fontSize = 15.sp, modifier = Modifier.slowMarquee(card.title))
                card.detail?.let {
                    Text(it, maxLines = 1, softWrap = false, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.slowMarquee(it))
                }
            }
        }
    }
}

/** In the card's place while Plex is highlighted and not connected yet. */
@Composable
fun ConnectPlexStrip(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(24.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PillColor, focusedContainerColor = PillFocusedColor,
            contentColor = TextPrimary, focusedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.plex_connect_title), fontSize = 15.sp, maxLines = 1)
            Text(stringResource(R.string.plex_card_hint), fontSize = 12.sp, color = TextSecondary, maxLines = 1)
        }
    }
}

/** The episode's picture: the app's own, or one we saved from its player. */
private fun ContinueCard.art(artDir: File): Any? = artUrl ?: artFile?.let { File(artDir, it) }

/** The episode's picture as a bitmap for the background, loaded ahead so it's ready on focus. */
@Composable
fun rememberCardArt(card: ContinueCard?, artDir: File): Bitmap? {
    val context = LocalContext.current
    val data = card?.art(artDir)
    return produceState<Bitmap?>(null, data) {
        value = null
        if (data == null) return@produceState
        val request = ImageRequest.Builder(context).data(data).allowHardware(false).build()
        // A cancelled load must stop here: carrying on with "no picture" could wipe the one that
        // replaced it. (Coil reports ordinary failures in its result rather than throwing.)
        value = SingletonImageLoader.get(context).execute(request).image?.toBitmap()
    }.value
}
