# Boox Turner — Wear OS E-Reader Remote & Media Companion

Ultra-lightweight **Wear OS** Bluetooth HID remote for turning pages on **Onyx Boox** (and any Android e-ink reader, tablet, phone, or computer) directly from a smartwatch — plus a built-in **Media / Spotify mini-controller** powered by either a **Phone Companion** (for Galaxy S26 Ultra / Android phones) or **Spotify Direct Connect** (Spotify Web API over Wi-Fi/LTE).

Originated as a heavily streamlined fork of [`ginkage/wearmouse`](https://github.com/ginkage/wearmouse), rebuilt as a clean 3-module **Kotlin + Jetpack Compose** project (`:shared`, `:app`, `:mobile`) with zero C++/NDK/air-mouse bloat.

## Modules
| Module | Target | Purpose |
| --- | --- | --- |
| `:app` | Wear OS (`com.andykrd.booxturner`) | Bluetooth HID page turner, Wear OS Tile, Per-Device Profiles, Auto-Sleep Timer, and built-in Media / Spotify Connect mini-player |
| `:mobile` | Android Phone (`com.andykrd.booxturner`) | Phone Companion bridging any active phone media session (Spotify, Chromecast, YouTube Music, audiobooks) via Wear OS Data Layer + 1-tap Spotify PKCE OAuth sync to the watch |
| `:shared` | Android Library | Shared Data Layer protocol (`MediaProtocol`), media models, and settings enums |

## Watch Features (`:app`)
- **Zero app needed on the e-reader:** native Bluetooth HID Keyboard + Consumer Control (`Volume Up/Down`, `Page Up/Down`, `Arrows ←/→`, `Arrows ↑/↓`, `Space/Backspace`).
- **AMOLED Night-Reader UI:** pure black `#000000` background, Wear OS Swipe-to-Dismiss disabled, distinct haptics (click = Next, double-tick = Previous), **Night dim** brightness, and **Auto-sleep** inactivity timer (`Always on` / `5m` / `15m` / `30m`).
- **Flexible gestures:** `Swipes only`, `Taps only` (`Left/Right` or `Top/Bottom` 32%/68% zones), `Swipes + Taps`, and **Rotary bezel / crown** support.
- **Per-Device Profiles:** automatically remembers your control mode, key preset, tap layout, invert, and rotary settings separately per Bluetooth device (`Go7`, `MacBook`, `iPad`, etc.).
- **Wear OS Tile:** 1-swipe tile right next to the watch face showing your last e-reader and launching straight into Reader mode.
- **Built-in Media Mini-Player (`♪`):**
  - **Phone mode:** controls Spotify, Chromecast, YouTube Music, or audiobooks playing on your phone via `:mobile` Companion (including rotary bezel volume control).
  - **Spotify Direct mode:** controls Spotify Web API directly from the watch over Wi-Fi/LTE, including switching active **Spotify Connect / Chromecast speakers** (`Speakers` list).

## Build, Test & Deploy
Requires JDK 17/21 and Android SDK (API 36).

```powershell
# Run all unit tests (:app + :mobile)
.\gradlew.bat testDebugUnitTest

# Build both Watch (:app) and Phone (:mobile) debug APKs
.\gradlew.bat assembleDebug

# Install Watch app onto Galaxy Watch 7
adb -s <WATCH_SERIAL> install -r -g app\build\outputs\apk\debug\app-debug.apk

# Install Phone Companion onto Galaxy S26 Ultra
adb -s <PHONE_SERIAL> install -r mobile\build\outputs\apk\debug\mobile-debug.apk
```

### Setting up Phone Companion & Optional Spotify Direct
1. Install `mobile-debug.apk` on your phone (must share the same debug signing key as `app-debug.apk` so Wear OS Data Layer connects!).
2. Open **Boox Turner Companion** on the phone → tap **Grant Access** for Notification Access → live track metadata and Play/Pause/Skip/Volume instantly appear on your watch's `♪` screen.
3. *(Optional, for standalone Watch Spotify without phone)*: create a free app at `developer.spotify.com` with redirect URI `booxturner://spotify-callback`, paste your `Client ID` in the Phone Companion app, and tap **Authorize & Sync to Watch** — tokens sync automatically to the watch over Wear OS Data Layer.

## License
Apache License 2.0 (preserving original license from [`ginkage/wearmouse`](https://github.com/ginkage/wearmouse)).
