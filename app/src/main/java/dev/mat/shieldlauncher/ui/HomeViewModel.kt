package dev.mat.shieldlauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.AppRowModel
import dev.mat.shieldlauncher.apps.AppRowPrefs
import dev.mat.shieldlauncher.apps.AppRowStore
import dev.mat.shieldlauncher.apps.InstalledApp
import dev.mat.shieldlauncher.apps.ManualOrder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import dev.mat.shieldlauncher.apps.UsageSnapshot
import dev.mat.shieldlauncher.apps.UsageRepository
import dev.mat.shieldlauncher.apps.Usage
import dev.mat.shieldlauncher.LauncherApp
import dev.mat.shieldlauncher.history.ContinueCard
import dev.mat.shieldlauncher.history.WatchEntry
import dev.mat.shieldlauncher.history.WatchNextEntry
import dev.mat.shieldlauncher.history.WatchNextRepository
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.mat.shieldlauncher.media.NowPlaying
import dev.mat.shieldlauncher.media.NowPlayingRepository
import dev.mat.shieldlauncher.weather.Weather
import dev.mat.shieldlauncher.weather.WeatherRepository
import dev.mat.shieldlauncher.plex.ContinueWatchingRepository
import dev.mat.shieldlauncher.plex.DataStoreTokenStore
import dev.mat.shieldlauncher.plex.PlexAuth
import dev.mat.shieldlauncher.plex.PlexClient
import dev.mat.shieldlauncher.plex.PlexState
import dev.mat.shieldlauncher.plex.PlexSession
import dev.mat.shieldlauncher.plex.PlexSessionStore
import dev.mat.shieldlauncher.plex.discoverServer
import dev.mat.shieldlauncher.plex.defaultHttp
import dev.mat.shieldlauncher.plex.plexClientId
import kotlinx.coroutines.runBlocking



/** How long home waits without input before going to idle mode. */
const val IDLE_AFTER_MS = 2 * 60_000L

/** How long a closed music app gets to start playing before it's opened instead. */
private const val RESUME_WAIT_MS = 7_000L

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    val catalog = AppCatalog(app)
    private val rowStore = AppRowStore(app)

    private val usageRepo = UsageRepository(app)
    /** Android's usage statistics, re-read each time home comes up. */
    val usage = MutableStateFlow(UsageSnapshot())

    /** When each app was last used: opened from here, or (with usage access) any other way. */
    val openedAt: StateFlow<Map<String, Long>> =
        combine(rowStore.openedAt, usage) { own, u -> Usage.merge(own, u.lastUsed) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val installed: StateFlow<List<InstalledApp>> =
        catalog.changes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Where the owner last moved tiles to; held in memory so quick moves don't wait for the disk. */
    private val manualOrder = MutableStateFlow<ManualOrder?>(null)

    /** The row, most recently opened first. */
    val apps: StateFlow<List<InstalledApp>> =
        combine(rowStore.prefs, installed, openedAt, rowStore.addedAt, manualOrder) { prefs, inst, opened, added, manual ->
            AppRowModel.shownRow(prefs, inst, Usage.merge(opened, added), manual)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val http = defaultHttp()
    private val clientId by lazy { runBlocking { plexClientId(app) } }
    private val tokens = DataStoreTokenStore(app)
    private val sessions = PlexSessionStore(app)
    private val plexApi by lazy { PlexClient(http, clientId) }
    val plexAuth by lazy { PlexAuth(http, clientId) }
    private val continueRepo by lazy { ContinueWatchingRepository(plexApi, tokens, viewModelScope) }
    val plex: StateFlow<PlexState> get() = continueRepo.state
    private var session: PlexSession? = null
    private var rediscovering = false

    val weather: StateFlow<Weather?> = WeatherRepository(http).weather
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val launcher = app as LauncherApp
    val history = launcher.history
    val nowPlayingRepo = launcher.nowPlaying.also { it.start() }

    /** What apps posted to Android TV's Watch next list, with links to the exact episode. */
    val watchNext: StateFlow<List<WatchNextEntry>> =
        // Plex posts nothing there, so its server is asked directly.
        combine(WatchNextRepository(app).entries, plex) { posted, p -> posted + (p as? PlexState.Ready)?.items.orEmpty() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val continueRemoved: StateFlow<Map<String, Long>> =
        rowStore.continueRemoved.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun openCard(card: ContinueCard) {
        if (card.link != null && catalog.openLink(card.packageName, card.link)) return
        val seen = history.items.value.firstOrNull { it.packageName == card.packageName && it.title == card.title }
        if (seen != null) openHistory(seen) else catalog.launch(card.packageName)
    }

    fun removeCard(card: ContinueCard) {
        viewModelScope.launch { rowStore.setContinueRemoved(card.key, System.currentTimeMillis()) }
        // Our own record too; it may carry a slightly different title.
        history.items.value.filter { it.packageName == card.packageName }.forEach { history.remove(it) }
    }

    fun openHistory(e: WatchEntry) { launcher.resume(e) { catalog.launch(it) } }
    fun removeHistory(e: WatchEntry) { history.remove(e) }

    /** Whether the All apps grid is showing; Home always closes it. */
    var showAll by mutableStateOf(false)

    /** Editing the row (move, remove); leaving or pressing Home ends it. */
    var rowEdit by mutableStateOf(RowEdit.Off)

    fun onHome() { showAll = false; rowEdit = RowEdit.Off }

    /** Whether home is on screen; the rows hide on leaving so returning can fade them in cleanly. */
    var homeVisible by mutableStateOf(false)

    fun onLeftHome() { homeVisible = false; continueRepo.stop(); idle = false; rowEdit = RowEdit.Off }

    /** Idle mode: a big clock over slow artwork after a while with no remote input on home. */
    var idle by mutableStateOf(false)
        private set
    private var lastInputAt = System.currentTimeMillis()

    /** Any remote key. Returns true when it only woke the screen from idle (so it's swallowed). */
    fun onInput(): Boolean {
        lastInputAt = System.currentTimeMillis()
        if (!idle) return false
        idle = false
        return true
    }

    /** When home last came to the front; the row may still reorder while it fades in. */
    var resumedAt = 0L
        private set

    fun onResume() {
        homeVisible = true
        resumedAt = System.currentTimeMillis()
        lastInputAt = System.currentTimeMillis()
        viewModelScope.launch { usage.value = withContext(Dispatchers.IO) { usageRepo.read() } }
        nowPlayingRepo.start()
        refreshPlex()
    }

    /** Music that's playing or paused, else the last song heard. Shows go to the Continue card instead. */
    val nowPlaying: StateFlow<NowPlaying?> = combine(nowPlayingRepo.state, launcher.musicMemory.last) { live, last -> live ?: last }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { rowStore.manualOrder.first()?.let { if (manualOrder.value == null) manualOrder.value = it } }
        viewModelScope.launch {
            while (true) {
                delay(5_000)
                if (homeVisible && !showAll && !idle && System.currentTimeMillis() - lastInputAt > IDLE_AFTER_MS) idle = true
            }
        }
        catalog.onLaunched = { pkg -> viewModelScope.launch { runCatching { rowStore.setOpened(pkg, System.currentTimeMillis()) } } }
        viewModelScope.launch {
            session = sessions.get()?.also(::use)
            plexLoaded = true
            if (session == null) tokens.set(null) // a token without a known server: sign in again
            refreshPlex()
            // The server's address can change: look it up again when it's unreachable.
            plex.collect { if (it == PlexState.Unavailable) rediscover() }
        }
    }

    private fun use(s: PlexSession) { plexApi.base = s.base; plexApi.machineId = s.machineId }

    /** False until the saved sign-in has been read. */
    private var plexLoaded = false

    fun refreshPlex() {
        if (!plexLoaded) return
        if (session == null) { continueRepo.refresh(); return }
        // Still unreachable from last time: it may have moved.
        if (plex.value == PlexState.Unavailable) rediscover()
        continueRepo.refresh()
    }

    fun toggleMusic() {
        val np = nowPlaying.value ?: return
        if (np.live) { nowPlayingRepo.togglePlayPause(); return }
        nowPlayingRepo.resumeClosed(np.packageName)
        viewModelScope.launch {
            // If the app doesn't pick up on its own, open it.
            // Spotify loads the song but can sit at "buffering" until it's opened, so only sound counts.
            val started = withTimeoutOrNull(RESUME_WAIT_MS) {
                while (!nowPlayingRepo.isSounding(np.packageName)) delay(250)
                true
            }
            if (started == null && homeVisible) catalog.launch(np.packageName)
        }
    }

    fun openNowPlaying() { nowPlaying.value?.let { catalog.launch(it.packageName) } }

    private fun rediscover() {
        val s = session ?: return
        if (rediscovering) return
        rediscovering = true
        viewModelScope.launch {
            runCatching { discoverServer(s.userToken, plexAuth, http, clientId) }.getOrNull()?.let { (found, token) ->
                if (found.base != s.base) {
                    sessions.set(found, token); session = found; use(found); continueRepo.refresh()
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
        use(found)
        continueRepo.refresh()
        return true
    }

    private fun editRow(change: (AppRowPrefs) -> AppRowPrefs) = viewModelScope.launch {
        rowStore.save(change(rowStore.prefs.first() ?: AppRowModel.defaults()))
    }

    /** Moves a tile one place; it stays there until the next app is opened, which goes to the front. */
    fun moveApp(pkg: String, delta: Int) {
        val order = AppRowModel.moved(apps.value.map { it.packageName }, pkg, delta)
        val manual = ManualOrder(System.currentTimeMillis(), order)
        manualOrder.value = manual
        viewModelScope.launch { rowStore.setManualOrder(manual) }
    }
    fun hideApp(pkg: String) = editRow { AppRowModel.hide(it, pkg) }
    /** Opens an app from All apps and puts it in the row, where it's now the most recent (far left). */
    fun openFromAllApps(pkg: String) {
        if (catalog.launch(pkg)) editRow { AppRowModel.opened(it, pkg) }
    }
    fun addApp(pkg: String) {
        viewModelScope.launch { rowStore.setAdded(pkg, System.currentTimeMillis()) }
        editRow { AppRowModel.add(it, pkg) }
    }
}
