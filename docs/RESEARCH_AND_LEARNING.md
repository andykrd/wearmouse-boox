# Shaders, Procedural Graphics & Motion Design — Study & Inspiration Hub (`RESEARCH_AND_LEARNING.md`)

Owner's personal study guide and inspiration directory for building intuition in **shaders (GLSL / Android AGSL)**, **procedural 2D/3D graphics**, **horological lighting**, and **micro-interaction design**.

---

## 1. Core Study Path (From Zero to Reading & Directing Shaders Confidently)

### Module 1 — How GPUs & Fragment Shaders Actually Think
- **Concept:** Unlike CPU loops that draw shapes one by one, a fragment shader runs the **same tiny function in parallel for every pixel `(fragCoord.x, fragCoord.y)` simultaneously** and returns one color `half4(r, g, b, a)`.
- **Key building blocks:** Normalized coordinates `uv`, `length()`, `smoothstep()` (the magic function behind anti-aliased edges and soft glows), `mix()`, `clamp()`, `exp()`.
- **Best interactive start (free):**
  - **[The Book of Shaders](https://thebookofshaders.com/)** (Patricio Gonzalez Vivo) — chapters *Hello World*, *Uniforms*, *Shaping Functions*, *Colors*, *Shapes*. Interactive live editor right in the browser!
- **Best 20-minute video intro (YouTube):**
  - **kishimisu — *"An introduction to Shader Art Coding"*** (clear visual step-by-step from blank screen to animated glowing geometry in Shadertoy).

### Module 2 — Signed Distance Fields (SDFs) & Polar Coordinates (The Secret Behind Circular Watch Faces!)
- **Concept:** How to draw crisp rings, arcs, ticks, facets, blades, and organic ripples using pure math (`radius = length(rel)`, `angle`, unit complex rotation without `atan` seams).
- **Best references (free):**
  - **[Inigo Quilez — 2D Distance Functions](https://iquilezles.org/articles/distfunctions2d/)** — the bible of procedural geometry (used by Pixar and Shadertoy legends).
  - **Freya Holmér — *"Shaders for Game Devs"* (YouTube playlist)** — arguably the clearest visual teacher on vectors, dot products, lighting, and shaders ever recorded.
  - **The Art of Code (Martijn Steinrucken, YouTube)** — *Shadertoy for Absolute Beginners* & polar coordinate tutorials.

### Module 3 — Lighting, Materials & Making 2D Look Like Real 3D Metal / Obsidian / Glass
- **Concept:** Why `Chrono Brass` and `Night Ember v2` look like real physical watches instead of flat cartoons:
  - Fixed studio key light (`10:30` vector) + `dot(normal, lightDir)` specular highlight;
  - Multi-layer additive glow (`BlendMode.Plus`) vs `BlendMode.Modulate` heat-map masking;
  - Specular vs diffuse falloff, bevel chamfers, rim lighting (Fresnel), caustics.
- **Hands-on practice:** Open our own [ChronoBrassCanvas.kt](../app/src/main/java/com/andykrd/booxturner/ui/ChronoBrassCanvas.kt), [NightEmberCanvas.kt](../app/src/main/java/com/andykrd/booxturner/ui/NightEmberCanvas.kt), and [SkinShaders.kt](../app/src/main/java/com/andykrd/booxturner/ui/SkinShaders.kt) side by side and dissect how `uOrigin`, `uProgress`, `dot(radial, heading)`, and `exp(...)` work!

### Module 4 — Android AGSL vs GLSL (What's Different on Wear OS / Watch 7)
- **AGSL (`RuntimeShader` on Android 13+ / API 33+):** Google's SkSL-based shader language — ~90% identical to Shadertoy GLSL, with key quirks:
  - `half4` / `float2` / `float3` instead of `vec4` / `vec2` / `vec3`;
  - `contents.eval(coord)` samples the Compose UI rendered underneath;
  - Mali-G68 GPU safety rules (see [WATCHFACE_SDK.md](WATCHFACE_SDK.md)).
- **Official reference:** Android Developers — *AGSL (Android Graphics Shading Language) Quick Reference*.

### Module 5 — Motion Design & Micro-Interaction Physics
- **Concept:** Easing curves (`ease-in / cruise / ease-out`), critically damped vs underdamped springs, flywheel inertia, parallax depth ratios, and why **differential motion** (counter-rotation, aperture opening) captivates the eye.
- **Resources:**
  - **WWDC — *"Designing Fluid Interfaces"* (Apple, 2018)** — timeless 1-hour masterclass on springs, velocity handoff, zero-snap gestures, and tactile physics (the exact philosophy we used for Boox Turner's zero-snap swipe handoff and Bezel Flywheel!).
  - **Emil Kowalski / Rauno Freiberg (`rauno.me/craft`)** — modern craft essays on micro-interactions & tactile UI feel.

---

## 2. Top Inspiration Sites & Exact Search Keywords

### Independent Haute Horlogerie (Best Reference for Materials, Facets & Pure-Black OLED Contrast)
- **Sites:** `hodinkee.com`, `monochrome-watches.com`, official brand galleries & Instagram:
  - **H. Moser & Cie — `Vantablack`** (pure black center + razor-sharp rim craft — literally our AMOLED philosophy!)
  - **Ressence — `Type 3`** (oil-filled domed dial with orbital rotating discs)
  - **Urwerk** & **MB&F** (kinetic mechanical satellites & sculptural depth)
  - **Van Cleef & Arpels — `Midnight Planétarium`** (celestial counter-rotating orbits)
  - **A. Lange & Söhne / Patek / Breguet** (Côtes de Genève, guilloché, beveled chamfers)

### Shaders & Procedural Visuals
- **Shadertoy (`shadertoy.com`)** — live GLSL code + preview; directly translatable to Android AGSL!
  - Keywords: `ferrofluid`, `eclipse corona`, `aurora borealis`, `water caustics`, `sumi-e ink`, `camera aperture iris`, `volcanic magma`, `bioluminescence`, `nebula parallax`, `liquid chrome`.
- **Codrops (`tympanus.net/codrops`)** — cutting-edge WebGL/shader & interactive motion demos.

### UI Motion, Lighting & Material Moodboards
- **Dribbble (`dribbble.com`)** & **Behance (`behance.net`)**:
  - Keywords: `circular UI microinteraction`, `smartwatch motion design`, `Apple Watch face concept`, `luxury dark watch dial`, `kinetic typography circular`, `skeuomorphic OLED watch`.
- **Cosmos (`cosmos.so`)**, **Are.na (`are.na`)**, **Pinterest**:
  - Keywords: `chiaroscuro dark metal macro`, `leica aperture blades macro`, `obsidian magma texture`, `japanese ink mountain minimalist night`, `dark glass refraction macro`, `brushed brass bevel macro`.
