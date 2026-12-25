# Shield Launcher

**A calm, Steam Deck–style home screen for the NVIDIA SHIELD.** Your apps, a big clock, the
weather and what's playing, with no ads, no "recommended for you" rows and nothing you didn't pick.

![Home screen](docs/screenshots/home.jpg)

## What it does

- **Steam Deck layout.** Artwork fills the top of the screen, and your apps line up along the bottom,
  reflected on a glossy floor. The app you used most recently is a wide card and the rest are tall capsules.
- **Orders itself.** The row sorts by when you last used each app, and the cursor starts on the
  last one. With usage access it counts apps opened any way at all, not just from here.
- **Deck-style details.** The selected app's name sits over the artwork, with a small caps line under it:
  *LAST OPENED TODAY · LAST TWO WEEKS: 1 H 56 MIN*.
- **Feels like a console.** The selected tile grows a little, its outline pulses, and a soft
  diagonal shine sweeps across it. Moving and selecting make quiet clicks, synthesised in the app.
- **Clock and weather.** A large clock, the date, and today's weather from
  [Open-Meteo](https://open-meteo.com/), which needs no API key.
- **Now playing.** Whatever is playing (Spotify, YouTube…) shows up top with play/pause and
  next-track buttons, and its album art becomes the background while it plays.
  When the music is paused, highlighting its app brings back the last song, even after a restart.
- **Continue watching.** When no music is on, the same spot offers the last thing you watched in the highlighted app, or
  the next episode, and opens that exact episode in apps that post to Android TV's Watch next list
  (Crunchyroll, Disney+, Prime Video…).
  Plex doesn't, so it asks your Plex server instead: highlight Plex, choose **Connect Plex** and
  enter the code at plex.tv/link once.
- **Idle mode.** After two minutes without input it fades to a big clock over slowly drifting
  artwork. The text moves around now and then, so nothing burns in, and the first button press
  only wakes the screen.
- **Your art.** Drop in backgrounds, capsules and wide tiles per app, or fetch a ready-made set
  from [SteamGridDB](https://www.steamgriddb.com/) (see [Art](#art)).
- **Stays out of the way.** Hold OK on a tile to edit the row: left and right pick an app,
  up reaches **Move** and **Remove**. A moved app stays put until you next open one. **All apps** has everything else, and
  opening an app from there adds it to the row. The row shows the seven most recent.
  The ⚙ button opens Android settings, and Back on home does nothing.

<p align="center"><img src="docs/screenshots/idle.jpg" width="70%" alt="Idle mode"><br><em>Idle mode</em></p>

## Requirements

- An Android TV device. It's built and tested on a SHIELD (Android 11, API 30); the minimum is API 30.
- JDK 17 or newer and the Android SDK (platform 36) to build it.
- `adb` with network debugging turned on on the SHIELD
  (Settings → Device Preferences → Developer options → Network debugging).

## Install

```bash
./gradlew :app:assembleRelease
adb connect <shield-ip>:5555
adb -s <shield-ip>:5555 install -r app/build/outputs/apk/release/app-release.apk
adb -s <shield-ip>:5555 shell cmd package compile -m speed -f dev.mat.shieldlauncher   # optional: smoother
```

Then grant the permissions it uses. All are optional and can be undone:

```bash
# Now playing: read media sessions (Spotify etc.)
adb shell cmd notification allow_listener dev.mat.shieldlauncher/dev.mat.shieldlauncher.media.MediaListenerService

# Usage access: see apps however they were opened (ordering, last opened, playtime)
adb shell appops set dev.mat.shieldlauncher GET_USAGE_STATS allow

# TV listings: read the shared Watch next list (undo with "pm revoke")
adb shell pm grant dev.mat.shieldlauncher android.permission.READ_TV_LISTINGS
```

### Make it the home screen

The SHIELD ignores the usual "default home app" setting. Disabling the stock launcher makes Home
(and boot) come here instead:

```bash
adb shell pm disable-user --user 0 com.google.android.tvlauncher
```

To undo it and get the stock home screen back:

```bash
adb shell pm enable com.google.android.tvlauncher
```

If you'd rather not touch the stock launcher, you can also map the remote's Home button to this
app with a remapping app such as Button Mapper.

## Art

The artwork isn't in the repo. To download the current picks from SteamGridDB (community uploads),
run this, then rebuild:

```bash
tools/fetch-art.sh   # needs curl and ImageMagick
```

Or use your own: in `app/src/main/assets/art/`, name each file after the app's package.

| File | Used for | Good size |
|---|---|---|
| `<package>.jpg` | background, lightly blurred | 1920×620 or 1920×1080 |
| `<package>.capsule.jpg` | tall tile | 600×900 (2:3) |
| `<package>.wide.jpg` | wide first tile | 920×430 |

Apps without art use their own TV banner: blurred for the background, and stretched at the top
and bottom for the capsule.

## Make it yours

- **Default apps:** `AppRowModel.DEFAULTS` in `app/src/main/java/dev/mat/shieldlauncher/apps/AppRowModel.kt`.
- **Weather location:** `MINNEAPOLIS` in `weather/Weather.kt` (latitude/longitude; °F).
- **Idle timeout:** `IDLE_AFTER_MS` in `ui/HomeViewModel.kt`.
- **Tile sizes, gaps, overhang:** `ui/AppsRow.kt` and `ui/HomeScreen.kt`.

## How it's built

Kotlin and [Compose for TV](https://developer.android.com/training/tv/playback/compose), with a
single activity that handles the `HOME` intent.

- `apps/`: installed apps, the row's order, usage stats and art loading.
- `ui/`: the home screen, the row, the artwork backdrop (with its own CPU blur, since Android 11 has no
  `Modifier.blur`), idle mode and the weather icons.
- `media/`: now playing, from media sessions through a notification listener.
- `sound/`: the UI clicks, synthesised as WAVs at startup.
- `weather/`: Open-Meteo.
- `plex/`: sign-in, finding the server on the home network, and its Continue Watching list.

Run the unit tests with `./gradlew :app:testDebugUnitTest`.

## Credits

Artwork fetched by `tools/fetch-art.sh` comes from [SteamGridDB](https://www.steamgriddb.com/) and
its community; the logos belong to their owners. Weather comes from [Open-Meteo](https://open-meteo.com/).
The font is NVIDIA's DIN Pro, which the app reads from the SHIELD's own system fonts.

This project isn't affiliated with NVIDIA, Valve or any of the apps shown.

## License

[MIT](LICENSE): use it, change it, share it. The SteamGridDB art isn't covered; it belongs to its
creators and the brands shown.
