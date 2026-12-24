package dev.mat.shieldlauncher.ui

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.InstalledApp
import dev.mat.shieldlauncher.ui.theme.TextSecondary

// Steam Deck style: the most recent app is a wide banner, the rest tall capsules, all one height.
val RowTileH = 150.dp
val WideTileW = 267.dp
val CapsuleW = 100.dp
/** Extra space after the wide tile, on top of the row's normal spacing. */
val WideGap = 14.dp

/**
 * Scrolls only when the focused tile would be off screen, and only far enough to show it whole
 * (keeping the side margins). Always pinning it to the left edge pushed the wide first tile
 * mostly off screen one step in.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberKeepInView(edgePx: Float) = remember(edgePx) {
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) =
            RowScroll.distance(offset, size, containerSize, edgePx)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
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
    // The tile the cursor lands on when home comes up: [focusPkg] (home passes the far-left,
    // most recently used app), or the first when it isn't in the row.
    val target = apps.indexOfFirst { it.packageName == focusPkg }.coerceAtLeast(0)
    // Each time home comes up, put the cursor on that tile.
    LaunchedEffect(refocus, apps.map { it.packageName }, target) {
        if (!refocus || apps.isEmpty()) return@LaunchedEffect
        listState.scrollToItem(target)
        withFrameNanos { }
        runCatching { firstFocus?.requestFocus() }
    }
    val edgePx = with(LocalDensity.current) { EdgePad.toPx() }
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberKeepInView(edgePx)) {
        LazyRow(
            // Coming back down from the top bar lands on the tile you left, not whichever is
            // geometrically closest to the button above.
            modifier = modifier.focusRestorer { firstFocus ?: FocusRequester.Default },
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom,
            // Room above the tiles for the focused one to grow into; below, their reflections run off the screen.
            contentPadding = PaddingValues(start = EdgePad, end = EdgePad, top = 14.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.packageName }) { i, app ->
                val w = if (i == 0) WideTileW else CapsuleW
                Reflected(
                    w,
                    Modifier.animateItem()
                        // A wider gap after the wide tile, so the first capsule doesn't crowd it.
                        .then(if (i == 0) Modifier.padding(end = WideGap) else Modifier),
                ) {
                    AppTile(
                        app, catalog, onClick = { catalog.launch(app.packageName) }, onLongClick = { onEdit(app) },
                        width = w, height = RowTileH, focusScale = 1.1f, capsule = i != 0,
                        modifier = (if (i == target && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                            .onFocusChanged { if (it.isFocused) onFocus(app) },
                    )
                }
            }
            item(key = "all-apps") {
                Reflected(CapsuleW) {
                    FocusTile(CapsuleW, RowTileH, onClick = onAllApps, focusScale = 1.1f) {
                        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.all_apps), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                        }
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
