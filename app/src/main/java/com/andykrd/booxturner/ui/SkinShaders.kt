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
    GRAFFITI_STREET,
    GLASS_RIPPLE
}

internal fun resolveShaderPreset(bg: ReaderBackground): SkinShaderPreset = when (bg) {
    ReaderBackground.CYBER_NEON -> SkinShaderPreset.CYBER_NEON
    ReaderBackground.RETRO_TERMINAL -> SkinShaderPreset.RETRO_TERMINAL
    ReaderBackground.EINK_ZEN -> SkinShaderPreset.EINK_ZEN
    ReaderBackground.GRAFFITI_STREET -> SkinShaderPreset.GRAFFITI_STREET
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
        SkinShaderPreset.GRAFFITI_STREET -> GRAFFITI_STREET_AGSL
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
 * GRAFFITI STREET:
 * - Zero crooked tilting or jarring jumps: the street-art stays rock solid!
 * - Vivid dual-tone neon shockwave ring expands cleanly across the black center from tap origin
 * - When the wave hits the perimeter, it ignites the graffiti rings from within like neon tubes
 * - Smooth luminous neon rim aura follows live finger drag
 */
private const val GRAFFITI_STREET_AGSL = """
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
    float env = smoothstep(0.0, 0.07, p) * pow(max(1.0 - p, 0.0001), 0.78);

    // Crisp luminous neon wave expanding from exact touch point (100% vivid on black center)
    float2 toOrigin = fragCoord - uOrigin;
    float dist = length(toOrigin) / minDim;
    float waveR = p * 0.92;
    float dRing = (dist - waveR) / 0.045;
    float ring = exp(-(dRing * dRing)) * env;
    float dCore = (dist - waveR) / 0.016;
    float ringCore = exp(-(dCore * dCore)) * env;
    float2 dirO = toOrigin / max(length(toOrigin), 1.0);

    // Subtle chromatic spray-paint dispersion strictly along the passing wave crest
    float2 warp = dirO * (ring * 7.5);
    float2 split = dirO * (ring * 3.8 * uDir);
    float2 pR = clamp(fragCoord - warp + split, float2(0.0), uResolution - float2(1.0));
    float2 pG = clamp(fragCoord - warp,         float2(0.0), uResolution - float2(1.0));
    float2 pB = clamp(fragCoord - warp - split, float2(0.0), uResolution - float2(1.0));

    half4 cR = contents.eval(pR);
    half4 cG = contents.eval(pG);
    half4 cB = contents.eval(pB);
    half4 col = half4(cR.r, cG.g, cB.b, cG.a);

    // Ignite the street-art graffiti rings around the perimeter as the wave arrives
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float rimZone = smoothstep(0.28, 0.42, r) * (1.0 - smoothstep(0.482, 0.505, r));
    float rimArrival = smoothstep(0.14, 0.45, p) * pow(max(1.0 - p, 0.0001), 0.85);
    float artLum = max(max(float(col.r), float(col.g)), float(col.b));
    float paintMask = smoothstep(0.05, 0.35, artLum);

    // Neon tube ignition on the graffiti pigments themselves + outer rim glow
    float paintIgnition = (rimArrival * 1.45 + ring * 1.8) * rimZone * paintMask;
    col.rgb = clamp(col.rgb * half(1.0 + paintIgnition), half3(0.0), half3(1.0));

    // Dual-tone street palette shifting warm neon -> electric cyan/magenta along wave & perimeter
    float angle = atan(rel.y, rel.x);
    float gradMix = 0.5 + 0.5 * sin(angle * 2.0 + uDir * p * 4.0);
    float3 secondaryNeon = float3(0.18, 0.88, 1.0);
    float3 waveColor = mix(uAccent, secondaryNeon, gradMix * 0.45);

    // Smooth live drag neon rim glow (no tilting!)
    float dragRim = abs(uDrag) * 0.55 * rimZone * smoothstep(-0.12, 0.45, rel.x * sign(uDrag));

    float3 addLight = waveColor * (ring * 0.72 + rimZone * rimArrival * 0.30 + dragRim)
        + float3(1.0, 0.96, 0.90) * (ringCore * 0.45);
    col.rgb = clamp(col.rgb + half3(addLight), half3(0.0), half3(1.0));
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
