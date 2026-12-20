package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.apps.InstalledApp
import dev.mat.shieldlauncher.plex.ContinueItem
import dev.mat.shieldlauncher.ui.theme.Background

@Composable
fun HomeScreen(vm: HomeViewModel) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val installed by vm.installed.collectAsStateWithLifecycle()
    var showAll by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InstalledApp?>(null) }
    var adding by remember { mutableStateOf<InstalledApp?>(null) }
    val plex by vm.plex.collectAsStateWithLifecycle()
    var focused by remember { mutableStateOf<ContinueItem?>(null) }
    var connecting by remember { mutableStateOf(false) }

    if (showAll) {
        AllAppsScreen(installed, vm.catalog, onAddToRow = { adding = it }, onBack = { showAll = false })
    } else {
        Box(Modifier.fillMaxSize().background(Background)) {
            Column(Modifier.padding(top = 200.dp)) {
                ContinueRow(plex, onOpen = vm::openPlex, onConnect = { connecting = true }, onRetry = vm::refreshPlex, onFocus = { focused = it })
                FocusedDetail(focused)
                AppsRow(apps, vm.catalog, onEdit = { editing = it }, onAllApps = { showAll = true })
            }
        }
    }

    if (connecting) ConnectPlexDialog(vm.plexAuth, onToken = vm::signIn, onDone = { connecting = false })

    editing?.let { app ->
        ActionDialog(
            app.label,
            editOptions(
                onLeft = { vm.moveApp(app.packageName, -1) },
                onRight = { vm.moveApp(app.packageName, 1) },
                onHide = { vm.hideApp(app.packageName) },
            ),
            onDismiss = { editing = null },
        )
    }
    adding?.let { app ->
        ActionDialog(
            app.label,
            listOf(
                stringResource(R.string.open) to { vm.catalog.launch(app.packageName); Unit },
                stringResource(R.string.add_to_row) to { vm.addApp(app.packageName); Unit },
            ),
            onDismiss = { adding = null },
        )
    }
}
