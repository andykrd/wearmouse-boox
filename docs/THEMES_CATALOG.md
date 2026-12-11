# Boox Turner — Watch-Face Studio & Kinetic Categories (`THEMES_CATALOG.md`)

Living art-direction catalog for Boox Turner themes. Use this file in the **Watch-Face Studio** thread to brainstorm ideas per category, pick the next theme for **Claude Fable 5.2 High**, and track quality upgrades.

---

## Core Design Insight
The human eye is captivated by **differential motion between layers** (counter-rotation, atmospheric parallax, mechanical opening/morphing, fluid physics) paired with **fixed directional lighting (`10:30` key light)** and a **pure OLED `#000000` center (`r <= 146 px`)**. Single flat rings spinning uniformly feel mechanical-flat by comparison.

---

## The 5 Kinetic Categories

### 1. `Horology / Counter-Rotating` (Механика и противовращение)
Two concentric mechanical planes rotating in opposite directions (`+1.0×` outer vs `-0.35×..-0.48×` inner) under fixed case lighting — creates genuine 3D physical watchmaking depth.

| Theme | Status | Author Model | Notes |
|---|---|---|---|
| **Chrono Brass** | Shipped (`v0.9.24`) | `Claude Fable 5.2 High` | Benchmark #1: Côtes de Genève mainplate, `-0.42×` 72-tooth brass wheel, 72-lobe guilloché, `10:30` studio light. |
| **Night Ember v2** | Shipped (`v0.9.25`) | `Claude Fable 5.2 High` | Benchmark #2: 12-facet carved obsidian bezel over counter-rotating (`-0.35×`) molten magma channel, `30°` keystone docking. |
| **Astral Compass v2** | Shipped (`v0.9.23`) | `GPT-6 Astra` | Solid keeper: sapphire enamel scale + `-0.48×` brass astrolabe & lunar register. |
| **Cyber Neon** | Shipped (raster) | Image Gen + AGSL | Liked by owner, but currently single-ring raster PNG. *Future Fable upgrade:* procedural vector + counter-rotating inner HUD/tachometer ring. |
| **Retro Terminal** | Shipped (raster) | Image Gen + AGSL | Liked by owner, currently single-ring raster PNG. *Future Fable upgrade:* procedural vector + counter-rotating rangefinder/radar reticle. |

---

### 2. `Parallax Worlds` (Живые миры — НЕ про круги!)
Breaks completely away from "watch bezel rings": turns the round AMOLED display into a **living circular window / porthole** into an atmospheric world with multi-depth parallax layers drifting on every page turn, touch-down glide, and bezel spin.

| Theme | Status | Author Model | Notes |
|---|---|---|---|
| **E-Ink Zen** | Shipped (`v0.9.18`) | Image Gen + 2-layer Cloud Parallax | Unexpected owner favorite — came alive through drifting dual-depth sumi-e mist clouds over ink mountains. |

**Ideas Backlog (`Parallax Worlds`):**
- **Deep Space Drift:** 3 parallax depth planes of crisp starfields, faint cosmic dust, and subtle nebula rim — you glide through space page by page while the center stays pure OLED black.
- **Abyssal Bioluminescence:** Dark ocean trench silhouette along the outer edge + slow-drifting underwater caustics and rare luminous deep-sea plankton particles.
- **Twilight Dunes:** Layered dark desert silhouettes under twilight indigo/amber horizon haze with drifting moonlit wind/sand mist.
- **Rain on Midnight Glass:** Subtle distant bokeh city lights along the bottom arc + fine illuminated raindrops shifting along dark glass on turns.

---

### 3. `Fluid & Light` (Жидкости, плазма, оптика)
Organic light, liquid metal, magnetic ferrofluids, plasma coronas, and silk aurora ribbons reacting fluidly to touch bearing and rotation.

| Theme | Status | Author Model | Notes |
|---|---|---|---|
| **Liquid Mercury** | Shipped (`v0.9.22`) | `GPT-6 Astra` | Technically slick sculpted chrome torus + 3 droplets, neutral palette (keep for variety). |
| **Solar Eclipse (v1)** | **Needs Fable v2 Redesign** | `SWE-2.1 XHigh` (Free) | Too flat/plain vs Fable skins. **#1 priority for next Fable 5.2 quota reset!** |

**Ideas Backlog (`Fluid & Light`):**
- **Solar Eclipse v2 (Priority #1 — Fable 5.2):** Sculptural total eclipse with rich volumetric corona silk filaments, counter-drifting solar plasma wisps, warm chromosphere prominences, dramatic diamond-ring flare reacting to bezel angle, and obsidian lunar silhouette.
- **Ferrofluid Crown:** Pitch-black magnetic liquid ring whose glossy specular spikes dynamically lean, ripple, and pull toward swipe/bezel motion.
- **Aurora Borealis Ribbon:** Layered translucent emerald/violet silk curtains undulating gracefully around the outer rim against deep arctic black.

---

### 4. `Aperture & Morphing` (Раскрывающиеся механизмы — NEW!)
Not rotation and not scrolling — **radial opening, closing, breathing, and geometric morphing**. Zero themes built yet; huge Apple-Watch-grade wow potential.

**Ideas Backlog (`Aperture & Morphing`):**
- **Leica Camera Iris (Диафрагма):** 7–9 matte anodized-black metallic lens blades with razor-thin brushed chamfer edges framing the `146 px` center; on tap, swipe, 3s touch-down glide, or bezel spin, the blades **mechanically pivot open and close** like a real camera shutter/aperture, catching fixed `10:30` studio light along every blade edge!
- **Origami / Faceted Prism Ring:** Interlocking dark-ceramic triangular facets around the perimeter that subtly tilt, breathe, and catch iridescent edge highlights.
- **Mechanical Shutter / Vault Leaves:** Industrial precision titanium/brass petals expanding outward with subtle counter-twist.

---

### 5. `Minimal & Utility` (Минимализм и медиа)
Clean functional themes with zero visual distraction.

| Theme | Status | Notes |
|---|---|---|
| **Album art** (`1/11`) | Shipped (`v0.9.25`) | Live blurred Spotify cover when playing; sleek procedural dark-vinyl + Spotify emerald grooves when idle. |
| **Simple** (`10/11`) | Shipped (`v0.9.25`) | Unified radial gradient theme with inline 4-color swatch selector (`Aurora`, `Warm`, `Emerald`, `Violet`). |
| **AMOLED Black** (`11/11`) | Shipped (`v0.9.25`) | Pure `#000000` battery-max minimal mode at the end of the carousel. |

---

## Daily Fable 5.2 Production Pipeline
1. Pick 1 category & refine 1–2 concrete concepts in the **Watch-Face Studio** thread.
2. Ensure `docs/WATCHFACE_SDK.md` + `watchface-kit` (`skia-python` preview + AGSL compiler check) are ready so Fable 5.2 spends ~30–40% less Devin Pro quota (~15–20% daily per hero skin).
3. Launch **`Claude Fable 5.2 High`** in an isolated Orca worktree (`--permission-mode dangerous --model claude-fable-5-2-high`).
4. Visually inspect Fable's Skia render sheet + integrate into `wearmouse-boox` + verify live on Watch 7 with `0` `SkinShaders:E` errors.
