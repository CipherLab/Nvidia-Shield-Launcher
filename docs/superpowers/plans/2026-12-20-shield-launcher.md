# Shield Launcher Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A clean Android TV home screen for one SHIELD: Plex continue-watching, the owner's apps, and a now-playing strip.

**Architecture:** One Gradle module (`:app`), single activity, Jetpack Compose for TV. Pure-Kotlin logic (Plex parsing, row model) is separated from Android glue so it is unit-tested on the JVM. State is exposed as `StateFlow`s from small repositories and collected by one `HomeViewModel`.

**Tech Stack:** Kotlin 2.2.20, AGP 8.13.0, Gradle 8.14.3 (all already cached in `~/.gradle`), compileSdk 36, minSdk 30, `androidx.tv:tv-material`, Compose BOM, Coil 3 (images), OkHttp + kotlinx.serialization (Plex), DataStore Preferences, JUnit 4 + kotlinx-coroutines-test.

**Spec:** `docs/superpowers/specs/2026-12-20-shield-launcher-design.md`

## Global Constraints

- Device: SHIELD Android TV, Android 11 (API 30), UI 1920×1080. Install target is `192.168.2.4:5555` via `adb -s 192.168.2.4:5555`.
- Application ID `dev.mat.shieldlauncher`. Debug-signed with a locally generated key; no keystore or token in git.
- Default app row, in order: `com.plexapp.android`, `com.google.android.youtube.tv`, `com.disney.disneyplus`, `com.nvidia.tegrazone3`, `com.spotify.tv.android`, `com.amazon.amazonvideo.livingroom`, `com.crunchyroll.crunchyroid`.
- Plex server base URL `http://127.0.0.1:32400`. Plex token is never logged and lives only in DataStore.
- No promoted or recommended content anywhere.
- Settings (⚙) is always reachable from the home screen.
- `pm disable-user` on the stock launcher only after the owner says go, in chat.

## Review Focus

1. **Plex not up yet at boot** (the launcher starts before Plex Media Server): the row shows a quiet "Plex unavailable" card and retries every 30 s until it loads. No crash or spinner forever. Test in Task 3 (`refresh retries after connection refused`).
2. **Token revoked or expired (HTTP 401):** the row switches to "Connect Plex" and the stored token is cleared. Test in Task 3 (`401 clears token and reports SignedOut`).
3. **An app in the row is uninstalled:** its tile disappears; it returns to its saved place if reinstalled. Test in Task 2 (`uninstalled pick is skipped but kept`).
4. **Nothing in progress on Plex:** the row is hidden, not an empty box. Test in Task 3 (`empty hub yields empty list`).
5. **Long titles and missing artwork:** text ellipsizes on one line; cards without art show the show title on a dark tile. Test in Task 3 (`missing thumb gives null artUrl`); visual check in Task 5.

---

### Task 1: Project skeleton that installs and can be Home

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `.gitignore`, `local.properties` (git-ignored, `sdk.dir=/home/mat/Android/Sdk`)
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/drawable/banner.xml`, `app/src/main/res/values/strings.xml`
- Create: `app/src/main/java/dev/mat/shieldlauncher/MainActivity.kt`, `.../ui/theme/Theme.kt`
- Create: `README.md` (build, install, undo commands)

**Interfaces:**
- Produces: `MainActivity` hosting `HomeScreen()` composable (placeholder until Task 7); `ShieldTheme { }` composable (dark colour scheme, background `#0E0F12`).

- [ ] **Step 1:** Generate the wrapper with the cached distribution: `~/.gradle/wrapper/dists/gradle-8.14.3-all/*/gradle-8.14.3/bin/gradle wrapper --gradle-version 8.14.3`. Expected: `gradlew` and `gradle/wrapper/` exist.
- [ ] **Step 2:** Manifest: one activity, `launchMode="singleTask"`, `screenOrientation="landscape"`, intent filters `MAIN` + `HOME` + `DEFAULT`, and `MAIN` + `LEANBACK_LAUNCHER`. `<uses-feature android:name="android.software.leanback" android:required="true"/>`, `touchscreen required=false`, `android:banner="@drawable/banner"`. Permissions: `INTERNET`, `QUERY_ALL_PACKAGES`. `onBackPressed` on Home does nothing (a launcher must not close).
- [ ] **Step 3:** Build: `./gradlew :app:assembleDebug`. Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 4:** Install and check it is offered as a Home app: `adb -s 192.168.2.4:5555 install -r app/build/outputs/apk/debug/app-debug.apk` then `adb -s 192.168.2.4:5555 shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME | grep shieldlauncher`. Expected: one match. Launch it with `am start -n dev.mat.shieldlauncher/.MainActivity` and confirm on the TV that a dark screen appears.
- [ ] **Step 5:** Commit `feat: project skeleton installable as a Home app`.

### Task 2: Apps row, All apps grid, ordering

**Files:**
- Create: `app/src/main/java/dev/mat/shieldlauncher/apps/AppRowModel.kt` (pure Kotlin)
- Create: `.../apps/AppCatalog.kt` (PackageManager), `.../apps/AppRowStore.kt` (DataStore)
- Create: `.../ui/AppsRow.kt`, `.../ui/AllAppsScreen.kt`
- Test: `app/src/test/java/dev/mat/shieldlauncher/apps/AppRowModelTest.kt`

**Interfaces:**
- Produces:
  - `data class InstalledApp(val packageName: String, val label: String)`
  - `data class AppRowPrefs(val picks: List<String>, val hidden: Set<String>)`
  - `object AppRowModel { val DEFAULTS: List<String>; fun visibleRow(prefs: AppRowPrefs?, installed: List<InstalledApp>): List<InstalledApp>; fun move(prefs: AppRowPrefs, pkg: String, delta: Int): AppRowPrefs; fun hide(prefs: AppRowPrefs, pkg: String): AppRowPrefs; fun add(prefs: AppRowPrefs, pkg: String): AppRowPrefs }` — `prefs == null` means first run, use `DEFAULTS`.
  - `class AppCatalog(context: Context) { fun installed(): List<InstalledApp>; fun banner(pkg: String): Drawable?; fun launch(pkg: String): Boolean }` — `installed()` queries `LEANBACK_LAUNCHER`, excludes `dev.mat.shieldlauncher`, sorts by label; `banner()` is `getApplicationBanner` falling back to `getApplicationIcon`. Refreshes on `ACTION_PACKAGE_ADDED/REMOVED/CHANGED`.
  - `class AppRowStore(context: Context) { val prefs: Flow<AppRowPrefs?>; suspend fun save(p: AppRowPrefs) }`
  - `@Composable fun AppsRow(apps: List<InstalledApp>, catalog: AppCatalog, onEdit: (InstalledApp) -> Unit, onAllApps: () -> Unit)`; the last tile is "All apps".

- [ ] **Step 1: Write failing tests** in `AppRowModelTest`:
  - `first run uses defaults in order` — `visibleRow(null, installed=all seven + "com.other")` returns exactly the seven default packages in the Global Constraints order.
  - `uninstalled pick is skipped but kept` — prefs picks `[a, b, c]`, installed `[a, c]` → row `[a, c]`; and `AppRowModel.move(prefs, "c", -1).picks == [a, c, b]` (b keeps its slot data).
  - `hidden apps are left out` — `hide(prefs, "b")` then `visibleRow` → `[a, c]`; `add(that, "b")` brings it back at the end and removes it from `hidden`.
  - `move clamps at ends` — moving the first item by -1 leaves the order unchanged.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*AppRowModelTest'`. Expected: FAIL (unresolved `AppRowModel`).
- [ ] **Step 3:** Implement `AppRowModel`, then `AppCatalog`, `AppRowStore`.
- [ ] **Step 4:** Run the tests again. Expected: PASS.
- [ ] **Step 5:** UI. Tiles are 16:9 banners (240×135 dp), the focused one scales to 1.08 with a 2 dp white outline. Long-press (or Menu) opens a small dialog: Move left / Move right / Hide. `AllAppsScreen` is a 5-column grid of all installed apps. Select launches the app; long-press offers "Add to row". Back returns home. Temporarily render `AppsRow` in `HomeScreen`. Install and check on the TV: seven banners in order, each opens its app, and All apps lists YouTube Music and Plex Media Server.
- [ ] **Step 6:** Commit `feat: apps row with ordering, hiding and all-apps grid`.

### Task 3: Plex client and continue-watching data

**Files:**
- Create: `.../plex/PlexModels.kt`, `.../plex/PlexParser.kt` (pure Kotlin), `.../plex/PlexClient.kt` (OkHttp), `.../plex/ContinueWatchingRepository.kt`
- Test: `app/src/test/java/dev/mat/shieldlauncher/plex/PlexParserTest.kt`, `.../plex/ContinueWatchingRepositoryTest.kt`
- Test fixtures: `app/src/test/resources/plex/continue_watching.json`, `continue_watching_empty.json` (hand-written, made-up titles; no real library data)

**Interfaces:**
- Produces:
  - `data class ContinueItem(val ratingKey: String, val type: Kind, val title: String, val subtitle: String, val progress: Float, val minutesLeft: Int, val artUrl: String?, val backdropUrl: String?)`; `enum class Kind { EPISODE, MOVIE }`. For an episode, `title` is the show (`grandparentTitle`) and `subtitle` is `"S2 E5 · 23 min left"`. For a movie, `title` is the movie and `subtitle` is `"2023 · 1 h 12 min left"`.
  - `object PlexParser { fun parseHub(json: String, base: String, token: String): List<ContinueItem> }` — reads `MediaContainer.Hub[].Metadata[]` from `/hubs/continueWatching` and also plain `MediaContainer.Metadata[]` (the `/library/onDeck` shape). Keeps only `type` `episode` or `movie`. `progress = viewOffset / duration` (0 when `viewOffset` is absent: next-up episodes). `artUrl` is the transcode URL for `grandparentThumb` (episode) or `thumb` (movie) at 480×270; `backdropUrl` is `art` at 1280×720; null when the field is missing.
  - `sealed interface PlexState { object SignedOut; object Unavailable; data class Ready(val items: List<ContinueItem>) }`
  - `interface PlexApi { suspend fun continueWatching(token: String): Result<String> }` (implemented by `PlexClient`; tests use a fake). Errors: `PlexHttpException(code: Int)` and `IOException`.
  - `class ContinueWatchingRepository(api: PlexApi, tokens: TokenStore, scope: CoroutineScope, clock: () -> Long) { val state: StateFlow<PlexState>; fun refresh() }` — refreshes on `refresh()` and every 5 min while started. On `IOException` it emits `Unavailable` and retries in 30 s. On 401 it clears the token and emits `SignedOut`. Falls back to `/library/onDeck` on 404.
  - `interface TokenStore { suspend fun get(): String?; suspend fun set(token: String?) }` (DataStore implementation lands in Task 4; tests use an in-memory one).

- [ ] **Step 1: Write failing tests** in `PlexParserTest`:
  - `parses episode with progress` — fixture episode `viewOffset=1380000, duration=2760000` → `progress == 0.5f`, `minutesLeft == 23`, `subtitle == "S2 E5 · 23 min left"`, `type == EPISODE`.
  - `parses movie` — `year=2023, duration=7200000, viewOffset=2880000` → `subtitle == "2023 · 1 h 12 min left"`.
  - `next-up episode has zero progress` — no `viewOffset` → `progress == 0f`.
  - `skips non-video types` — a `track` entry is dropped.
  - `missing thumb gives null artUrl`.
  - `token is in artUrl only as X-Plex-Token query param and base is 127.0.0.1:32400`.
  - `empty hub yields empty list`.
- [ ] **Step 2: Write failing tests** in `ContinueWatchingRepositoryTest` (with `runTest` and virtual time):
  - `no token reports SignedOut`.
  - `401 clears token and reports SignedOut`.
  - `refresh retries after connection refused` — the fake throws `IOException` once, then returns the fixture; the state is `Unavailable`, then `Ready` after `advanceTimeBy(30_000)`.
  - `404 falls back to onDeck`.
- [ ] **Step 3:** Run `./gradlew :app:testDebugUnitTest --tests '*plex*'`. Expected: FAIL.
- [ ] **Step 4:** Implement `PlexParser`, `ContinueWatchingRepository`, `PlexClient`. The client sends headers `Accept: application/json`, `X-Plex-Token`, `X-Plex-Client-Identifier` (a random UUID stored once), `X-Plex-Product: Shield Launcher`. OkHttp timeouts are 5 s.
- [ ] **Step 5:** Run again. Expected: PASS.
- [ ] **Step 6:** Commit `feat: Plex continue-watching client and repository`.

### Task 4: Plex sign-in (PIN)

**Files:**
- Create: `.../plex/PlexAuth.kt`, `.../plex/DataStoreTokenStore.kt`, `.../ui/ConnectPlexDialog.kt`
- Test: `app/src/test/java/dev/mat/shieldlauncher/plex/PlexAuthTest.kt`

**Interfaces:**
- Consumes: `TokenStore` (Task 3).
- Produces:
  - `class PlexAuth(http: OkHttpClient, clientId: String, base: String = "https://plex.tv") { suspend fun createPin(): Pin; suspend fun poll(pin: Pin): String?; suspend fun serverToken(userToken: String): String? }`; `data class Pin(val id: Long, val code: String, val expiresAtMillis: Long)`.
  - `createPin` is `POST /api/v2/pins` (not `strong`, so the code is 4 characters). `poll` is `GET /api/v2/pins/{id}` and returns `authToken` or null. `serverToken` is `GET /api/v2/resources?includeHttps=1`: the `accessToken` of the resource whose `provides` contains `server` and whose connections include a local address.
  - `@Composable fun ConnectPlexDialog(auth: PlexAuth, tokens: TokenStore, onDone: () -> Unit)` shows "Go to plex.tv/link and enter" plus the code in large type, polls every 2 s, and makes a new code when the old one expires.
- [ ] **Step 1: Write failing tests** against `okhttp3.mockwebserver`:
  - `createPin parses id and code`.
  - `poll returns null until authToken appears`.
  - `serverToken picks the server resource`.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement. After sign-in, try the user token against local Plex. If that gets 401, swap in `serverToken(userToken)` and store that instead (spec: "Plex account" call).
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5:** On the device, the owner signs in once; confirm `ContinueWatchingRepository.state` reaches `Ready`. A debug-only log line may print the item count; it must never print the token or titles.
- [ ] **Step 6:** Commit `feat: Plex PIN sign-in`.

### Task 5: Continue-watching row and opening Plex

**Files:**
- Create: `.../ui/ContinueRow.kt`, `.../plex/PlexLauncher.kt`

**Interfaces:**
- Consumes: `ContinueItem`, `PlexState` (Task 3), `ConnectPlexDialog` (Task 4).
- Produces:
  - `@Composable fun ContinueRow(state: PlexState, onOpen: (ContinueItem) -> Unit, onConnect: () -> Unit, onFocus: (ContinueItem?) -> Unit)`. Cards are 16:9 (360×203 dp), Coil images, and a 4 dp progress bar at the bottom (hidden at 0). The focused card scales to 1.06. Under the row is a single detail line for the focused card ("`title · subtitle`", one line, ellipsized). `SignedOut` shows one "Connect Plex" card; `Unavailable` shows one "Plex unavailable" card; `Ready(empty)` shows nothing.
  - `class PlexLauncher(context: Context, machineId: suspend () -> String?) { fun open(item: ContinueItem) }` — tries, in order: (1) `Intent.ACTION_VIEW` on `plex://play/?metadataKey=%2Flibrary%2Fmetadata%2F{ratingKey}&server={machineId}` with package `com.plexapp.android`; (2) the same with `plex://preplay/...`; (3) launching Plex normally. It moves to the next on `ActivityNotFoundException`. `machineId` comes from `GET /identity` on the local server.
- [ ] **Step 1:** Build the row. Install, then check on the TV with Plex signed in: cards appear with artwork, the focused detail line updates, long titles ellipsize, and missing-art cards show the title on a dark tile.
- [ ] **Step 2:** Verify the deep link on the device (the spec marks it as assumed): `adb -s 192.168.2.4:5555 shell am start -a android.intent.action.VIEW -d 'plex://play/?metadataKey=%2Flibrary%2Fmetadata%2F<key>&server=<id>' -p com.plexapp.android`. Record which of (1)/(2)/(3) works in `README.md` and drop the ones that don't.
- [ ] **Step 3:** Selecting a card resumes that item in Plex. Back returns to the launcher.
- [ ] **Step 4:** Commit `feat: continue-watching row opens Plex`.

### Task 6: Now playing

**Files:**
- Create: `.../media/MediaListenerService.kt` (NotificationListenerService, does nothing with notifications), `.../media/NowPlayingRepository.kt`, `.../ui/NowPlayingStrip.kt`
- Modify: `AndroidManifest.xml` (service with `BIND_NOTIFICATION_LISTENER_SERVICE`)

**Interfaces:**
- Produces:
  - `data class NowPlaying(val packageName: String, val title: String, val artist: String?, val art: Bitmap?, val isPlaying: Boolean)`
  - `class NowPlayingRepository(context: Context) { val state: StateFlow<NowPlaying?>; fun togglePlayPause() }` — uses `MediaSessionManager.getActiveSessions(ComponentName(context, MediaListenerService::class.java))` plus `addOnActiveSessionsChangedListener`. It picks the first session in `STATE_PLAYING`, else the first `STATE_PAUSED`, and emits null otherwise or when access isn't granted (no crash).
  - `@Composable fun NowPlayingStrip(np: NowPlaying?, onOpen: () -> Unit, onToggle: () -> Unit)` — hidden when null.
- [ ] **Step 1:** Implement. Grant access once: `adb -s 192.168.2.4:5555 shell cmd notification allow_listener dev.mat.shieldlauncher/dev.mat.shieldlauncher.media.MediaListenerService`, and add that line to `README.md`.
- [ ] **Step 2:** On the TV, play something in Spotify and press Home. The strip shows the track; play/pause works; selecting it opens Spotify. When Spotify is stopped, the strip goes away.
- [ ] **Step 3:** Commit `feat: now-playing strip from media sessions`.

### Task 7: Home screen assembly and polish

**Files:**
- Create: `.../ui/HomeScreen.kt`, `.../ui/HomeViewModel.kt`, `.../ui/Backdrop.kt`, `.../ui/TopBar.kt`
- Modify: `MainActivity.kt`

**Interfaces:**
- Consumes: everything above.
- Produces: `HomeViewModel` exposing `plex: StateFlow<PlexState>`, `apps: StateFlow<List<InstalledApp>>`, `nowPlaying: StateFlow<NowPlaying?>`. `MainActivity.onResume` calls `plex.refresh()`.
- [ ] **Step 1:** Layout per the spec's sketch. Top-right shows a clock (`h:mm a`, ticking each minute) and a ⚙ button that opens `Settings.ACTION_SETTINGS`. Then Continue watching, Apps and the Now playing strip. Focus starts on the first continue card, or the first app when there are none.
- [ ] **Step 2:** `Backdrop`: the focused continue item's `backdropUrl`, blurred (`Modifier.blur(40.dp)`; API 31+ only, so on API 30 use Coil's downscale-to-64 px approach) and dimmed with a 70% black scrim. Crossfade 300 ms. Falls back to a dark vertical gradient.
- [ ] **Step 3:** Instant draw: persist the last `Ready` list as JSON in DataStore and show it before the network answers (artwork via Coil's disk cache).
- [ ] **Step 4:** Check on the TV: focus moves left/right/up/down without lag; pressing Home from inside an app returns here with focus restored; Back on home does nothing.
- [ ] **Step 5:** Commit `feat: assembled home screen`.

### Task 8: Make it Home (needs the owner's go-ahead)

**Files:**
- Modify: `README.md`

- [ ] **Step 1:** Ask the owner in chat before running anything. With their yes: `adb -s 192.168.2.4:5555 shell pm disable-user --user 0 com.google.android.tvlauncher`.
- [ ] **Step 2:** Press Home on the remote. Expected: the new launcher. Reboot (`adb reboot`) and confirm it comes up as Home, and that Continue watching recovers once Plex Media Server starts (Review Focus 1).
- [ ] **Step 3:** If anything misbehaves, run `adb -s 192.168.2.4:5555 shell pm enable com.google.android.tvlauncher` and report back (spec: no heavier fallback in v1).
- [ ] **Step 4:** README lists install, the listener grant, disable and undo. Commit `docs: install and undo`.
