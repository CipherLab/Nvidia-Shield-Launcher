package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.history.WatchEntry
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The top-right "Continue" card: the last show watched (e.g. on Crunchyroll), once the app has
 * stopped reporting it as playing. Select opens it; long-press offers Remove.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueStrip(entry: WatchEntry, artDir: File, onOpen: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val art by produceState<ImageBitmap?>(null, entry.artFile) {
        value = withContext(Dispatchers.IO) {
            entry.artFile?.let { runCatching { android.graphics.BitmapFactory.decodeFile(File(artDir, it).path)?.asImageBitmap() }.getOrNull() }
        }
    }
    Surface(
        onClick = onOpen,
        onLongClick = onLongClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(24.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, focusedContainerColor = Color(0x33FFFFFF),
            contentColor = TextPrimary, focusedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Row(
            Modifier.padding(6.dp).padding(end = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            art?.let {
                Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp, 36.dp).clip(RoundedCornerShape(10.dp)))
            } ?: Text("▶", fontSize = 16.sp, modifier = Modifier.padding(start = 10.dp))
            Column(Modifier.width(200.dp)) {
                // "CONTINUE · 12 MIN LEFT"
                val label = listOfNotNull(stringResource(R.string.continue_label), entry.timeLeft()).joinToString("  ·  ")
                Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Medium, color = TextSecondary, letterSpacing = 1.sp, maxLines = 1)
                Text(entry.title, maxLines = 1, fontSize = 15.sp, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 2000, velocity = 30.dp))
                entry.subtitle?.let {
                    Text(it, maxLines = 1, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 2000, velocity = 30.dp))
                }
            }
        }
    }
}
