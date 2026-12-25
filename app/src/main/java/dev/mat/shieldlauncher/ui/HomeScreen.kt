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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.onFocusChanged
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
import dev.mat.shieldlauncher.history.ContinueCard
import dev.mat.shieldlauncher.history.WatchHistory
import dev.mat.shieldlauncher.history.WatchNext
import dev.mat.shieldlauncher.weather.MINNEAPOLIS


/** How long after home appears the row may still take a new order. */
private const val REORDER_WINDOW_MS = 2_000L

private const val IDLE_FADE_MS = 1500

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
        if (!sameApps || !vm.homeVisible || settling || vm.rowEdit != RowEdit.Off) apps = latestApps
    }
    val installed by vm.installed.collectAsStateWithLifecycle()
    val openedAt by vm.openedAt.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val nowPlaying by vm.nowPlaying.collectAsStateWithLifecycle()
    val plex by vm.plex.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf<InstalledApp?>(null) }
    var focused by remember { mutableStateOf<ContinueItem?>(null) }
    var connecting by remember { mutableStateOf(false) }
    val tileRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val tileFocus = { pkg: String -> tileRequesters.getOrPut(pkg) { FocusRequester() } }
    val editButtons = remember { FocusRequester() }
    val firstWatch = remember { FocusRequester() }
    // The app whose banner is blurred behind everything; stays put when focus leaves the rows.
    var backdropPkg by remember { mutableStateOf<String?>(null) }
    val history by vm.history.items.collectAsStateWithLifecycle()
    val visibleHistory = remember(history) {
        if (CONTINUE_WATCHING_ENABLED) WatchHistory.visible(history, System.currentTimeMillis()) else emptyList()
    }
    var focusedWatch by remember { mutableStateOf<WatchEntry?>(null) }
    var editingWatch by remember { mutableStateOf<WatchEntry?>(null) }
    val watchNext by vm.watchNext.collectAsStateWithLifecycle()
    val continueRemoved by vm.continueRemoved.collectAsStateWithLifecycle()
    // The highlighted app's own last show, if it has one.
    val continueCard = remember(history, watchNext, continueRemoved, vm.homeVisible, backdropPkg) {
        backdropPkg?.let { WatchNext.cardFor(it, watchNext, history, continueRemoved, System.currentTimeMillis()) }
    }
    // Playing music keeps its controls whatever is highlighted; paused music only shows for its own
    // app, or while the cursor is on the controls (so pausing doesn't pull them away).
    var musicFocused by remember { mutableStateOf(false) }
    val showMusic = nowPlaying?.let { it.isPlaying || it.packageName == backdropPkg || musicFocused } == true
    LaunchedEffect(showMusic) { if (!showMusic) musicFocused = false }
    var editingCard by remember { mutableStateOf<ContinueCard?>(null) }
    var cardFocused by remember { mutableStateOf(false) }
    val cardArt = rememberCardArt(continueCard, vm.history.artDir)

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
        AllAppsScreen(installed, vm.catalog, onOpen = { vm.openFromAllApps(it.packageName) }, onAddToRow = { adding = it }, onBack = { vm.showAll = false })
    } else {
        // Steam Deck layout: blurred artwork across the top under the clock, then at the bottom the
        // focused app's name and the row on the bottom edge.
        Box(Modifier.fillMaxSize()) {
        // While music plays, its album art is the background; on the Continue card, the episode's.
        val albumArt = nowPlaying?.takeIf { it.isPlaying }?.art
        val music = albumArt ?: cardArt?.takeIf { cardFocused && !showMusic }
        SlowClock.Run()
        // Once idle mode has faded in over it, home isn't drawn at all.
        var covered by remember { mutableStateOf(false) }
        LaunchedEffect(vm.idle) { covered = false; if (vm.idle) { delay(IDLE_FADE_MS + 100L); covered = true } }
        Box(Modifier.fillMaxSize().drawWithContent { if (!covered) drawContent() }) {
        Backdrop(backdropPkg, vm.catalog, music = music, musicDetail = if (albumArt != null) 256 else 420)
        Column(Modifier.fillMaxSize()) {
            TopBar(weather, MINNEAPOLIS.name, Modifier.rise(topIn)) {
                // Music controls, or a show to pick back up.
                if (showMusic) {
                    NowPlayingStrip(nowPlaying, onOpen = vm::openNowPlaying, onToggle = vm::toggleMusic, onNext = vm.nowPlayingRepo::skipNext,
                        modifier = Modifier.onFocusChanged { musicFocused = it.hasFocus })
                } else {
                    continueCard?.let { c ->
                        ContinueStrip(
                            c, installed.firstOrNull { it.packageName == c.packageName }?.label, vm.history.artDir,
                            onOpen = { vm.openCard(c) }, onLongClick = { editingCard = c }, onFocus = { cardFocused = it },
                        )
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
                val picked = apps.firstOrNull { it.packageName == backdropPkg }
                // Back onto the picked tile before editing ends, so the cursor stays on it.
                val endEdit = {
                    picked?.let { runCatching { tileFocus(it.packageName).requestFocus() } }
                    vm.rowEdit = RowEdit.Off
                }
                if (vm.rowEdit != RowEdit.Off && picked != null) {
                    RowEditBar(
                        picked.label, vm.rowEdit, editButtons, tileFocus(picked.packageName),
                        onMove = { vm.rowEdit = RowEdit.Move },
                        onRemove = {
                            // The cursor goes to the neighbour, which takes the removed tile's place.
                            val i = apps.indexOf(picked)
                            val next = apps.getOrNull(i + 1) ?: apps.getOrNull(i - 1)
                            if (next == null) vm.rowEdit = RowEdit.Off
                            else {
                                backdropPkg = next.packageName
                                runCatching { tileFocus(next.packageName).requestFocus() }
                            }
                            vm.hideApp(picked.packageName)
                        },
                        onDone = endEdit,
                        modifier = Modifier.rise(rowsIn),
                    )
                } else {
                    AppTitle(picked?.label, openedAt[backdropPkg], usage.recentForegroundMs[backdropPkg], Modifier.rise(rowsIn))
                }
                // The buttons go away when moving starts or editing ends: put the cursor back on the tile.
                LaunchedEffect(vm.rowEdit) {
                    val pkg = backdropPkg
                    if (pkg != null && vm.homeVisible) runCatching { tileFocus(pkg).requestFocus() }
                }
                BackHandler(vm.rowEdit != RowEdit.Off) {
                    if (vm.rowEdit == RowEdit.Move) vm.rowEdit = RowEdit.Select else endEdit()
                }
                AppsRow(
                    modifier = Modifier.rise(rowsIn), apps = apps, catalog = vm.catalog,
                    onAllApps = { vm.showAll = true }, tileFocus = tileFocus, onFocus = { backdropPkg = it.packageName },
                    // The cursor starts on the far-left app: the most recently used.
                    focusPkg = apps.firstOrNull()?.packageName, refocus = vm.homeVisible && visibleHistory.isEmpty(),
                    edit = vm.rowEdit, picked = backdropPkg, editButtons = editButtons,
                    onEdit = { vm.rowEdit = it }, onMove = vm::moveApp,
                )
            }
        }
        }
        // Idle mode fades in over everything after a while with no input; any key wakes it.
        AnimatedVisibility(vm.idle, enter = fadeIn(tween(IDLE_FADE_MS)), exit = fadeOut(tween(350))) {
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

    editingCard?.let { c ->
        ActionDialog(
            c.title,
            listOf(
                stringResource(R.string.open) to { vm.openCard(c) },
                stringResource(R.string.remove) to { vm.removeCard(c) },
            ),
            onDismiss = { editingCard = null },
        )
    }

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

    adding?.let { app ->
        ActionDialog(
            app.label,
            listOf(
                stringResource(R.string.open) to { vm.openFromAllApps(app.packageName) },
                stringResource(R.string.add_to_row) to { vm.addApp(app.packageName); Unit },
            ),
            onDismiss = { adding = null },
        )
    }
}
