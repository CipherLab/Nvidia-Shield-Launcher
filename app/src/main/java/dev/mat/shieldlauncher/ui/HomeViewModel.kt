package dev.mat.shieldlauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.AppRowModel
import dev.mat.shieldlauncher.apps.AppRowPrefs
import dev.mat.shieldlauncher.apps.AppRowStore
import dev.mat.shieldlauncher.apps.InstalledApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import dev.mat.shieldlauncher.LauncherApp
import dev.mat.shieldlauncher.history.WatchEntry
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.mat.shieldlauncher.media.NowPlaying
import dev.mat.shieldlauncher.media.NowPlayingRepository
import dev.mat.shieldlauncher.weather.Weather
import dev.mat.shieldlauncher.weather.WeatherRepository
import dev.mat.shieldlauncher.plex.ContinueItem
import dev.mat.shieldlauncher.plex.ContinueWatchingRepository
import dev.mat.shieldlauncher.plex.DataStoreTokenStore
import dev.mat.shieldlauncher.plex.PlexAuth
import dev.mat.shieldlauncher.plex.PlexClient
import dev.mat.shieldlauncher.plex.PlexLauncher
import dev.mat.shieldlauncher.plex.PlexState
import dev.mat.shieldlauncher.plex.PlexSession
import dev.mat.shieldlauncher.plex.PlexSessionStore
import dev.mat.shieldlauncher.plex.discoverServer
import dev.mat.shieldlauncher.plex.defaultHttp
import dev.mat.shieldlauncher.plex.plexClientId
import kotlinx.coroutines.runBlocking

/** Plex continue-watching is parked until the server's home address is known (owner, 2026-12-20). */
const val PLEX_ENABLED = false


class HomeViewModel(app: Application) : AndroidViewModel(app) {
    val catalog = AppCatalog(app)
    private val rowStore = AppRowStore(app)

    /** Home puts the cursor back on this app each time it comes up. */
    val lastApp: StateFlow<String?> = rowStore.lastApp.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val openedAt: StateFlow<Map<String, Long>> = rowStore.openedAt.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val installed: StateFlow<List<InstalledApp>> =
        catalog.changes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The row, most recently opened first. */
    val apps: StateFlow<List<InstalledApp>> =
        combine(rowStore.prefs, installed, rowStore.openedAt) { prefs, inst, opened ->
            AppRowModel.byRecent(AppRowModel.visibleRow(prefs, inst), opened)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val http = defaultHttp()
    private val clientId by lazy { runBlocking { plexClientId(app) } }
    private val tokens = DataStoreTokenStore(app)
    private val sessions = PlexSessionStore(app)
    private val plexApi by lazy { PlexClient(http, clientId) }
    val plexAuth by lazy { PlexAuth(http, clientId) }
    private val plexLauncher = PlexLauncher(app)
    private val continueRepo by lazy { ContinueWatchingRepository(plexApi, tokens, viewModelScope) }
    val plex: StateFlow<PlexState> = if (PLEX_ENABLED) continueRepo.state else MutableStateFlow(PlexState.Ready(emptyList()))
    private var session: PlexSession? = null
    private var rediscovering = false

    val weather: StateFlow<Weather?> = WeatherRepository(http).weather
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val launcher = app as LauncherApp
    val history = launcher.history
    val nowPlayingRepo = launcher.nowPlaying.also { it.start() }

    fun openHistory(e: WatchEntry) { launcher.resume(e) { catalog.launch(it) } }
    fun removeHistory(e: WatchEntry) { history.remove(e) }

    /** Whether the All apps grid is showing; Home always closes it. */
    var showAll by mutableStateOf(false)

    fun onHome() { showAll = false }

    /** Whether home is on screen; the rows hide on leaving so returning can fade them in cleanly. */
    var homeVisible by mutableStateOf(false)

    fun onLeftHome() { homeVisible = false }

    fun onResume() {
        homeVisible = true
        nowPlayingRepo.start()
        refreshPlex()
    }

    val nowPlaying: StateFlow<NowPlaying?> = nowPlayingRepo.state

    init {
        catalog.onLaunched = { pkg -> viewModelScope.launch { runCatching { rowStore.setLastApp(pkg, System.currentTimeMillis()) } } }
        if (PLEX_ENABLED) viewModelScope.launch {
            session = sessions.get()?.also { plexApi.base = it.base }
            if (session == null) tokens.set(null) // a token without a known server: sign in again
            refreshPlex()
            // The server's address can change: look it up again when it's unreachable.
            plex.collect { if (it == PlexState.Unavailable) rediscover() }
        }
    }

    fun refreshPlex() { if (PLEX_ENABLED) continueRepo.refresh() }

    fun openNowPlaying() { nowPlaying.value?.let { catalog.launch(it.packageName) } }

    private fun rediscover() {
        val s = session ?: return
        if (rediscovering) return
        rediscovering = true
        viewModelScope.launch {
            runCatching { discoverServer(s.userToken, plexAuth, http, clientId) }.getOrNull()?.let { (found, token) ->
                if (found.base != s.base) {
                    sessions.set(found, token); session = found; plexApi.base = found.base; refreshPlex()
                }
            }
            rediscovering = false
        }
    }

    /** Called with the user's token from the link-code sign-in. */
    suspend fun signIn(userToken: String): Boolean {
        val (found, token) = runCatching { discoverServer(userToken, plexAuth, http, clientId) }.getOrNull() ?: return false
        sessions.set(found, token)
        session = found
        plexApi.base = found.base
        refreshPlex()
        return true
    }

    fun openPlex(item: ContinueItem) = plexLauncher.open(item, session?.machineId)

    private fun editRow(change: (AppRowPrefs) -> AppRowPrefs) = viewModelScope.launch {
        rowStore.save(change(rowStore.prefs.first() ?: AppRowModel.defaults()))
    }

    fun moveApp(pkg: String, delta: Int) = editRow { AppRowModel.move(it, pkg, delta, installed.value.map { a -> a.packageName }.toSet()) }
    fun hideApp(pkg: String) = editRow { AppRowModel.hide(it, pkg) }
    fun addApp(pkg: String) = editRow { AppRowModel.add(it, pkg) }
}
