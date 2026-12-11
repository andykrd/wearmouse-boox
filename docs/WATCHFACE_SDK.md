# Boox Turner — Watch-Face Technical SDK (`WATCHFACE_SDK.md`)

Compact engineering contract for building procedural Wear OS skins and AGSL shaders for **Boox Turner** on **Samsung Galaxy Watch 7** (`480×480` round AMOLED, 340 dpi, Wear OS 6 / API 36, Mali-G68 GPU).

---

## 1. Hard Visual & Performance Invariants
- **Design coordinate space:** `480 × 480` centered at `(0, 0)`, scaled by `size.minDimension / 480f`.
- **OLED center safety disk (`r <= 146 px`):** Pure `#000000` inside `r <= 146 px` (draw an opaque black `drawCircle(Color.Black, 147f, Offset.Zero)` **last** in the Canvas pass so antialiased edges never bleed above `0/255`). This guarantees high legibility for `NEXT` / `SWIPE ← PREV`, HUD icons, and low OLED power.
- **Zero bitmap assets (`0 KB`):** 100% procedural Compose `Canvas` (`Path`, `Brush`, `Stroke`, `BlendMode`).
- **Zero per-frame allocations:** Pre-build all `Path`, `Brush`, `Stroke`, and arrays once inside a `remember { ...Geometry() }` object. Never allocate inside `Canvas { ... }`.
- **Draw-call budget:** Target `<= 65` draw calls per frame. Prefer layered additive strokes/fills over expensive `clipPath` or offscreen layers.
- **Fixed studio lighting (`10:30` key light):** Keep the primary light source fixed to the watch case (10:30 upper-left key, 4:30 subtle fill) while mechanical layers rotate beneath it. This creates genuine 3D physicality rather than flat texture spinning.
- **Unwrapped angle safety:** Accept unbounded `Float` angles (`dialAngleDegrees`), convert to `Double` before applying layer multipliers (`+1.0×`, `-0.35×`, `-0.42×`), then reduce `% 360.0` before narrowing to `Float`.

---

## 2. Drop-In Composable Contract
Place new skins in `app/src/main/java/com/andykrd/booxturner/ui/<Name>Canvas.kt` (`package com.andykrd.booxturner.ui`).

Expose:
```kotlin
@Composable
internal fun <Name>Background(
    phaseDeg: Float,          // continuous unwrapped angle from ReaderScreen (taps, swipes, 3s glide, 60fps bezel flywheel)
    dragNormalized: Float,    // -1f..+1f live horizontal swipe drag (0f when idle or in Bezel Mode)
    flashAlpha: Float,        // 0f..1f optional short Canvas lift
    accentColor: Color,       // active NEXT/PREV accent from ReaderSkinStyle
    modifier: Modifier = Modifier
)
```
Recommended `ReaderSkinStyle` fields to specify in your design doc:
- `primaryColor`, `secondaryColor` (readable on `#000000` OLED center)
- `nextFlashColor`, `prevFlashColor`
- `fontFamily` (`FontFamily.Default` / `SansSerif` / `Serif` / `Monospace` — zero custom font files)
- `bouncePeakScale` (`1.02f..1.03f` restrained)
- `motionStyle` (`ROTARY_DIAL` or `ZEN_MIST`)
- `dialStepDegrees` (e.g., `6f`, `12f`, `18f`, or `30f` to dock indices cleanly under 12 o'clock)
- `shaderDurationMs` (`540..780 ms`) and `shaderEasing` (`LinearEasing` when shader shapes its own envelope)

---

## 3. AGSL `RuntimeShader` Rules (API 33+ / Mali-G68)
Every shader in `app/src/main/java/com/andykrd/booxturner/ui/SkinShaders.kt` MUST obey this exact uniform header:
```glsl
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;
```

Strict SkSL / Mali-G68 constraints:
1. **Every single uniform MUST be actively read and contribute to the return value inside `main()`.** Otherwise SkSL optimizes it out and Android `RuntimeShader.setFloatUniform(...)` throws `IllegalArgumentException`.
2. **NO expanding tap/swipe rings across the center!** Use `uOrigin` as the **starting bearing angle** of the material effect (e.g., magma surge in veins, specular sweep on brass, coronal flare, orbital comet) — never draw a distracting white/colored shockwave circle over the center disk.
3. **ZERO `pow()` calls** (Mali-G68 / SkSL NaN risk on `pow(0.0, e)` — use `x * x` or `exp(...)`).
4. **ZERO `atan()` branch-cut seams** — prefer unit complex multiplication (`float2(a.x*b.x - a.y*b.y, a.x*b.y + a.y*b.x)`) and `dot(radial, heading)` / `cos(gap)`.
5. **Explicit `half4` initialization** (`half4 col = half4(src.r, src.g, src.b, src.a);`) and premultiplied alpha preservation (`clamp(..., half3(0.0), half3(col.a))`).
6. **Exact idle bypass:** When `uProgress <= 0.001 && abs(uDrag) <= 0.001`, return `contents.eval(fragCoord)` bit-for-bit untouched. (`SkinShaderPool` also sets `renderEffect = null` when idle and during Bezel Mode for 0% GPU cost.)
7. **Single child sample:** Call `contents.eval(...)` at most once per pixel.

---

## 4. Visual Verification & Windows Worker Rules
- **Windows file editing:** Always use native file **Write / Edit** tools (never `cat <<'EOF'` shell heredocs, which can hang on Windows).
- **Local preview & AGSL check (`watchface-kit` — planned in `C:\Users\ashul\Projects\Android\.tools\watchface-kit\`):**
  - Render `480×480` idle, `1440×480` 3-angle rotation sheet, zoomed detail crops, and multi-frame AGSL renders via `skia-python` (`skia.RuntimeEffect.MakeForShader`) to inspect visually before delivering Kotlin code.
- **On-device verification:** After integrating into `wearmouse-boox`, run:
  ```powershell
  .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon
  ```
  Install on Watch 7, inspect screenshots via `adb shell screencap -p /sdcard/tmp.png; adb pull ...`, and verify `adb logcat -d -s SkinShaders:E AndroidRuntime:E` is **100% empty**.
