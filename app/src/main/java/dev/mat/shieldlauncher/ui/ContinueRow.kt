package dev.mat.shieldlauncher.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.plex.ContinueItem
import dev.mat.shieldlauncher.plex.PlexState
import dev.mat.shieldlauncher.ui.theme.TextSecondary

val CardW = 200.dp
val CardH = 112.dp

@Composable
fun ContinueRow(
    state: PlexState,
    onOpen: (ContinueItem) -> Unit,
    onConnect: () -> Unit,
    onRetry: () -> Unit,
    onFocus: (ContinueItem?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state is PlexState.Ready && state.items.isEmpty()) return
    Column(modifier) {
        RowTitle(stringResource(R.string.row_continue))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = EdgePad, vertical = 10.dp),
        ) {
            when (state) {
                PlexState.SignedOut -> item {
                    MessageCard(stringResource(R.string.plex_connect_title), null, onConnect, Modifier.onFocusChanged { if (it.isFocused) onFocus(null) })
                }
                PlexState.Unavailable -> item {
                    MessageCard(stringResource(R.string.plex_unavailable), stringResource(R.string.plex_unavailable_hint), onRetry, Modifier.onFocusChanged { if (it.isFocused) onFocus(null) })
                }
                is PlexState.Ready -> items(state.items, key = { it.ratingKey }) { item ->
                    ContinueCard(item, onClick = { onOpen(item) }, modifier = Modifier.onFocusChanged { if (it.isFocused) onFocus(item) })
                }
            }
        }
    }
}

@Composable
private fun MessageCard(title: String, hint: String?, onClick: () -> Unit, modifier: Modifier) {
    FocusTile(CardW, CardH, onClick, modifier, focusScale = 1.06f) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
        }
    }
}

@Composable
fun ContinueCard(item: ContinueItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusTile(CardW, CardH, onClick, modifier, focusScale = 1.06f) {
        Box(Modifier.fillMaxSize()) {
            // Title underneath shows when there's no artwork.
            Text(
                item.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.Center).padding(12.dp),
            )
            if (item.artUrl != null) {
                AsyncImage(item.artUrl, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (item.progress > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x66000000))) {
                    Box(Modifier.fillMaxWidth(item.progress).height(4.dp).background(Color(0xFFE5A00D)))
                }
            }
        }
    }
}

/** One line under the row for the focused card. */
@Composable
fun FocusedDetail(item: ContinueItem?, modifier: Modifier = Modifier) {
    Text(
        item?.let { "${it.title} · ${it.subtitle}" }.orEmpty(),
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyLarge, color = TextSecondary,
        modifier = modifier.padding(start = EdgePad, end = EdgePad).height(24.dp),
    )
}
