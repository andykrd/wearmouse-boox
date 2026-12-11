# AGENTS.md — Boox Turner (`wearmouse-boox`)

Project-level handbook for agents, new Antigravity threads, and Orca/Devin workers. Also follow hub rules in `../AGENTS.md`.

## 1. Project Overview & Modules
**Boox Turner** is a Wear OS Bluetooth HID page-turner + media companion built for reading on **Onyx Boox Go 7** (expanding to multi-device support) from **Samsung Galaxy Watch 7** (`SM-L315F`, Wear OS 6 / API 36, `480×480` 340dpi OLED, Mali-G68 GPU) paired with **Samsung Galaxy S26 Ultra** (`SM-S948B`).

- `app/` — Wear OS app (`com.andykrd.booxturner`): Bluetooth HID profile (`HidDeviceManager.kt`), gesture/bezel engine (`ReaderScreen.kt`, `TurnerModels.kt`), procedural watch-face skins + AGSL `RuntimeShader` engine (`SkinShaders.kt`, `*Canvas.kt`), media controls (`WatchMediaCoordinator.kt`, `SpotifyConnectClient.kt`), Wear Tile (`BooxTileService.kt`), per-device profiles (`DeviceProfileStore.kt`).
- `mobile/` — Android Phone Companion (`PhoneSpotifyAuthHelper.kt`, `MediaBridgeRepository.kt` relaying `MediaSession` metadata, album art, and playback controls over Wear Data Layer).
- `shared/` — Shared protocol enums & Data Layer message constants (`TapZoneLayout`, `AutoSleepTimeout`, `MediaCommand`, `MediaSource`).

## 2. Project Knowledge Map
- **[BACKLOG.md](BACKLOG.md)** — Release history (`v0.9.15-beta` → latest) + active engineering roadmap (Spotify Web API, multi-device support, clean battery profiling, `v1.0.0`).
- **[docs/THEMES_CATALOG.md](docs/THEMES_CATALOG.md)** — Watch-face creative studio: 5 kinetic motion categories, current 11-theme roster, model provenance, and daily Fable 5.2 upgrade queue.
- **[docs/WATCHFACE_SDK.md](docs/WATCHFACE_SDK.md)** — Strict technical contract for watch-face skins & AGSL shaders (`480×480`, `146 px` OLED safety disk, 7 AGSL uniforms, Mali-G68 safety rules, `watchface-kit` preview workflow).
- **[docs/RESEARCH_AND_LEARNING.md](docs/RESEARCH_AND_LEARNING.md)** — Owner's learning track for shaders (GLSL/AGSL), procedural graphics, horology lighting, and curated inspiration sites/keywords.

## 3. Toolchain, Build & Verification
Run all Git and Gradle commands **inside `wearmouse-boox/`** (never in parent `Projects/Android/`).

Refresh Windows PowerShell 5.1 environment if needed:
```powershell
$env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME','User')
$env:ANDROID_HOME = [Environment]::GetEnvironmentVariable('ANDROID_HOME','User')
$env:GRADLE_USER_HOME = [Environment]::GetEnvironmentVariable('GRADLE_USER_HOME','User')
$env:Path = [Environment]::GetEnvironmentVariable('Path','User') + ';' + [Environment]::GetEnvironmentVariable('Path','Machine')
```

Required verification before finishing any code change:
```powershell
.\gradlew.bat :app:testDebugUnitTest :mobile:testDebugUnitTest :app:assembleDebug --no-daemon
```

## 4. Hardware & Watch 7 Critical Traps
- **Samsung `animator_duration_scale = 0.0` trap:** Watch 7 resets global animator scale to `0.0` in Sleep/Bedtime/Remove-Animations modes. Always run Compose animations in `ReaderScreen.kt` with `NormalMotionScale` (`MotionDurationScale { scaleFactor = 1f }`).
- **AGSL Mali-G68 rules:** Every uniform declared in `SkinShaders.kt` MUST be actively read in `main()`; zero `pow()`, zero `atan()` branch-cut seams; bind `renderEffect = null` when idle or in Bezel Mode; verify `adb logcat -d -s SkinShaders:E AndroidRuntime:E` is empty after Watch 7 deploy.
- **ADB screencap on Windows PowerShell 5.1:** Never use `adb exec-out screencap -p > file.png` (PowerShell encodes stdout as UTF-16LE). Always use `adb shell screencap -p /sdcard/tmp.png; adb pull /sdcard/tmp.png ...`.
- **Versioning:** Stay on `0.9.x-beta` (bump `versionCode` + `versionName` in BOTH `app/build.gradle` and `mobile/build.gradle`) until the owner explicitly asks to cut `1.0.0`.
- **Model routing for watch-face visuals:** Use **`Claude Fable 5.2 High`** (via Devin CLI `--permission-mode dangerous --model claude-fable-5-2-high`) for hero procedural skins. Do **not** use `SWE-2.1 XHigh` for complex visual/creative design (too slow & flat). Always instruct Windows Devin workers to use native Write/Edit file tools (never `cat <<'EOF'` shell heredocs).
