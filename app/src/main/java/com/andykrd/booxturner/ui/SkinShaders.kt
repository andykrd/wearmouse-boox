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
        val activeDrag = kotlin.math.abs(dragNormalized) > 0.015f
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
 * - Liquid-glass shockwave refraction expanding from exact tap/swipe origin
 * - Directional luminous energy comet racing around the circular tachometer rim
 * - Subtle chromatic edge split on the wave crest + live drag magnetic rim glow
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
    float fade = sin(p * 3.14159265) * (1.0 - p * 0.35);

    // Radial liquid-glass shockwave from exact touch origin
    float2 toOrigin = fragCoord - uOrigin;
    float distO = length(toOrigin) / minDim;
    float waveR = p * 0.95;
    float dWave = (distO - waveR) / 0.065;
    float ringBand = exp(-(dWave * dWave)) * fade;
    float2 dirO = toOrigin / max(length(toOrigin), 1.0);
    float2 refractOffset = dirO * (ringBand * 11.0);

    // Subtle RGB chromatic split on wave crest
    float2 chroma = dirO * (ringBand * 3.2);
    float2 pR = clamp(fragCoord - refractOffset + chroma, float2(0.0), uResolution - float2(1.0));
    float2 pG = clamp(fragCoord - refractOffset,          float2(0.0), uResolution - float2(1.0));
    float2 pB = clamp(fragCoord - refractOffset - chroma, float2(0.0), uResolution - float2(1.0));

    half4 cR = contents.eval(pR);
    half4 cG = contents.eval(pG);
    half4 cB = contents.eval(pB);
    half4 col = half4(cR.r, cG.g, cB.b, cG.a);

    // Directional orbital energy comet along outer bezel ring
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float rimMask = smoothstep(0.36, 0.43, r) * (1.0 - smoothstep(0.475, 0.505, r));

    float angle = atan(rel.y, rel.x);
    float headAngle = -1.5707963 + uDir * (p * 4.9);
    float diff = (angle - headAngle) * uDir;
    float twoPi = 6.2831853;
    float wrapped = diff - twoPi * floor((diff + twoPi) / twoPi);
    float tail = exp(wrapped * 2.4) * smoothstep(-2.6, -0.02, wrapped);
    float dHead = abs(wrapped) / 0.16;
    float headGlow = exp(-(dHead * dHead));
    float comet = (tail * 0.55 + headGlow * 0.95) * rimMask * fade;

    // Live interactive drag magnetic rim highlight
    float dragAbs = abs(uDrag);
    float dragSide = smoothstep(0.05, 0.48, rel.x * sign(uDrag));
    float dragGlow = dragAbs * 0.42 * rimMask * dragSide;

    // Wave ring specular highlight
    float waveGlow = ringBand * 0.34;

    float3 addLight = uAccent * (comet + waveGlow + dragGlow) + float3(0.92, 0.98, 1.0) * (headGlow * rimMask * fade * 0.45);
    col.rgb = clamp(col.rgb + half3(addLight), half3(0.0), half3(1.0));
    return col;
}
"""

/**
 * RETRO TERMINAL:
 * - Authentic fast horizontal CRT sync glitch + RGB phosphor chromatic aberration
 * - Rotating green/amber phosphor radar sweep beam with persistence trail
 * - Crisp phosphor blip radiating from exact touch origin + transient CRT scanlines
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
    float fade = sin(p * 3.14159265);

    // Fast decaying horizontal CRT sync jitter (strongest in first 180ms)
    float glitchEnv = exp(-p * 7.5) * smoothstep(0.0, 0.06, p);
    float band = sin(fragCoord.y * 0.14 + p * 38.0) * sin(fragCoord.y * 0.037 - p * 19.0);
    float jitterX = band * 12.0 * glitchEnv * uDir;

    // Subtle RGB phosphor separation
    float chromaPx = (4.5 * glitchEnv + abs(uDrag) * 2.2) * uDir;
    float2 sampleBase = float2(fragCoord.x + jitterX, fragCoord.y);
    float2 pR = clamp(sampleBase + float2(chromaPx, 0.0), float2(0.0), uResolution - float2(1.0));
    float2 pG = clamp(sampleBase,                          float2(0.0), uResolution - float2(1.0));
    float2 pB = clamp(sampleBase - float2(chromaPx, 0.0), float2(0.0), uResolution - float2(1.0));

    half4 cR = contents.eval(pR);
    half4 cG = contents.eval(pG);
    half4 cB = contents.eval(pB);
    half4 col = half4(cR.r, cG.g, cB.b, cG.a);

    // Phosphor CRT scanline modulation during motion
    float motionAmt = clamp(fade + abs(uDrag) * 0.5, 0.0, 1.0);
    float scanline = 0.90 + 0.10 * sin(fragCoord.y * 1.9);
    float scanFactor = mix(1.0, scanline, motionAmt * 0.75);
    col.rgb *= half(scanFactor);

    // Directional phosphor radar sweep beam around bezel
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float radarZone = smoothstep(0.16, 0.24, r) * (1.0 - smoothstep(0.47, 0.505, r));
    float angle = atan(rel.y, rel.x);
    float beamAngle = -1.5707963 + uDir * (p * 5.2);
    float diff = (angle - beamAngle) * uDir;
    float twoPi = 6.2831853;
    float wrapped = diff - twoPi * floor((diff + twoPi) / twoPi);
    float persistence = exp(wrapped * 2.8) * smoothstep(-2.2, 0.0, wrapped);
    float dBeam = abs(wrapped) / 0.08;
    float beamEdge = exp(-(dBeam * dBeam));
    float radarGlow = (persistence * 0.26 + beamEdge * 0.65) * radarZone * fade;

    // Crisp phosphor ping expanding from touch origin
    float distO = length(fragCoord - uOrigin) / minDim;
    float dPing = (distO - p * 0.75) / 0.045;
    float originPing = exp(-(dPing * dPing)) * fade * 0.30;

    // Live drag phosphor wake
    float dragWake = abs(uDrag) * 0.25 * smoothstep(0.32, 0.48, r);

    col.rgb = clamp(col.rgb + half3(uAccent * (radarGlow + originPing + dragWake)), half3(0.0), half3(1.0));
    return col;
}
"""

/**
 * E-INK ZEN:
 * - Serene liquid sumi-e water ripple radiating from exact touch origin
 * - Dual concentric sine wave refraction gently bending mountains, ink ring & clouds
 * - Soft warm-ivory / parchment-gold specular crest + directional mist sheen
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
    float fade = sin(p * 3.14159265) * (1.0 - p * 0.30);

    // Concentric sumi-e water ripple from finger origin
    float2 toOrigin = fragCoord - uOrigin;
    float dist = length(toOrigin) / minDim;
    float waveFront = p * 0.92;
    float delta = dist - waveFront;
    float dEnv = delta / 0.095;
    float env = exp(-(dEnv * dEnv)) * fade;
    float rippleWave = sin(delta * 42.0) * env;

    float2 dirO = toOrigin / max(length(toOrigin), 1.0);
    float2 displaced = clamp(fragCoord - dirO * (rippleWave * 8.5), float2(0.0), uResolution - float2(1.0));
    half4 col = contents.eval(displaced);

    // Soft ink-paper luminous crest on water ripple + directional mist sheen
    float crest = max(rippleWave, 0.0) * 0.26;
    float dHalo = (dist - waveFront) / 0.045;
    float outerHalo = exp(-(dHalo * dHalo)) * fade * 0.18;

    float2 rel = (fragCoord - uResolution * 0.5) / minDim;
    float dirSheen = smoothstep(-0.2, 0.48, rel.x * uDir) * fade * 0.08;
    float dragBreath = abs(uDrag) * 0.14 * smoothstep(0.0, 0.48, rel.x * sign(uDrag) + 0.15);

    col.rgb = clamp(col.rgb + half3(uAccent * (crest + outerHalo + dirSheen + dragBreath)), half3(0.0), half3(1.0));
    return col;
}
"""

/**
 * GRAFFITI STREET:
 * - High-energy elastic shockwave blasting from exact tap origin
 * - Bold chromatic spray-paint RGB dispersion along the shockwave ring
 * - Directional neon rim burst lighting up the street-art border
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
    float fade = pow(max(1.0 - p, 0.0001), 1.25) * smoothstep(0.0, 0.08, p);

    // Punchy shockwave ring from tap point
    float2 toOrigin = fragCoord - uOrigin;
    float dist = length(toOrigin) / minDim;
    float waveR = p * 1.05;
    float dRing = (dist - waveR) / 0.075;
    float ring = exp(-(dRing * dRing)) * fade;
    float2 dirO = toOrigin / max(length(toOrigin), 1.0);

    // Chromatic spray-paint dispersion
    float2 warp = dirO * (ring * 14.0);
    float2 split = dirO * (ring * 5.2 * uDir);
    float2 pR = clamp(fragCoord - warp + split, float2(0.0), uResolution - float2(1.0));
    float2 pG = clamp(fragCoord - warp,         float2(0.0), uResolution - float2(1.0));
    float2 pB = clamp(fragCoord - warp - split, float2(0.0), uResolution - float2(1.0));

    half4 cR = contents.eval(pR);
    half4 cG = contents.eval(pG);
    half4 cB = contents.eval(pB);
    half4 col = half4(cR.r, cG.g, cB.b, cG.a);

    // Neon splash rim flash
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float rim = smoothstep(0.32, 0.47, r);
    float rimBurst = rim * fade * 0.42;

    // Live drag rim aura
    float dragGlow = abs(uDrag) * 0.36 * rim * smoothstep(-0.1, 0.45, rel.x * sign(uDrag));

    float3 waveTint = mix(uAccent, float3(0.22, 0.88, 1.0), 0.30 * p);
    col.rgb = clamp(col.rgb + half3(waveTint * (ring * 0.42 + rimBurst + dragGlow)), half3(0.0), half3(1.0));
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
    float fade = sin(p * 3.14159265) * (1.0 - p * 0.35);

    float2 toOrigin = fragCoord - uOrigin;
    float dist = length(toOrigin) / minDim;
    float waveR = p * 0.95;
    float dGlass = (dist - waveR) / 0.065;
    float ring = exp(-(dGlass * dGlass)) * fade;
    float2 dirO = toOrigin / max(length(toOrigin), 1.0);

    float2 displaced = clamp(fragCoord - dirO * (ring * 9.0), float2(0.0), uResolution - float2(1.0));
    half4 col = contents.eval(displaced);

    float2 rel = (fragCoord - center) / minDim;
    float rim = smoothstep(0.34, 0.49, length(rel));
    float dirGloss = rim * smoothstep(-0.1, 0.45, rel.x * uDir) * fade * 0.14;
    float dragGloss = rim * abs(uDrag) * 0.24 * smoothstep(-0.1, 0.45, rel.x * sign(uDrag));

    col.rgb = clamp(col.rgb + half3(uAccent * (ring * 0.28 + dirGloss + dragGloss)), half3(0.0), half3(1.0));
    return col;
}
"""
