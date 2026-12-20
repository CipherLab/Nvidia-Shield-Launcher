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
