package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.TileArt
import dev.mat.shieldlauncher.history.WatchEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val CardW = 200.dp
private val CardH = 112.dp

@Composable
fun HistoryRow(
    items: List<WatchEntry>,
    artDir: File,
    catalog: AppCatalog,
    onOpen: (WatchEntry) -> Unit,
    onEdit: (WatchEntry) -> Unit,
    onFocus: (WatchEntry?) -> Unit,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
) {
    if (items.isEmpty()) return
    Column(modifier) {
        RowTitle(stringResource(R.string.row_continue))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = EdgePad, vertical = 10.dp),
        ) {
            itemsIndexed(items, key = { _, it -> "${it.packageName}/${it.title}" }) { i, e ->
                val base = if (i == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier
                HistoryCard(
                    e, artDir, catalog,
                    onClick = { onOpen(e) }, onLongClick = { onEdit(e) },
                    modifier = base.onFocusChanged { if (it.isFocused) onFocus(e) },
                )
            }
        }
    }
}

@Composable
private fun HistoryCard(e: WatchEntry, artDir: File, catalog: AppCatalog, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier) {
    val banner by produceState<TileArt?>(null, e.packageName) {
        value = withContext(Dispatchers.IO) { catalog.tileArt(e.packageName) }
    }
    FocusTile(CardW, CardH, onClick, modifier, onLongClick, focusScale = 1.06f) {
        Box(Modifier.fillMaxSize()) {
            if (e.artFile != null) {
                AsyncImage(File(artDir, e.artFile), contentDescription = e.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                banner?.takeIf { it.isBanner }?.let {
                    Image(it.bitmap.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            // Title over a dark fade, so every card says what it is.
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                    .padding(start = 10.dp, end = 10.dp, top = 22.dp, bottom = 10.dp),
            ) {
                Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = Color.White)
            }
            if (e.progress > 0f) {
                Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 3.dp, vertical = 3.dp).fillMaxWidth().height(3.dp).background(Color(0x55FFFFFF))) {
                    Box(Modifier.fillMaxWidth(e.progress.coerceAtLeast(0.03f)).height(3.dp).background(Color(0xFFF5A623)))
                }
            }
        }
    }
}

/** One line under the row for the focused card: subtitle, time left, app. */
@Composable
fun HistoryDetail(e: WatchEntry?, appLabel: String?, modifier: Modifier = Modifier) {
    val text = e?.let { listOfNotNull(it.subtitle, it.timeLeft(), appLabel).joinToString(" · ") }.orEmpty()
    Text(
        text, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
        color = dev.mat.shieldlauncher.ui.theme.TextSecondary,
        modifier = modifier.padding(start = EdgePad, end = EdgePad).height(20.dp),
    )
}
