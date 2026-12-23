# Shield Launcher

A clean home screen for an NVIDIA SHIELD: Plex continue-watching, your apps, and what's playing.
Design: `docs/superpowers/specs/2026-12-20-shield-launcher-design.md`.

## Build and install

```bash
./gradlew :app:assembleDebug
adb connect 192.168.2.4:5555
adb -s 192.168.2.4:5555 install -r app/build/outputs/apk/debug/app-debug.apk
```

Unit tests: `./gradlew :app:testDebugUnitTest`.

## Usage access (optional)

Lets home see apps however they were opened (ordering, "last opened", two-week playtime):

    adb shell appops set dev.mat.shieldlauncher GET_USAGE_STATS allow

Undo: `adb shell appops set dev.mat.shieldlauncher GET_USAGE_STATS default`. Without it, home counts only apps opened from itself.

## Background art

Run `tools/fetch-art.sh` (curl and ImageMagick) to download the SteamGridDB picks into
`app/src/main/assets/art/`, or drop in your own (see the README there), then rebuild. The images
aren't in the repo.
