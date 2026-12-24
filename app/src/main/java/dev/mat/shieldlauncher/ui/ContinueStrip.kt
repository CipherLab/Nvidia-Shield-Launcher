package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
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
import coil3.compose.AsyncImage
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
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueStrip(
    card: ContinueCard, appLabel: String?, artDir: File, onOpen: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val art: Any? = card.artUrl ?: card.artFile?.let { File(artDir, it) }
    Surface(
        onClick = onOpen,
        onLongClick = onLongClick,
        modifier = modifier,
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
                Text(card.title, maxLines = 1, fontSize = 15.sp, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 2000, velocity = 30.dp))
                card.detail?.let {
                    Text(it, maxLines = 1, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 2000, velocity = 30.dp))
                }
            }
        }
    }
}
