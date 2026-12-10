# Boox Turner (Wear OS Bluetooth HID Page Turner)

Ultra-lightweight Wear OS remote built for turning pages on **Onyx Boox** (and any Android e-ink reader, tablet, phone, or computer) directly from a smartwatch over native **Bluetooth HID** — no companion app required on the e-reader.

Originated as a heavily streamlined fork of [`ginkage/wearmouse`](https://github.com/ginkage/wearmouse), rewritten in **Kotlin + Jetpack Compose for Wear OS** with all C++/NDK/air-mouse code removed and a dedicated **Consumer Control** (`Volume Up` / `Volume Down`) HID report added.

## Features
- **Zero app needed on the e-reader:** pairs as a standard Bluetooth HID Keyboard + Consumer Control device.
- **Pure black AMOLED Reader UI:** designed for dark-room reading with optional **Keep screen on** and **Night dim** (ultra-low brightness).
- **Wear OS Swipe-to-Dismiss disabled:** swiping right never accidentally exits the app.
- **Flexible controls (switchable on the watch):**
  - `Swipes only` — left/up = Next, right/down = Previous (zero accidental taps).
  - `Taps only` — asymmetric blind-reading zones (left 32% = Previous, right 68% = Next).
  - `Swipes + Taps` — both active at once.
  - **Rotary bezel / crown** support with debounce & cooldown.
- **Key presets for any reader app:**
  - `Volume (Dn/Up)` — HID Consumer Control `0xEA` / `0xE9` (matches Onyx Boox physical side buttons).
  - `Page (Dn/Up)` — USB HID `0x4E` / `0x4B`.
  - `Arrows (→/←)` — USB HID `0x4F` / `0x50`.
  - `Arrows (↓/↑)` — USB HID `0x51` / `0x52`.
  - Plus **Invert direction** toggle and distinct haptic feedback (single click for Next, double micro-tick for Previous).
- **Smart auto-reconnect:** remembers your last connected e-reader and prioritizes Boox/e-ink devices at the top of the paired list.

## First-Time Pairing (Onyx Boox Go 7)
1. Launch **Boox Turner** on your Wear OS watch and grant Bluetooth permissions.
2. Tap the top status pill → **Make visible**.
3. On your Onyx Boox, open **Settings → Bluetooth**, select your watch, and pair.
4. *(If you previously paired your watch with another HID app like WearMouse, tap **Forget/Unpair** on the Boox first so Android refreshes the cached Bluetooth HID descriptor.)*

## Build & Test
Requires JDK 17/21 and Android SDK (API 36).

```powershell
# Run unit tests
.\gradlew.bat testDebugUnitTest

# Build debug APK
.\gradlew.bat assembleDebug

# Install onto a connected Wear OS watch via ADB
adb -s <WATCH_SERIAL> install -r -g app\build\outputs\apk\debug\app-debug.apk
adb -s <WATCH_SERIAL> shell am start -n com.andykrd.booxturner/.MainActivity
```

## License
Apache License 2.0 (preserving original license from [`ginkage/wearmouse`](https://github.com/ginkage/wearmouse)).
