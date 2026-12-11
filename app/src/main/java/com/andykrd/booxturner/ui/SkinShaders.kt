package com.andykrd.booxturner.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.andykrd.booxturner.model.ReaderBackground

private const val TAG_SHADERS = "SkinShaders"

/**
 * Hardware-accelerated AGSL RuntimeShader engine (Android 13+ / API 33+, e.g. Watch 7 Wear OS 6).
 *
 * Shaders are ONLY bound when [progress] is actively animating or the user is dragging;
 * when idle, [buildRenderEffect] returns null so idle GPU/battery cost is strictly 0%.
 */
internal enum class SkinShaderPreset {
    NONE,
    CYBER_NEON,
    RETRO_TERMINAL,
    EINK_ZEN,
    ASTRAL_COMPASS,
    LIQUID_MERCURY,
    GLASS_RIPPLE
}

internal fun resolveShaderPreset(bg: ReaderBackground): SkinShaderPreset = when (bg) {
    ReaderBackground.CYBER_NEON -> SkinShaderPreset.CYBER_NEON
    ReaderBackground.RETRO_TERMINAL -> SkinShaderPreset.RETRO_TERMINAL
    ReaderBackground.EINK_ZEN -> SkinShaderPreset.EINK_ZEN
    ReaderBackground.ASTRAL_COMPASS -> SkinShaderPreset.ASTRAL_COMPASS
    ReaderBackground.LIQUID_MERCURY -> SkinShaderPreset.LIQUID_MERCURY
    ReaderBackground.AMOLED_BLACK -> SkinShaderPreset.NONE
    ReaderBackground.ALBUM_ART,
    ReaderBackground.MIDNIGHT_AURORA,
    ReaderBackground.WARM_AMBER,
    ReaderBackground.EMERALD_MIST,
    ReaderBackground.COSMIC_VIOLET -> SkinShaderPreset.GLASS_RIPPLE
}

/**
 * Holds compiled [RuntimeShader] instances per preset (API 33+) to avoid shader recompilation
 * during 60fps animation frames.
 */
internal class SkinShaderPool {
    private val cache = mutableMapOf<SkinShaderPreset, Any>()
    private val failedPresets = mutableSetOf<SkinShaderPreset>()

    fun buildRenderEffect(
        preset: SkinShaderPreset,
        widthPx: Float,
        heightPx: Float,
        originX: Float,
        originY: Float,
        progress: Float,
        dirSign: Float,
        dragNormalized: Float,
        accentColor: Color
    ): ComposeRenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (preset == SkinShaderPreset.NONE || preset in failedPresets) return null
        if (widthPx <= 1f || heightPx <= 1f) return null

        val activeTurn = progress > 0.002f && progress < 0.998f
        val activeDrag = kotlin.math.abs(dragNormalized) > 0.012f
        if (!activeTurn && !activeDrag) return null

        return buildApi33Effect(
            preset = preset,
            widthPx = widthPx,
            heightPx = heightPx,
            originX = originX,
            originY = originY,
            progress = if (activeTurn) progress else 0f,
            dirSign = dirSign,
            dragNormalized = dragNormalized,
            accentColor = accentColor
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun buildApi33Effect(
        preset: SkinShaderPreset,
        widthPx: Float,
        heightPx: Float,
        originX: Float,
        originY: Float,
        progress: Float,
        dirSign: Float,
        dragNormalized: Float,
        accentColor: Color
    ): ComposeRenderEffect? {
        return runCatching {
            val shader = (cache.getOrPut(preset) {
                RuntimeShader(shaderSourceFor(preset))
            }) as RuntimeShader

            shader.setFloatUniform("uResolution", widthPx, heightPx)
            shader.setFloatUniform("uOrigin", originX, originY)
            shader.setFloatUniform("uProgress", progress)
            shader.setFloatUniform("uDir", dirSign)
            shader.setFloatUniform("uDrag", dragNormalized)
            shader.setFloatUniform(
                "uAccent",
                accentColor.red,
                accentColor.green,
                accentColor.blue
            )

            RenderEffect
                .createRuntimeShaderEffect(shader, "contents")
                .asComposeRenderEffect()
        }.onFailure { err ->
            Log.e(TAG_SHADERS, "Failed to run AGSL shader $preset", err)
            failedPresets.add(preset)
        }.getOrNull()
    }

    private fun shaderSourceFor(preset: SkinShaderPreset): String = when (preset) {
        SkinShaderPreset.CYBER_NEON -> CYBER_NEON_AGSL
        SkinShaderPreset.RETRO_TERMINAL -> RETRO_TERMINAL_AGSL
        SkinShaderPreset.EINK_ZEN -> EINK_ZEN_AGSL
        SkinShaderPreset.ASTRAL_COMPASS -> ASTRAL_COMPASS_AGSL
        SkinShaderPreset.LIQUID_MERCURY -> LIQUID_MERCURY_AGSL
        SkinShaderPreset.GLASS_RIPPLE -> GLASS_RIPPLE_AGSL
        SkinShaderPreset.NONE -> GLASS_RIPPLE_AGSL
    }
}

/**
 * CYBER NEON:
 * - Vivid luminous orbital energy comet racing 300 deg around the tachometer bezel
 *   in the exact turn direction, actively igniting scale tick marks as it passes
 * - Crisp glowing energy ring expanding from exact touch origin across pure-black center
 * - Smooth magnetic neon rim buildup under live finger drag
 */
private const val CYBER_NEON_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float2 center = uResolution * 0.5;
    float minDim = min(uResolution.x, uResolution.y);
    float p = clamp(uProgress, 0.0, 1.0);
    // Quick attack, long graceful tail so the rim sweep stays vivid all the way around
    float env = smoothstep(0.0, 0.08, p) * pow(max(1.0 - p, 0.0001), 0.72);

    // Expanding luminous wave ring from exact touch/swipe origin (visible even on pure black)
    float2 toOrigin = fragCoord - uOrigin;
    float distO = length(toOrigin) / minDim;
    float waveR = p * 0.88;
    float dWave = (distO - waveR) / 0.042;
    float ringBand = exp(-(dWave * dWave)) * env;
    float2 dirO = toOrigin / max(length(toOrigin), 1.0);
    float2 refractOffset = dirO * (ringBand * 9.0);

    float2 chroma = dirO * (ringBand * 3.0);
    float2 pR = clamp(fragCoord - refractOffset + chroma, float2(0.0), uResolution - float2(1.0));
    float2 pG = clamp(fragCoord - refractOffset,          float2(0.0), uResolution - float2(1.0));
    float2 pB = clamp(fragCoord - refractOffset - chroma, float2(0.0), uResolution - float2(1.0));

    half4 cR = contents.eval(pR);
    half4 cG = contents.eval(pG);
    half4 cB = contents.eval(pB);
    half4 col = half4(cR.r, cG.g, cB.b, cG.a);

    // Bright orbital energy comet sweeping the outer cyber tachometer bezel
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float rimMask = smoothstep(0.32, 0.41, r) * (1.0 - smoothstep(0.478, 0.505, r));
    float edgeLine = smoothstep(0.455, 0.480, r) * (1.0 - smoothstep(0.488, 0.502, r));

    float angle = atan(rel.y, rel.x);
    float headAngle = -1.5707963 + uDir * (p * 5.6);
    float diff = (angle - headAngle) * uDir;
    float twoPi = 6.2831853;
    float wrapped = diff - twoPi * floor((diff + twoPi) / twoPi); // [-2pi..0)
    float tail = exp(wrapped * 1.45) * smoothstep(-3.2, -0.01, wrapped);
    float dHead = abs(wrapped) / 0.14;
    float headCore = exp(-(dHead * dHead));

    // Ignite the underlying tachometer tick artwork where the comet passes
    float tickBoost = (tail * 1.35 + headCore * 1.9) * rimMask * env;
    col.rgb = clamp(col.rgb * half(1.0 + tickBoost), half3(0.0), half3(1.0));

    // Additive luminous neon comet + crisp white-hot head + outer rim pulse
    float cometAdd = (tail * 0.52 + headCore * 0.95) * rimMask * env;
    float perimeterPulse = edgeLine * env * 0.45;
    float ringLight = ringBand * 0.55;

    // Live interactive drag magnetic rim glow on the side you pull toward
    float dragAbs = abs(uDrag);
    float dragSide = smoothstep(-0.08, 0.45, rel.x * sign(uDrag));
    float dragGlow = dragAbs * 0.58 * rimMask * dragSide;

    float3 addLight = uAccent * (cometAdd + perimeterPulse + ringLight + dragGlow)
        + float3(0.95, 0.99, 1.0) * (headCore * rimMask * env * 0.62);
    col.rgb = clamp(col.rgb + half3(addLight), half3(0.0), half3(1.0));
    return col;
}
"""

/**
 * RETRO TERMINAL:
 * - Full-screen CRT Phosphor Radar Sweep (visible across the entire dark center AND outer scale!)
 * - Crisp glowing leading radar beam + 110 deg decaying emerald/amber phosphor wedge
 * - Smooth 260ms CRT horizontal sync pulse + RGB phosphor fringe + origin radar ping
 */
private const val RETRO_TERMINAL_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float2 center = uResolution * 0.5;
    float minDim = min(uResolution.x, uResolution.y);
    float p = clamp(uProgress, 0.0, 1.0);
    float env = smoothstep(0.0, 0.06, p) * pow(max(1.0 - p, 0.0001), 0.78);

    // Smooth, clearly readable ~250ms CRT horizontal sync pulse (not a blink-and-miss 80ms twitch)
    float glitchEnv = exp(-p * 3.8) * smoothstep(0.0, 0.05, p);
    float band = sin(fragCoord.y * 0.095 + p * 26.0) * sin(fragCoord.y * 0.025 - p * 12.0);
    float jitterX = band * 8.5 * glitchEnv * uDir;

    float chromaPx = (3.8 * glitchEnv + abs(uDrag) * 2.0) * uDir;
    float2 sampleBase = float2(fragCoord.x + jitterX, fragCoord.y);
    float2 pR = clamp(sampleBase + float2(chromaPx, 0.0), float2(0.0), uResolution - float2(1.0));
    float2 pG = clamp(sampleBase,                          float2(0.0), uResolution - float2(1.0));
    float2 pB = clamp(sampleBase - float2(chromaPx, 0.0), float2(0.0), uResolution - float2(1.0));

    half4 cR = contents.eval(pR);
    half4 cG = contents.eval(pG);
    half4 cB = contents.eval(pB);
    half4 col = half4(cR.r, cG.g, cB.b, cG.a);

    // Subtle phosphor CRT scanlines while active
    float motionAmt = clamp(env + abs(uDrag) * 0.5, 0.0, 1.0);
    float scanline = 0.88 + 0.12 * sin(fragCoord.y * 1.85);
    col.rgb *= half(mix(1.0, scanline, motionAmt * 0.70));

    // Full-dial CRT Radar Sweep from center out to perimeter (clearly visible on pure black!)
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float radarDisk = smoothstep(0.02, 0.08, r) * (1.0 - smoothstep(0.482, 0.502, r));
    float rimBand = smoothstep(0.34, 0.44, r) * (1.0 - smoothstep(0.482, 0.502, r));

    float angle = atan(rel.y, rel.x);
    float beamAngle = -1.5707963 + uDir * (p * 6.2831853);
    float diff = (angle - beamAngle) * uDir;
    float twoPi = 6.2831853;
    float wrapped = diff - twoPi * floor((diff + twoPi) / twoPi); // [-2pi..0)

    // Wide luminous phosphor persistence wedge (~105 deg) + sharp bright leading line
    float wedge = exp(wrapped * 1.9) * smoothstep(-2.3, 0.0, wrapped);
    float dLine = abs(wrapped) / 0.055;
    float leadingBeam = exp(-(dLine * dLine));

    // Boost underlying radar tick marks & crosshair rings as the beam sweeps over them
    float artBoost = (wedge * 1.15 + leadingBeam * 1.8) * radarDisk * env;
    col.rgb = clamp(col.rgb * half(1.0 + artBoost), half3(0.0), half3(1.0));

    // Visible additive green/amber phosphor glow across the dark center + bright leading needle
    float radialWeight = mix(0.28, 0.52, smoothstep(0.06, 0.46, r));
    float beamAdd = (wedge * radialWeight + leadingBeam * 0.78) * radarDisk * env;

    // Crisp sonar ping ring from exact touch origin
    float distO = length(fragCoord - uOrigin) / minDim;
    float dPing = (distO - p * 0.72) / 0.032;
    float originPing = exp(-(dPing * dPing)) * env * 0.48;

    // Smooth live drag rim wake
    float dragWake = abs(uDrag) * 0.36 * rimBand * smoothstep(-0.1, 0.45, rel.x * sign(uDrag));

    float3 addLight = uAccent * (beamAdd + originPing + dragWake)
        + float3(0.88, 1.0, 0.92) * (leadingBeam * radarDisk * env * 0.36);
    col.rgb = clamp(col.rgb + half3(addLight), half3(0.0), half3(1.0));
    return col;
}
"""

/**
 * E-INK ZEN:
 * - Serene liquid sumi-e water ripple radiating from exact touch origin
 * - Dual concentric sine wave refraction gently bending mountains, ink ring & both cloud layers
 * - Soft warm-ivory / parchment-gold specular crest + subtle directional mist sheen
 */
private const val EINK_ZEN_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float minDim = min(uResolution.x, uResolution.y);
    float p = clamp(uProgress, 0.0, 1.0);
    float fade = sin(p * 3.14159265) * (1.0 - p * 0.25);

    // Concentric sumi-e water ripple from finger origin
    float2 toOrigin = fragCoord - uOrigin;
    float dist = length(toOrigin) / minDim;
    float waveFront = p * 0.92;
    float delta = dist - waveFront;
    float dEnv = delta / 0.095;
    float env = exp(-(dEnv * dEnv)) * fade;
    float rippleWave = sin(delta * 40.0) * env;

    float2 dirO = toOrigin / max(length(toOrigin), 1.0);
    float2 displaced = clamp(fragCoord - dirO * (rippleWave * 9.0), float2(0.0), uResolution - float2(1.0));
    half4 col = contents.eval(displaced);

    // Soft ink-paper luminous crest on water ripple + directional mist sheen
    float crest = max(rippleWave, 0.0) * 0.30;
    float dHalo = (dist - waveFront) / 0.042;
    float outerHalo = exp(-(dHalo * dHalo)) * fade * 0.22;

    float2 rel = (fragCoord - uResolution * 0.5) / minDim;
    float dirSheen = smoothstep(-0.2, 0.48, rel.x * uDir) * fade * 0.09;
    float dragBreath = abs(uDrag) * 0.16 * smoothstep(0.0, 0.48, rel.x * sign(uDrag) + 0.15);

    col.rgb = clamp(col.rgb + half3(uAccent * (crest + outerHalo + dirSheen + dragBreath)), half3(0.0), half3(1.0));
    return col;
}
"""

/**
 * ASTRAL COMPASS (designed by GPT 6.2 Astra):
 * - Single-sample celestial gravitational ripple radiating from exact touch origin
 * - Narrow silver crest inside sapphire halo that illuminates astrolabe ticks & stars
 * - Rounded-nose orbital shooting-star comet with sparkling stardust grains attached to orbit
 */
private const val ASTRAL_COMPASS_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float dim = max(min(uResolution.x, uResolution.y), 1.0);
    float2 center = 0.5 * uResolution;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float p = clamp(uProgress, 0.0, 1.0);
    float env = smoothstep(0.0, 0.085, p) * (1.0 - smoothstep(0.58, 1.0, p));

    float2 delta = fragCoord - uOrigin;
    float distPx = length(delta);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * reach;
    float narrow = wave / 0.0075;
    float broad = wave / 0.025;
    float crest = exp(-narrow * narrow) * env;
    float halo = exp(-broad * broad) * env;
    float2 normal = delta / max(distPx, 1.0);
    float2 sampleAt = clamp(fragCoord - normal * (halo * 0.005 * dim),
                            float2(0.5), uResolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float tau = 6.2831853;
    float angle = radius > 0.001 ? atan(rel.y, rel.x) : 0.0;
    float headAngle = -1.5707963 + dir * (4.72 * p);
    float signedGap = dir * (angle - headAngle);
    float gap = signedGap - tau * floor(signedGap / tau + 0.5);
    float lane = (radius - 0.463) / 0.0038;
    float orbit = exp(-lane * lane);
    float nose = gap / 0.031;
    float head = exp(-nose * nose) * orbit;
    float tail = smoothstep(-1.30, -0.02, gap) * (1.0 - smoothstep(-0.02, 0.012, gap));
    tail = tail * tail;
    float dustLane = (radius - 0.468 - 0.0025 * sin(23.0 * angle)) / 0.0019;
    float grains = smoothstep(0.71, 0.99, cos(83.0 * angle + sin(9.0 * angle)));
    float dust = exp(-dustLane * dustLane) * grains * tail;

    float rim = smoothstep(0.408, 0.453, radius) * (1.0 - smoothstep(0.48, 0.493, radius));
    float pull = clamp(uDrag, -1.0, 1.0);
    float side = smoothstep(0.05, 0.44, rel.x * sign(pull));
    float dragLight = 0.16 * abs(pull) * side * rim;
    float boost = halo * smoothstep(0.30, 0.32, radius) * 0.87
                + env * rim * (head + tail * 0.32);

    float3 silver = float3(0.84, 0.93, 1.0);
    float3 metal = dir > 0.0 ? float3(0.57, 0.79, 1.0) : float3(0.96, 0.70, 0.39);
    metal = mix(metal, uAccent, 0.28);
    float3 light = float3(0.14, 0.32, 0.76) * halo * 0.23 + silver * crest * 0.28;
    light += metal * (env * (orbit * tail * 0.56 + dust * 0.46) + dragLight);
    light += mix(metal, silver, 0.72) * head * env * 0.92;
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * LIQUID MERCURY (designed by GPT 6 Astra):
 * - Single-sample capillary 3-crest surface-tension ripple from exact touch origin
 * - Analytic thin-film pearl dispersion confined to the liquid crest
 * - Periodic molten chrome surge around the mercury torus + live drag sheen
 */
private const val LIQUID_MERCURY_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float dim = max(min(uResolution.x, uResolution.y), 1.0);
    float2 center = uResolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float2 tangent = float2(-radial.y, radial.x);
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.07, p)
              * (1.0 - smoothstep(0.68, 1.0, p));

    // Exact input origin, not the dial center. The farthest rim is crossed
    // before fade-out even when the finger starts on the opposite edge.
    float2 fromTouch = fragCoord - uOrigin;
    float touchDistance = length(fromTouch);
    float2 waveNormal = fromTouch / max(touchDistance, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float front = p * (reach + 0.09) * 1.30;
    float wave = touchDistance / dim - front;
    float envelopeX = wave / 0.063;
    float packet = exp(-(envelopeX * envelopeX)) * env;
    float capillary = sin(wave * 225.0) * packet;

    // Three narrow, unequal crests: fluid surface tension rather than a glow disk.
    float c0 = wave / 0.0038;
    float c1 = (wave + 0.027) / 0.0050;
    float c2 = (wave + 0.054) / 0.0065;
    float lead = exp(-(c0 * c0));
    float second = exp(-(c1 * c1));
    float third = exp(-(c2 * c2));
    float crests = (lead + 0.50 * second + 0.23 * third) * env;

    float rim = smoothstep(0.335, 0.365, radius)
              * (1.0 - smoothstep(0.482, 0.498, radius));
    float angle = radius > 0.001 ? atan(rel.y, rel.x) : 0.0;
    float2 originRel = uOrigin - center;
    float originAngle = length(originRel) > 1.0
                      ? atan(originRel.y, originRel.x) : -1.5707963;
    float headAngle = originAngle + dir * 5.20 * p;
    float gap = angle - headAngle;
    // Periodic lobes avoid a visible atan seam at +/- pi.
    float head = exp((cos(gap) - 1.0) * 24.0);
    float wake = exp((cos(gap + dir * 0.36) - 1.0) * 7.0);
    float surge = (0.74 * head + 0.26 * wake) * env;
    float laneX = (radius - 0.424 - 0.006 * sin(3.0 * angle - p * 9.0 * dir)) / 0.023;
    float lane = exp(-(laneX * laneX));
    float thinX = (radius - 0.432 - 0.006 * sin(3.0 * angle - p * 9.0 * dir)) / 0.0038;
    float thinLane = exp(-(thinX * thinX));

    // Drag sheen is continuous through zero; sign is multiplied by |pull|.
    float side = smoothstep(-0.15, 0.42, rel.x * sign(pull));
    float dragSheen = abs(pull) * side * rim;
    float rimWobble = rim * capillary;
    float2 offset = waveNormal * (rimWobble * 0.010 * dim);
    offset += tangent * (rim * surge * sin(gap * 2.0) * 0.005 * dim);
    offset += radial * (rim * surge * 0.003 * dim);
    offset += tangent * (dragSheen * pull * 0.0025 * dim);
    float2 sampleAt = clamp(fragCoord - offset,
                            float2(0.5), uResolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float3 ice = float3(0.80, 0.92, 0.98);
    float3 champagne = float3(0.94, 0.78, 0.71);
    float3 metal = dir > 0.0 ? ice : champagne;
    metal = mix(metal, clamp(uAccent, float3(0.0), float3(1.0)), 0.22);
    float3 pearl = float3(0.94, 0.97, 1.0);
    // Thin-film hue separation is confined to the crest, never rainbow fill.
    float dispersionPhase = wave * 160.0 + angle * 2.0;
    float3 dispersion = float3(
        0.5 + 0.5 * cos(dispersionPhase),
        0.5 + 0.5 * cos(dispersionPhase + 2.0943951),
        0.5 + 0.5 * cos(dispersionPhase + 4.1887902)
    );
    float3 crestColor = mix(pearl, dispersion, 0.16);
    float disk = 1.0 - smoothstep(0.490, 0.500, radius);
    // Additive light is essential: multiplying black cannot reveal a ripple.
    // The background is opaque, and alpha multiplication preserves premultiplication.
    float3 light = crestColor * (crests * 0.40 * disk);
    light += metal * (packet * 0.025 * disk);
    light += metal * (surge * rim * lane * 0.26);
    light += pearl * (head * env * rim * thinLane * 0.48);
    light += mix(metal, pearl, 0.55) * (dragSheen * lane * 0.18);
    float boost = rim * (abs(capillary) * 0.26 + surge * lane * 0.25);
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * GLASS RIPPLE (for Album Art & OLED Gradients):
 * - Sleek Apple Watch liquid-glass refraction wave from exact tap origin
 * - Subtle directional sheen + live drag rim response
 */
private const val GLASS_RIPPLE_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

half4 main(float2 fragCoord) {
    float2 center = uResolution * 0.5;
    float minDim = min(uResolution.x, uResolution.y);
    float p = clamp(uProgress, 0.0, 1.0);
    float fade = sin(p * 3.14159265) * (1.0 - p * 0.30);

    float2 toOrigin = fragCoord - uOrigin;
    float dist = length(toOrigin) / minDim;
    float waveR = p * 0.92;
    float dGlass = (dist - waveR) / 0.052;
    float ring = exp(-(dGlass * dGlass)) * fade;
    float2 dirO = toOrigin / max(length(toOrigin), 1.0);

    float2 displaced = clamp(fragCoord - dirO * (ring * 10.0), float2(0.0), uResolution - float2(1.0));
    half4 col = contents.eval(displaced);

    float2 rel = (fragCoord - center) / minDim;
    float rim = smoothstep(0.34, 0.49, length(rel));
    float dirGloss = rim * smoothstep(-0.1, 0.45, rel.x * uDir) * fade * 0.18;
    float dragGloss = rim * abs(uDrag) * 0.30 * smoothstep(-0.1, 0.45, rel.x * sign(uDrag));

    col.rgb = clamp(col.rgb + half3(uAccent * (ring * 0.42 + dirGloss + dragGloss)), half3(0.0), half3(1.0));
    return col;
}
"""
