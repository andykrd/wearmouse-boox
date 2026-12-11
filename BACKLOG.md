# Boox Turner — Backlog & Release Queue

> **Project Docs:** [AGENTS.md](AGENTS.md) (rules & build) · [THEMES_CATALOG.md](docs/THEMES_CATALOG.md) (5 kinetic categories & theme studio) · [WATCHFACE_SDK.md](docs/WATCHFACE_SDK.md) (Canvas/AGSL spec for Fable 5.2) · [RESEARCH_AND_LEARNING.md](docs/RESEARCH_AND_LEARNING.md) (shaders, graphics & motion study track)

## Shipped in `v0.9.29-beta` (Rock-Solid Resting-Finger Glide & Zero Fingertip Micro-Jitter)
- [x] **Eliminated fingertip settle micro-jitter (`ReaderScreen.kt`)** — raised live-drag engagement deadzone from `6 px` to `20 px` with smooth zero-jump subtraction and removed the hair-trigger `liveDrag` cancel check from the 3-second resting-finger glide, so placing a finger down triggers the smooth 3s glide 100% reliably with zero back-and-forth micro-oscillation.

## Shipped in `v0.9.28-beta` (Living HUD Reveal Glide)
- [x] **2.6-second Living HUD Reveal Glide (`ReaderScreen.kt`)** — whenever the HUD opens (swipe up from Zen mode, app launch, or applying a theme), the dial/fissures/clouds smoothly wake up (`0.4s` ease-in → `1.25s` cruise → `0.95s` velvety rest back to `0 fps / 0% GPU`) and immediately yield to touch, swipe, or bezel input.

## Shipped in `v0.9.27-beta` (3-Second Living Touch-Down Glide)
- [x] **3-second Living Touch-Down Glide (`ReaderScreen.kt`)** — when a finger settles on the watch glass to read, the dial/gears/fissures/clouds gently wake up (`140ms` grace → `0.45s` ease-in → `1.45s` calm cruise → `1.1s` velvety deceleration to `0 fps / 0% GPU`) while remaining completely zero-overhead during long holds; immediately yields to swipes, lifts, or bezel input.

## Shipped in `v0.9.26-beta` (Continuous Bezel Flywheel & Material-Only Shaders without Expanding Rings)
- [x] **Continuous 60fps Bezel Flywheel Engine (`ReaderScreen.kt`)** — while in Bezel Mode, gears/fissures/clouds now spin continuously at a smooth mechanical cruise (`18°/sec`), smoothly accelerating with flywheel inertia when you spin faster and staying smoothly illuminated with a steady non-blinking perimeter halo across slow dragging or pauses (`2.2s` hold window + direct rim-touch tracking; instant `0ms` exit on center tap/swipe; `0%` idle GPU). Page turns remain strictly driven by actual bezel movement.
- [x] **Removed distracting expanding tap/swipe rings (`SkinShaders.kt`, `ReaderScreen.kt`)** — stripped expanding shockwave/ripple circles from all 9 AGSL shaders and removed the Canvas fallback ring, keeping pure material-only lighting (incandescent magma surge in obsidian fissures, champagne specular sweep on brass & counter-wheel, orbital neon comet, CRT radar sweep, stardust comet) driven from exact touch bearing.

## Shipped in `v0.9.25-beta` (Smooth Continuous Bezel, Theme Catalog Polish, Night Ember v2 by Fable 5.2 & Solar Eclipse by SWE-2.1)
- [x] **Smooth Continuous Rotary Bezel Engine (`ReaderScreen.kt`)** — completely decoupled continuous gear/dial/cloud rotation from discrete page-turn clicks and cooldown (zero stutter/jump); added a steady, soft, non-blinking Bezel Engaged perimeter halo (fades in on rim touch, holds steady while spinning, fades out smoothly 550ms after lift) with zero per-click ring flash.
- [x] **Curated Theme Catalog & Unified `Simple` Theme (`TurnerModels.kt`, `TurnerPreferences.kt`, `ReaderScreen.kt`, `SettingsScreen.kt`)** — deleted `Titanium Ultra`; moved `AMOLED Black` to the final slot; illustrated `Album Art` idle state with sleek procedural dark-vinyl grooves & Spotify emerald aura; merged `Midnight Aurora` / `Warm Reading` / `Emerald Mist` / `Cosmic Violet` into one `Simple` theme with an inline 4-color swatch selector in the Theme Picker (with automatic backwards-compatible preferences migration).
- [x] **Upgraded `Night Ember v2` (redesigned by `Claude Fable 5.2 High`, 0 KB bitmaps)** — carved 12-facet volcanic obsidian bezel with angle-dependent 10:30 studio lighting, vivid incandescent orange-gold molten fissures, counter-rotating (`-0.35×`) inner magma river channel, fixed volcanic keystone index, and dual-wave glowing fissure AGSL shader ([NightEmberCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/NightEmberCanvas.kt), [night_ember_v2_spec.md](docs/designs/night_ember_v2_spec.md)).
- [x] **New `Solar Eclipse` procedural skin (designed by free `SWE-2.1 XHigh`, 0 KB bitmaps)** — minimalist pearlescent total-eclipse corona with 7 tapered streamers, 5 counter-rotating (`-0.38×`) outer wisps, 4 rose-gold prominences, singular diamond-ring gleam on the 146 px lunar limb, and periodic harmonic AGSL coronal flare ([SolarEclipseCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/SolarEclipseCanvas.kt), [solar_eclipse_spec.md](docs/designs/solar_eclipse_spec.md)).

## Shipped in `v0.9.24-beta` (HUD Theme Picker, Offline Test Mode, Calmed Legacy Skins & Chrono Brass by Claude Fable 5.2)
- [x] **HUD right-side (`3:00`) Theme Picker Carousel** — symmetric with the left (`9:00`) Layout button; swipe left/right or spin the bezel to browse all themes live full-screen, tap center / `Apply` to switch immediately.
- [x] **Offline Interactive `Test` Mode** — accessible directly from the Theme Picker without needing the Onyx Boox e-reader connected; supports full 60fps taps, slow/fast swipes, and silent mechanical bezel testing with zero Bluetooth warning buzz while keeping auto-connect intact.
- [x] **Calmed & unified animations on legacy skins** — removed RGB shake/CRT jitter/zoom bounce on `Cyber Neon`, `Retro Terminal`, and `E-Ink Zen` to match the restrained watchmaking polish of the procedural collection.
- [x] **New `Chrono Brass` procedural skin (designed by `Claude Fable 5.2 High` via Devin, 0 KB bitmaps)** — obsidian ceramic chronograph with 72-lobe guilloché braid, 180 coin-edge flutes, fixed Côtes de Genève mainplate under counter-rotating (`-0.42×`) 72-wolf-tooth skeleton brass wheel, fixed 10:30/4:30 studio `BlendMode.Modulate` key light, and domed sapphire caustic AGSL shader ([ChronoBrassCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/ChronoBrassCanvas.kt), [chrono_brass_spec.md](docs/designs/chrono_brass_spec.md)).

## Shipped in `v0.9.23-beta` (GPT 6 Astra Procedural Luxury Collection: Night Ember, Titanium Ultra, Astral Compass v2)
- [x] **New `Night Ember` procedural skin (0 KB bitmaps)** — low-glare obsidian annulus with 12 branching smoldering copper/amber veins, drifting warm motes, and comfort-budgeted heat-haze AGSL shader ([NightEmberCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/NightEmberCanvas.kt), [night_ember_spec.md](docs/designs/night_ember_spec.md)).
- [x] **New `Titanium Ultra` procedural skin (0 KB bitmaps)** — brushed Grade-5 dark titanium bezel (28 machining grooves, 60 ticks, double-chamfered batons, International Orange `#FF5A1F` index), counter-rotating woven carbon Vernier track (`-0.35×`), stationary orange triangle pointer, and razor 1–2 px sapphire/orange AGSL pulse ([TitaniumUltraCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/TitaniumUltraCanvas.kt), [titanium_ultra_spec.md](docs/designs/titanium_ultra_spec.md)).
- [x] **Upgraded `Astral Compass v2` (refined by `gpt-6-astra`)** — midnight-sapphire enamel bezel bed, 3D split-facet diamonds, double sculpted antique-brass ecliptic rails, 5-disc clipped lunar phase register, remembered `AstralGeometry`, and zero-`atan` / zero-`pow` `z^73` stardust AGSL comet ([AstralCompassCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/AstralCompassCanvas.kt), [astral_compass_v2_spec.md](docs/designs/astral_compass_v2_spec.md)).

## Shipped in `v0.9.22-beta` (Liquid Mercury Procedural Skin by GPT 6 Astra)
- [x] **New `Liquid Mercury` procedural watch-face skin (0 KB bitmaps)** — designed by `gpt-6-astra` via Orca: 256-point `EvenOdd` sculpted dark gunmetal torus with tapered chrome studio softbox reflections, 3 shaded satellite mercury droplets, 2 counter-flowing meniscus arcs, and explicit 146 px black center guard ([LiquidMercuryCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/LiquidMercuryCanvas.kt), [liquid_mercury_spec.md](docs/designs/liquid_mercury_spec.md)).
- [x] **Bespoke `LIQUID_MERCURY_AGSL` shader** — 3-crest capillary surface-tension ripple from exact touch origin with analytic thin-film pearl dispersion + periodic molten chrome surge around the torus; strictly bypassed (`renderEffect = null`) during rotary bezel turns and idle.

## Shipped in `v0.9.21-beta` (Astral Compass Procedural Skin by GPT 6.2 Astra)
- [x] **New `Astral Compass` procedural watch-face skin (0 KB bitmaps)** — designed by `gpt-6.2-astra` via Orca: 72-division platinum/midnight outer scale with kite-shaped 45°/90° diamond indices, counter-rotating (`-0.48×`) eccentric brass/gilt astrolabe orbits with constellations & 3-stage lunar phase register, and 4 fixed split-facet sapphire glass pointers ([AstralCompassCanvas.kt](app/src/main/java/com/andykrd/booxturner/ui/AstralCompassCanvas.kt), [astral_compass_spec.md](docs/designs/astral_compass_spec.md)).
- [x] **Bespoke `ASTRAL_COMPASS_AGSL` shader** — celestial silver-sapphire gravitational ripple from exact touch point + rounded-nose orbital shooting-star comet with glittering stardust grains; strictly bypassed (`renderEffect = null`) during rotary bezel turns and idle.

## Shipped in `v0.9.20-beta` (Clean Bezel Mode & Skin Cleanup)
- [x] **Removed `Graffiti Street` skin** (code, AGSL shader, and WebP drawable deleted cleanly).
- [x] **Silent & minimal rotary bezel mode** — suppressed duplicate app haptic on bezel turns (native watch bezel click stays crisp) and simplified bezel animation to pure smooth dial/cloud rotation without heavy shader sweeps (full AGSL shaders + haptic remain active on taps and swipes).

## Shipped in `v0.9.19-beta` (Continuous Gesture Handoff & High-Contrast OLED Shaders)
- [x] **System `animator_duration_scale = 0.0` immunity** — custom `MotionDurationScale(1f)` on animation coroutines guarantees smooth 60fps shaders & springs even when Samsung Watch Sleep/Bedtime/Remove-Animations resets system animation scale to `0.0`.
- [x] **Zero-snap continuous swipe handoff** — background/dial/clouds follow the finger continuously even after the 38dp turn threshold fires, then bake seamlessly (`0.00px` jump) and coast softly on finger release.
- [x] **Clean rotary bezel physics** — removed opposing snap-back twitch; dial/clouds advance continuously in exact bezel rotation direction.
- [x] **High-contrast OLED AGSL shaders (`SkinShaders.kt`)** — Cyber Neon vivid orbital comet & tick ignition; Retro Terminal full-screen glowing CRT radar wedge + 250ms sync pulse; Graffiti Street rock-solid artwork (removed crooked tilt/jump) with vivid neon backlight shockwave & perimeter paint ignition; E-Ink Zen silkier water-ink ripple.

## Shipped in `v0.9.18-beta` (Option A — Apple Watch-grade Motion & Shaders)
- [x] **Rotary bezel default direction fixed** — clockwise = `NEXT`, counter-clockwise = `PREVIOUS` when `Invert direction = OFF` (tested via `GestureClassifier.effectiveRotaryDelta`).
- [x] **Hardware-accelerated AGSL `RuntimeShader` engine (`SkinShaders.kt`, API 33+)** — 4 bespoke 60fps shaders (`Cyber Neon` orbital comet + liquid-glass shockwave, `Retro Terminal` CRT sync glitch + phosphor radar sweep, `E-Ink Zen` sumi-e water ripple from touch origin, `Graffiti Street` kinetic chromatic shockwave) + liquid-glass ripple on gradients/Album Art; strictly 0% GPU/battery cost when idle (`renderEffect = null`).
- [x] **Multi-layer E-Ink Zen parallax** — seamless alpha-feathered `bg_skin_eink_zen_clouds.webp` rendered at two parallax depths drifting over anchored mountains and rippling under the AGSL water-ink shader.
- [x] **Live interactive drag & bezel physics** — rubber-band follow directly under the finger/bezel with spring rebound (safely paused during resting-finger hold window) + shockwaves radiating from exact tap/swipe coordinates.

## Shipped in `v0.9.17-beta`
1. **Default swipe direction: Right (`→`) = NEXT, Left (`←`) = PREV** (`TurnerModels.kt`, `ReaderScreen.kt`, `MainActivity.kt`, `GestureClassifierTest.kt`): `Invert direction` now cleanly flips horizontal swipes + rotary direction + `SWIPE ← PREV` / `SWIPE → PREV` hint without breaking `All Next` taps.
2. **Fix `DeviceProfile` overwrite on reconnect** (`MainActivity.kt`): persists profile edits to `lastDeviceAddress` even while disconnected/reconnecting so `Go7` reconnect never reverts settings.
3. **Remove green status dot in Zen mode** (`ReaderScreen.kt`): hidden HUD now shows only the subtle bottom grab handle (HUD automatically stays open on disconnect).
4. **Per-skin interactive GPU animations (0 KB bloat)** (`ReaderScreen.kt`):
   - `Cyber Neon` & `Retro Terminal`: bezel tachometer/radar scale rotates `±15°`/`±12°` per turn + sweeping neon/phosphor bezel arc + glow flash.
   - `Graffiti Street`: kinetic rim scale pop (`1.07×`), subtle `±4.5°` tilt snap, and neon orange/pink energy burst.
   - `E-Ink Zen`: soft drifting ink mist clouds + gentle paper breath + ink ripple.

## Shipped in `v0.9.16-beta`
1. **`Stealth black` = OFF by default** (`TurnerModels.kt`, `TurnerPreferences.kt`): keeps it as an optional toggle for pitch-dark bedrooms without dimming indicators under a reading lamp.
2. **Custom OLED Watch Skins & 60fps Page-Turn Animations** (`ReaderScreen.kt`, `SettingsScreen.kt`, `drawable-nodpi/bg_skin_*.webp`):
   - Added 4 tightly-cropped `480×480` WebP skins (`E-Ink Zen`, `Cyber Neon`, `Graffiti Street`, `Retro Terminal`) paired with per-theme typography (`Serif`, `Monospace > [ NEXT ]`, `Sans`), flash palettes, expanding ripple pulse ring, and tactile spring scale bounce.
   - Renamed Settings chip to **`Theme & art`**.

## Shipped in `v0.9.15-beta`
1. **2nd-finger / palm cancel for resting-finger lift** (`ReaderScreen.kt`): touching a second finger (or covering with palm) while resting cancels the pending lift-to-turn so you can walk away mid-page without turning a page.
2. **Stop `Next`/`Prev` from hijacking Chromecast onto phone speakers** (`mobile/.../MediaBridgeRepository.kt`): removed the `AudioManager.dispatchMediaKeyEvent` fallback for `NEXT`/`PREVIOUS` when no active phone `MediaSession` exists.
3. **OLED Stealth Blackout** (`ReaderScreen.kt`, `SettingsScreen.kt`, `TurnerPreferences.kt`): toggleable `Stealth black` (default ON) — after 12s in Zen mode, smoothly fades `> NEXT`, ring, and background/album art to pure `#000000`, keeping only a faint (~22%) top status dot + bottom grab handle so orientation and BT status stay visible with zero glare or burn-in.
4. **HUD Center Now-Playing Title & Artist** (`ReaderScreen.kt`, `MainActivity.kt`): when HUD is open and a track is active, replaces the dimmed center `> NEXT` with a clean non-interactive `Title / Artist` readout (swipe-down and center tap still dismiss HUD immediately).

---

## Backlog (Next Milestones / `v1.0.0+`)
- **Spotify Web API integration (Chromecast / Spotify Connect + Reading Playlist save):**
  - Re-expose the PKCE auth card (`PhoneSpotifyAuthHelper.kt`) in Phone Companion and wire `SpotifyConnectClient.kt` on Watch as a reliable fallback whenever phone `MediaSession` sleeps during Chromecast casting (instant cloud `Next`/`Pause` + always-fresh album art even with phone screen off).
  - Add a **`[♥]` / `[+]` save-track button** (in the bottom music row or Media screen, since `3:00` is now the Theme Picker) to save the current track into Liked Songs or a chosen **Reading Playlist** (`PUT /v1/me/tracks` / `POST /v1/playlists/{id}/tracks`).
- **Multi-device & cross-watch compatibility (`v1.0.0` polish):**
  - Test & tune layouts/scaling across different Wear OS watch sizes/shapes (Pixel Watch, Galaxy Watch 4/5/6/7/Ultra, TicWatch, Wear OS 3–6, API 30–32 fallback without AGSL `RuntimeShader`).
  - Expand host device presets & smart auto-detection beyond Onyx Boox Go 7 (iPad/Kindle app, Android tablets, PocketBook, Kobo, PC/Mac presentation clicker / PDF reader profiles + optional mouse/scroll or custom key bindings).
- **Clean battery profiling (without Wi-Fi ADB):**
  - Measure real 30–60 min reading drain via `dumpsys batterystats` after turning Wireless Debugging OFF (`app` vs Bluetooth HID vs screen-on baseline) and optimize wake locks / sensor / recomposition budget if needed.
- **Claude Fable 5.2 High `watchface-kit` + Theme Upgrades (next Devin quota reset):**
  - Build persistent `skia-python` preview + AGSL compiler check toolkit (`watchface-kit`) + concise `docs/WATCHFACE_SDK.md` (~30–40% less quota per skin).
  - Redesign **`Solar Eclipse`** (replacing SWE-2.1 v1) and optionally elevate remaining skins with **Claude Fable 5.2 High**.
- **Release `v1.0.0` prep:**
  - Clean `README.md` with setup instructions, Wear OS & Boox/multi-device guide, screenshots/GIFs, and signed release APK builds.
- **Separate future project in `Projects/Android/` (keep out of Boox Turner):**
  - Standalone Wear OS quick voice-note recorder → Whisper/transcription → Obsidian vault.
