package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.InstalledApp
import dev.mat.shieldlauncher.ui.theme.TextSecondary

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
    Column(modifier) {
        RowTitle(stringResource(R.string.row_apps))
        val listState = rememberLazyListState()
        // The tile the cursor lands on: the last app opened, or the first when it isn't in the row.
        val target = apps.indexOfFirst { it.packageName == focusPkg }.coerceAtLeast(0)
        // Each time home comes up, open at the start of the row and put the cursor on that tile,
        // scrolling only if it's off screen.
        LaunchedEffect(refocus, apps.map { it.packageName }, target) {
            if (!refocus || apps.isEmpty()) return@LaunchedEffect
            listState.scrollToItem(0)
            if (listState.layoutInfo.visibleItemsInfo.none { it.index == target && it.offset + it.size <= listState.layoutInfo.viewportEndOffset }) {
                listState.scrollToItem(target)
            }
            withFrameNanos { }
            runCatching { firstFocus?.requestFocus() }
        }
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = EdgePad, vertical = 10.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.packageName }) { i, app ->
                var focused by remember { mutableStateOf(false) }
                val labelAlpha by animateFloatAsState(if (focused) 1f else 0f, tween(220), label = "label")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppTile(
                        app, catalog, onClick = { catalog.launch(app.packageName) }, onLongClick = { onEdit(app) },
                        modifier = (if (i == target && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus(app) },
                    )
                    Text(
                        app.label, maxLines = 1, fontSize = 13.sp, color = TextSecondary,
                        modifier = Modifier.padding(top = 10.dp).width(AppTileW).alpha(labelAlpha),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item(key = "all-apps") {
                FocusTile(AppTileW, AppTileH, onClick = onAllApps) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.all_apps), style = MaterialTheme.typography.titleMedium)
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
