package dev.mat.shieldlauncher.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.InstalledApp
import dev.mat.shieldlauncher.ui.theme.TextSecondary

// Steam Deck style: the focused tile is big, the rest small, bottoms lined up.
val SmallTileW = 128.dp
val SmallTileH = 72.dp
val BigTileW = 288.dp
val BigTileH = 162.dp

/** Size of a tile that grows when focused. */
@Composable
private fun tileSize(focused: Boolean) = Pair(
    animateDpAsState(if (focused) BigTileW else SmallTileW, tween(240, easing = FastOutSlowInEasing), label = "w").value,
    animateDpAsState(if (focused) BigTileH else SmallTileH, tween(240, easing = FastOutSlowInEasing), label = "h").value,
)

/** Scrolls the focused tile to the row's left edge (where the title sits), like the Deck. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberPinStart(edgePx: Float) = remember(edgePx) {
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = offset - edgePx
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsRow(
    apps: List<InstalledApp>,
    catalog: AppCatalog,
    onEdit: (InstalledApp) -> Unit,
    onAllApps: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
    onFocus: (InstalledApp) -> Unit = {},
    focusPkg: String? = null,
    refocus: Boolean = false,
) {
    val listState = rememberLazyListState()
    // The tile the cursor lands on: the last app opened, or the first when it isn't in the row.
    val target = apps.indexOfFirst { it.packageName == focusPkg }.coerceAtLeast(0)
    // Each time home comes up, put the cursor on that tile.
    LaunchedEffect(refocus, apps.map { it.packageName }, target) {
        if (!refocus || apps.isEmpty()) return@LaunchedEffect
        listState.scrollToItem(target)
        withFrameNanos { }
        runCatching { firstFocus?.requestFocus() }
    }
    val edgePx = with(LocalDensity.current) { EdgePad.toPx() }
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberPinStart(edgePx)) {
        LazyRow(
            modifier = modifier,
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom,
            // Room above for the glow; the row is as tall as the big tile.
            contentPadding = PaddingValues(start = EdgePad, end = EdgePad, top = 14.dp, bottom = 12.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.packageName }) { i, app ->
                var focused by remember { mutableStateOf(false) }
                val (w, h) = tileSize(focused)
                AppTile(
                    app, catalog, onClick = { catalog.launch(app.packageName) }, onLongClick = { onEdit(app) },
                    width = w, height = h, focusScale = 1f,
                    modifier = (if (i == target && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                        .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus(app) },
                )
            }
            item(key = "all-apps") {
                var focused by remember { mutableStateOf(false) }
                val (w, h) = tileSize(focused)
                FocusTile(w, h, onClick = onAllApps, focusScale = 1f, modifier = Modifier.onFocusChanged { focused = it.isFocused }) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.all_apps), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun RowTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = TextSecondary,
        modifier = Modifier.padding(start = EdgePad, bottom = 2.dp),
    )
}
