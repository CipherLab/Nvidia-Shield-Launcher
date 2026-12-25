package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import dev.mat.shieldlauncher.sound.UiSounds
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
/** Brightness of the tiles that aren't picked while editing. */
private const val DIMMED = 0.4f
/** How much the focused tile, and its reflection, grow. */
private const val GROW = 1.1f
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
    onAllApps: () -> Unit,
    /** Each tile's own focus handle, by package. */
    tileFocus: (String) -> FocusRequester,
    modifier: Modifier = Modifier,
    onFocus: (InstalledApp) -> Unit = {},
    focusPkg: String? = null,
    refocus: Boolean = false,
    edit: RowEdit = RowEdit.Off,
    /** The tile being edited; it stays bright while the others dim. */
    picked: String? = null,
    editButtons: FocusRequester = FocusRequester.Default,
    onEdit: (RowEdit) -> Unit = {},
    onMove: (String, Int) -> Unit = { _, _ -> },
) {
    val listState = rememberLazyListState()
    // The tile the cursor lands on when home comes up: [focusPkg] (home passes the far-left,
    // most recently used app), or the first when it isn't in the row.
    val target = apps.indexOfFirst { it.packageName == focusPkg }.coerceAtLeast(0)
    // Each time home comes up, put the cursor on that tile.
    LaunchedEffect(refocus, apps.map { it.packageName }, target) {
        if (!refocus || apps.isEmpty() || edit != RowEdit.Off) return@LaunchedEffect
        listState.scrollToItem(target)
        withFrameNanos { }
        runCatching { tileFocus(apps[target].packageName).requestFocus() }
    }
    val edgePx = with(LocalDensity.current) { EdgePad.toPx() }
    val order = apps.map { it.packageName }
    // Moving a tile: the list would otherwise scroll along with whichever tile was first.
    val lastOrder = remember { arrayOf(order) }
    SideEffect {
        if (edit == RowEdit.Move && lastOrder[0] != order) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        lastOrder[0] = order
    }
    // ...and then only as far as it takes to keep the moved tile in view.
    LaunchedEffect(order) {
        if (edit != RowEdit.Move) return@LaunchedEffect
        withFrameNanos { }
        val info = listState.layoutInfo
        val tile = info.visibleItemsInfo.firstOrNull { it.key == picked } ?: return@LaunchedEffect
        val width = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
        val by = RowScroll.distance((tile.offset - info.viewportStartOffset).toFloat(), tile.size.toFloat(), width, edgePx)
        if (by != 0f) listState.animateScrollBy(by)
    }
    // Entered by holding OK: letting go of that press isn't a click.
    val armed = remember { booleanArrayOf(false) }
    fun Modifier.editKeys() = onPreviewKeyEvent { e ->
        val down = e.type == KeyEventType.KeyDown
        if (e.isOk && down && e.nativeKeyEvent.repeatCount == 0) armed[0] = true
        if (edit != RowEdit.Move || picked == null) return@onPreviewKeyEvent false
        when {
            e.key == Key.DirectionLeft || e.key == Key.DirectionRight -> {
                if (down) { UiSounds.moved(); onMove(picked, if (e.key == Key.DirectionLeft) -1 else 1) }
                true
            }
            e.isOk || e.key == Key.DirectionUp || e.key == Key.DirectionDown -> {
                // Placed on release, so the release doesn't click the tile.
                if (!down) { UiSounds.selected(); onEdit(RowEdit.Select) }
                true
            }
            else -> false
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberKeepInView(edgePx)) {
        LazyRow(
            // Coming back down from the top bar lands on the tile you left, not whichever is
            // geometrically closest to the button above.
            // Not while editing: there the picked tile is asked for by name, and removing one would
            // otherwise send the cursor back to the tile that's going away.
            modifier = modifier.editKeys().then(
                if (edit != RowEdit.Off) Modifier
                else Modifier.focusRestorer { apps.getOrNull(target)?.let { tileFocus(it.packageName) } ?: FocusRequester.Default },
            ),
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom,
            // Room above the tiles for the focused one to grow into; below, their reflections run off the screen.
            contentPadding = PaddingValues(start = EdgePad, end = EdgePad, top = 14.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.packageName }) { i, app ->
                val w = if (i == 0) WideTileW else CapsuleW
                val bright by animateFloatAsState(if (edit == RowEdit.Off || app.packageName == picked) 1f else DIMMED, label = "dim")
                Reflected(
                    Modifier.animateItem().graphicsLayer { alpha = bright }
                        // A wider gap after the wide tile, so the first capsule doesn't crowd it.
                        .then(if (i == 0) Modifier.padding(end = WideGap) else Modifier),
                    focusScale = GROW,
                ) {
                    AppTile(
                        app, catalog, 
                        onClick = {
                            if (edit == RowEdit.Off) catalog.launch(app.packageName)
                            else if (armed[0]) editButtons.requestFocus()
                        },
                        onLongClick = { if (edit == RowEdit.Off) { armed[0] = false; onEdit(RowEdit.Select) } },
                        width = w, height = RowTileH, focusScale = 1f, capsule = i != 0,
                        modifier = Modifier.focusRequester(tileFocus(app.packageName))
                            .focusProperties {
                                if (edit != RowEdit.Off) {
                                    up = editButtons
                                    down = FocusRequester.Cancel
                                    if (i == 0) left = FocusRequester.Cancel
                                    if (i == apps.lastIndex) right = FocusRequester.Cancel
                                }
                            }
                            .onFocusChanged { if (it.isFocused) onFocus(app) },
                    )
                }
            }
            item(key = "all-apps") {
                val bright by animateFloatAsState(if (edit == RowEdit.Off) 1f else DIMMED, label = "dim")
                Reflected(Modifier.graphicsLayer { alpha = bright }, focusScale = GROW) {
                    FocusTile(
                        CapsuleW, RowTileH, onClick = onAllApps, focusScale = 1f,
                        modifier = Modifier.focusProperties { canFocus = edit == RowEdit.Off },
                    ) {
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
