package dev.mat.shieldlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.InstalledApp
import dev.mat.shieldlauncher.ui.theme.Background
import dev.mat.shieldlauncher.ui.theme.TextPrimary
import dev.mat.shieldlauncher.ui.theme.TextSecondary

@Composable
fun AllAppsScreen(
    apps: List<InstalledApp>,
    catalog: AppCatalog,
    onOpen: (InstalledApp) -> Unit,
    onAddToRow: (InstalledApp) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val first = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().background(Background).padding(top = 28.dp)) {
        Text(
            stringResource(R.string.all_apps),
            style = MaterialTheme.typography.headlineMedium, color = TextPrimary,
            modifier = Modifier.padding(start = EdgePad, bottom = 8.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = EdgePad, vertical = 12.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.packageName }) { i, app ->
                Column {
                    AppTile(
                        app, catalog,
                        onClick = { onOpen(app) },
                        onLongClick = { onAddToRow(app) },
                        modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                    )
                    Text(app.label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
                }
            }
        }
    }
    LaunchedEffect(apps.isNotEmpty()) { if (apps.isNotEmpty()) runCatching { first.requestFocus() } }
}
