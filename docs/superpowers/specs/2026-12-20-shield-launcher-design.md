# Shield Launcher — design

Status: approved by the owner, 2026-12-20 (YouTube added).

## Intent

A home screen for one NVIDIA Shield that shows only what its owner uses: their apps, the Plex episodes they're part-way through, and whatever is playing now.
It's simple, clean and modern, with no ads, no suggested content and nothing they didn't pick.
It replaces the stock Google TV launcher (`com.google.android.tvlauncher`), which is busy and promotes content.

## The device (confirmed over adb, 2026-12-20)

- SHIELD Android TV, Android 11 (API 30), build 7825230_4387.
- 4K panel, UI rendered at 1920×1080, density 320.
- Plex Media Server runs on the Shield itself (`com.plexapp.mediaserver.smb`), so Plex is reachable at `http://127.0.0.1:32400`.
- Current home launcher: `com.google.android.tvlauncher/.MainActivity`.
- Apps and their TV launch screens:

| App | Package | Launch screen |
|---|---|---|
| Plex | `com.plexapp.android` | `.MainActivityDefault` |
| Disney+ | `com.disney.disneyplus` | `com.bamtechmedia.dominguez.main.MainActivity` |
| GeForce NOW | `com.nvidia.tegrazone3` | `com.nvidia.geforcenow.LaunchActivity` |
| Spotify | `com.spotify.tv.android` | `com.spotify.app.androidtv.MainActivity` |
| Prime Video | `com.amazon.amazonvideo.livingroom` | `com.amazon.ignition.IgnitionActivity` |
| Crunchyroll | `com.crunchyroll.crunchyroid` | `.splash.ui.SplashActivity` |
| YouTube | `com.google.android.youtube.tv` | `com.google.android.apps.youtube.tv.activity.ShellActivity` |

(`com.amazon.amazonvideo.livingroom.nvidia` is installed but has no launch screen; it's a helper, not shown.)

## Goals

1. **Continue watching (Plex):** a top row of large cards for in-progress and next-up episodes, each with artwork, show name, episode (S2·E5), and a progress bar. Selecting one opens Plex playing that episode.
2. **Your apps:** one row of the seven apps above, in the owner's order, using each app's own TV banner.
3. **Now playing:** when any app has an active media session (mostly Spotify), a card with track or title, artwork, and play/pause. Selecting it opens the app.
4. **Pressing Home goes here.**
5. Fast: the home screen is drawn from cache instantly and Plex refreshes in the background.

## Non-goals (v1)

- Episode progress for Disney+, Prime Video, Crunchyroll or YouTube. None of them exposes it to other apps; they're app tiles only.
- A GeForce NOW recent-games list (no way to get it).
- Spotify playlists or recommendations through Spotify's Web API (would need a Spotify developer account and sign-in; the media-session card covers resume).
- Search, voice, notifications, widgets, multiple users, other Shields, Play Store publishing.

## Anti-goals

- Anything promoted or recommended that the owner didn't ask for.
- Losing the way back: the stock launcher must stay restorable in one command, and Settings must always be reachable from the new home screen.
- Slow or janky focus movement with the remote. On a TV that would make it worse than the stock launcher.

## Layout

Dark, full-bleed. The background is the focused card's artwork, blurred and dimmed, and falls back to a plain dark gradient.

```
┌──────────────────────────────────────────────────────────────┐
│                                              8:42 PM   ⚙     │
│                                                              │
│  Continue watching                                           │
│  ┌──────────────┐ ┌────────────┐ ┌────────────┐ ┌──────      │
│  │  [artwork]   │ │            │ │            │ │            │
│  │▓▓▓▓▓▓░░░░░░░░│ │▓▓▓░░░░░░░░░│ │░░░░░░░░░░░░│ │            │
│  └──────────────┘ └────────────┘ └────────────┘ └──────      │
│  Severance · S2 E5 · 23 min left                             │
│                                                              │
│  Apps                                                        │
│  [Plex] [YouTube] [Disney+] [GFN] [Spotify] [Prime] [Crunchy]  │
│                                                              │
│  ♪ Now playing — Song · Artist                     ▶︎/❚❚      │
└──────────────────────────────────────────────────────────────┘
```

- The focused card grows slightly, with a light outline. Title and details show under the row, for the focused card only.
- If Plex isn't signed in or can't be reached, the Continue watching row becomes one card: "Connect Plex" or "Plex unavailable", with nothing broken-looking.
- If nothing is playing, the Now playing strip isn't shown.
- ⚙ opens Android Settings. Long-press on an app tile: move left/right, or hide it.
- Font is the system font (Roboto); no custom brand.

## How it's built (my calls)

- **Kotlin, Jetpack Compose for TV** (`androidx.tv:tv-material`), min SDK 30, single activity with `HOME` + `DEFAULT` + `LEANBACK_LAUNCHER` intent filters.
- **Gradle** with the wrapper, built from the command line against the SDK already in `~/Android/Sdk` and Java 21. Installed with `adb install` over the network. Signed with a debug key generated locally, not checked in.
- **Plex:**
  - Sign-in with Plex's PIN flow: the launcher shows a 4-character code; the owner enters it at plex.tv/link. Token stored on-device only (DataStore), never logged.
  - Reads `GET /hubs/continueWatching` (fallback `/library/onDeck`) from `127.0.0.1:32400`; artwork from the server's `/photo/:/transcode` at card size.
  - Refresh on resume of the home screen and every 5 minutes while visible.
  - Opening an episode: a Plex deep link to that item; **assumed, to verify on the device** that Plex's Android TV app honours it. If it doesn't, open Plex at the show page; if that fails too, open Plex.
- **Now playing:** `MediaSessionManager.getActiveSessions` through a NotificationListenerService. Access is granted once over adb (`cmd notification allow_listener`). No Spotify account or API key.
- **App banners:** from `PackageManager` (`getApplicationBanner`), falling back to the icon. Order and hidden apps stored in DataStore; the seven apps above are the default order.
- **Becoming Home:** install, then disable the stock launcher for the user with `pm disable-user --user 0 com.google.android.tvlauncher` so Home goes to ours. Undo: `pm enable com.google.android.tvlauncher`. **This changes the owner's device, so it's done only with their go-ahead at install time.**

## Approaches considered

1. **Custom launcher in Kotlin + Compose for TV (picked).** The only way to get Plex episode-level continue watching, built around exactly these apps.
2. **Configure an existing launcher (e.g. Projectivy).** Quick and free, but no Plex episode row, so most of the point is lost. Rejected.
3. Trakt for the streaming apps' progress. Rejected: it doesn't see viewing in those TV apps without manual check-ins.

## Where it lives

`/home/mat/ShieldLauncher`, its own git repo, unrelated to MiOMobile.

## Calls settled after review (mine, open to correction)

- **Movies count too.** Continue watching shows in-progress movies as well as episodes. A movie card's detail line is "Title · Year · 1 h 12 min left".
- **All apps.** The Apps row ends with an "All apps" tile that opens a grid of every installed app with a TV launch screen. From the grid you can launch any app, add it to the row, or bring back a hidden one. The row stores a list of picks from installed apps, and the seven above are the defaults.
- **If disabling the stock launcher causes trouble** (for example, a Shield update re-enables it, or something breaks): re-enable it and come back to the owner before trying anything heavier. An accessibility service that catches the Home button is not in v1.
- **Plex account:** assumed to be the server's admin account (the server runs on the owner's own Shield). If the token is refused locally, fall back to looking up the server's access token from plex.tv (`/api/v2/resources`). Plex Home user switching is out of v1.

## Left to the builder

Module layout, exact sizes and animation timings within the look above, caching details, and tests (unit tests for Plex response parsing and the row model; manual on-device checks for focus, Home, and deep links).
