package dev.mat.shieldlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mat.shieldlauncher.R
import dev.mat.shieldlauncher.CONTINUE_WATCHING_ENABLED
import dev.mat.shieldlauncher.apps.InstalledApp
import dev.mat.shieldlauncher.plex.ContinueItem
import dev.mat.shieldlauncher.history.WatchEntry
import dev.mat.shieldlauncher.history.WatchHistory
import dev.mat.shieldlauncher.weather.MINNEAPOLIS


/** How long after home appears the row may still take a new order. */
private const val REORDER_WINDOW_MS = 2_000L

/** How far the row (its reflections) runs off the bottom of the screen. */
private val BottomBleed = 10.dp

@Composable
fun HomeScreen(vm: HomeViewModel) {
    val latestApps by vm.apps.collectAsStateWithLifecycle()
    // The row as shown. A new order (an app just opened moves to the front) waits until home is
    // off screen or still fading in, so the tile doesn't jump left just before the app opens.
    // Apps added, removed or hidden show at once.
    var apps by remember { mutableStateOf(latestApps) }
    LaunchedEffect(latestApps, vm.homeVisible) {
        val sameApps = apps.map { it.packageName }.toSet() == latestApps.map { it.packageName }.toSet()
        val settling = System.currentTimeMillis() - vm.resumedAt < REORDER_WINDOW_MS
        if (!sameApps || !vm.homeVisible || settling) apps = latestApps
    }
    val installed by vm.installed.collectAsStateWithLifecycle()
    val openedAt by vm.openedAt.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val nowPlaying by vm.nowPlaying.collectAsStateWithLifecycle()
    val plex by vm.plex.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<InstalledApp?>(null) }
    var adding by remember { mutableStateOf<InstalledApp?>(null) }
    var focused by remember { mutableStateOf<ContinueItem?>(null) }
    var connecting by remember { mutableStateOf(false) }
    val firstApp = remember { FocusRequester() }
    val firstWatch = remember { FocusRequester() }
    // The app whose banner is blurred behind everything; stays put when focus leaves the rows.
    var backdropPkg by remember { mutableStateOf<String?>(null) }
    val history by vm.history.items.collectAsStateWithLifecycle()
    val visibleHistory = remember(history) {
        if (CONTINUE_WATCHING_ENABLED) WatchHistory.visible(history, System.currentTimeMillis()) else emptyList()
    }
    var focusedWatch by remember { mutableStateOf<WatchEntry?>(null) }
    var editingWatch by remember { mutableStateOf<WatchEntry?>(null) }
    // Re-checked each time home comes up, so a show older than a day drops off.
    val continueCard = remember(history, nowPlaying, vm.homeVisible) {
        WatchHistory.continueCard(history, System.currentTimeMillis(), nowPlaying?.let { it.packageName to it.title })
    }

    // Each part fades in and rises a little when home comes to the front, staggered: clock,
    // then rows, then now-playing. Hidden instantly on leaving, so returning never blinks.
    @Composable
    fun entrance(delay: Int) = animateFloatAsState(
        targetValue = if (vm.homeVisible) 1f else 0f,
        animationSpec = if (vm.homeVisible) tween(600, delayMillis = 150 + delay, easing = EaseOutCubic) else snap(),
        label = "enter$delay",
    )
    val topIn by entrance(0)
    val rowsIn by entrance(90)
    fun Modifier.rise(v: Float) = graphicsLayer { alpha = v; translationY = (1f - v) * 24.dp.toPx() }

    if (vm.showAll) {
        AllAppsScreen(installed, vm.catalog, onAddToRow = { adding = it }, onBack = { vm.showAll = false })
    } else {
        // Steam Deck layout: blurred artwork across the top under the clock, then at the bottom the
        // focused app's name and the row on the bottom edge.
        Box(Modifier.fillMaxSize()) {
        // While music plays, its album art is the background.
        val music = nowPlaying?.takeIf { it.isPlaying }?.art
        Backdrop(backdropPkg, vm.catalog, music = music)
        Column(Modifier.fillMaxSize()) {
            TopBar(weather, MINNEAPOLIS.name, Modifier.rise(topIn)) {
                // What's playing; when nothing is, the last show watched, to pick back up.
                if (nowPlaying != null) {
                    NowPlayingStrip(nowPlaying, onOpen = vm::openNowPlaying, onToggle = vm.nowPlayingRepo::togglePlayPause, onNext = vm.nowPlayingRepo::skipNext)
                } else {
                    continueCard?.let { e ->
                        ContinueStrip(e, vm.history.artDir, onOpen = { vm.openHistory(e) }, onLongClick = { editingWatch = e })
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            // Pushed down so the tiles run off the bottom edge a little.
            Column(Modifier.offset(y = BottomBleed)) {
                if (PLEX_ENABLED) {
                    ContinueRow(plex, onOpen = vm::openPlex, onConnect = { connecting = true }, onRetry = vm::refreshPlex, onFocus = { focused = it })
                    FocusedDetail(focused)
                }
                HistoryRow(
                    visibleHistory, vm.history.artDir, vm.catalog,
                    onOpen = vm::openHistory, onEdit = { editingWatch = it },
                    onFocus = { focusedWatch = it; backdropPkg = it?.packageName ?: backdropPkg },
                    firstFocus = firstWatch,
                )
                if (visibleHistory.isNotEmpty()) {
                    HistoryDetail(focusedWatch, installed.firstOrNull { it.packageName == focusedWatch?.packageName }?.label)
                    Spacer(Modifier.height(10.dp))
                }
                AppTitle(
                    apps.firstOrNull { it.packageName == backdropPkg }?.label, openedAt[backdropPkg],
                    usage.recentForegroundMs[backdropPkg],
                    Modifier.rise(rowsIn),
                )
                AppsRow(
                    modifier = Modifier.rise(rowsIn), apps = apps, catalog = vm.catalog, onEdit = { editing = it },
                    onAllApps = { vm.showAll = true }, firstFocus = firstApp, onFocus = { backdropPkg = it.packageName },
                    // The cursor starts on the far-left app: the most recently used.
                    focusPkg = apps.firstOrNull()?.packageName, refocus = vm.homeVisible && visibleHistory.isEmpty(),
                )
            }
        }
        // Idle mode fades in over everything after a while with no input; any key wakes it.
        AnimatedVisibility(vm.idle, enter = fadeIn(tween(1500)), exit = fadeOut(tween(350))) {
            AmbientScreen(backdropPkg, vm.catalog, weather, MINNEAPOLIS.name, nowPlaying, music)
        }
        }
        // Start on the first Continue watching card; without history the Apps row puts the cursor
        // on the last app opened.
        LaunchedEffect(visibleHistory.isNotEmpty()) {
            runCatching { if (visibleHistory.isNotEmpty()) firstWatch.requestFocus() }
        }
    }

    if (connecting) ConnectPlexDialog(vm.plexAuth, onToken = vm::signIn, onDone = { connecting = false })

    editingWatch?.let { e ->
        ActionDialog(
            e.title,
            listOf(
                stringResource(R.string.open) to { vm.openHistory(e) },
                stringResource(R.string.remove) to { vm.removeHistory(e) },
            ),
            onDismiss = { editingWatch = null },
        )
    }

    editing?.let { app ->
        ActionDialog(
            app.label,
            // The row orders itself by last opened, so hiding is the only edit.
            editOptions(onHide = { vm.hideApp(app.packageName) }),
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
