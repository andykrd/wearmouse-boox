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
    NIGHT_EMBER,
    CHRONO_BRASS,
    SOLAR_ECLIPSE,
    GLASS_RIPPLE
}

internal fun resolveShaderPreset(bg: ReaderBackground): SkinShaderPreset = when (bg) {
    ReaderBackground.CYBER_NEON -> SkinShaderPreset.CYBER_NEON
    ReaderBackground.RETRO_TERMINAL -> SkinShaderPreset.RETRO_TERMINAL
    ReaderBackground.EINK_ZEN -> SkinShaderPreset.EINK_ZEN
    ReaderBackground.ASTRAL_COMPASS -> SkinShaderPreset.ASTRAL_COMPASS
    ReaderBackground.LIQUID_MERCURY -> SkinShaderPreset.LIQUID_MERCURY
    ReaderBackground.NIGHT_EMBER -> SkinShaderPreset.NIGHT_EMBER
    ReaderBackground.CHRONO_BRASS -> SkinShaderPreset.CHRONO_BRASS
    ReaderBackground.SOLAR_ECLIPSE -> SkinShaderPreset.SOLAR_ECLIPSE
    ReaderBackground.AMOLED_BLACK -> SkinShaderPreset.NONE
    ReaderBackground.ALBUM_ART,
    ReaderBackground.SIMPLE -> SkinShaderPreset.GLASS_RIPPLE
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
        SkinShaderPreset.NIGHT_EMBER -> NIGHT_EMBER_AGSL
        SkinShaderPreset.CHRONO_BRASS -> CHRONO_BRASS_AGSL
        SkinShaderPreset.SOLAR_ECLIPSE -> SOLAR_ECLIPSE_AGSL
        SkinShaderPreset.GLASS_RIPPLE -> GLASS_RIPPLE_AGSL
        SkinShaderPreset.NONE -> GLASS_RIPPLE_AGSL
    }
}

/**
 * CYBER NEON (refined):
 * - Clean single-sample orbital neon comet gliding around the tachometer rim in turn direction
 * - Delicate crisp touch ring expanding from exact tap origin (no harsh RGB chromatic shake)
 * - Restrained directional magnetic rim glow under live finger drag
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
    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float p = clamp(uProgress, 0.0, 1.0);
    float env = smoothstep(0.0, 0.08, p) * (1.0 - smoothstep(0.68, 1.0, p));

    // Crisp restrained pulse ring from exact touch origin (single clean sample, zero RGB shake)
    float2 toOrigin = fragCoord - uOrigin;
    float distPx = length(toOrigin);
    float reach = 0.50 + length(uOrigin - center) / minDim;
    float wave = distPx / minDim - p * reach * 1.15;
    float dRing = wave / 0.014;
    float ringBand = exp(-(dRing * dRing)) * env;
    float2 dirO = toOrigin / max(distPx, 1.0);
    float2 sampleAt = clamp(fragCoord - dirO * (ringBand * 2.2), float2(0.5), uResolution - float2(0.5));

    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    // Clean periodic orbital comet along the outer tachometer rim
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float rimMask = smoothstep(0.36, 0.425, r) * (1.0 - smoothstep(0.478, 0.500, r));
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float angle = r > 0.001 ? atan(rel.y, rel.x) : 0.0;
    float headAngle = -1.5707963 + dir * (p * 5.4);
    float gap = angle - headAngle;
    float headCore = exp((cos(gap) - 1.0) * 95.0);
    float tail = exp((cos(gap + dir * 0.42) - 1.0) * 14.0);

    float tickBoost = (tail * 0.55 + headCore * 1.1) * rimMask * env;
    col.rgb = clamp(col.rgb * half(1.0 + tickBoost), half3(0.0), half3(col.a));

    float pull = clamp(uDrag, -1.0, 1.0);
    float dragSide = smoothstep(0.0, 0.44, rel.x * sign(pull));
    float dragGlow = abs(pull) * 0.28 * rimMask * dragSide;

    float3 addLight = uAccent * ((tail * 0.28 + headCore * 0.58) * rimMask * env + ringBand * 0.26 + dragGlow)
        + float3(0.92, 0.98, 1.0) * (headCore * rimMask * env * 0.34);
    col.rgb = clamp(col.rgb + half3(addLight) * col.a, half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * RETRO TERMINAL (refined):
 * - Smooth full-dial emerald/amber CRT phosphor radar sweep (zero screen jitter or RGB shake)
 * - Crisp thin sonar ping expanding from exact touch origin
 * - Subtle phosphor scanline texture strictly during active sweep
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
    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float p = clamp(uProgress, 0.0, 1.0);
    float env = smoothstep(0.0, 0.07, p) * (1.0 - smoothstep(0.72, 1.0, p));
    float dir = uDir < 0.0 ? -1.0 : 1.0;

    // Single rock-solid sample (no CRT horizontal shaking or blurry chromatic split)
    half4 src = contents.eval(clamp(fragCoord, float2(0.5), uResolution - float2(0.5)));
    half4 col = half4(src.r, src.g, src.b, src.a);

    // Subtle phosphor scanlines only while radar beam is active
    float motionAmt = clamp(env + abs(uDrag) * 0.35, 0.0, 1.0);
    float scanline = 0.94 + 0.06 * sin(fragCoord.y * 1.85);
    col.rgb *= half(mix(1.0, scanline, motionAmt * 0.65));

    // Smooth full-dial phosphor radar sweep from center to outer bezel
    float2 rel = (fragCoord - center) / minDim;
    float r = length(rel);
    float radarDisk = smoothstep(0.02, 0.08, r) * (1.0 - smoothstep(0.482, 0.500, r));
    float rimBand = smoothstep(0.35, 0.44, r) * (1.0 - smoothstep(0.482, 0.500, r));

    float angle = r > 0.001 ? atan(rel.y, rel.x) : 0.0;
    float beamAngle = -1.5707963 + dir * (p * 6.2831853);
    float diff = (angle - beamAngle) * dir;
    float twoPi = 6.2831853;
    float wrapped = diff - twoPi * floor((diff + twoPi) / twoPi);

    float wedge = exp(wrapped * 2.4) * smoothstep(-1.9, 0.0, wrapped);
    float dLine = abs(wrapped) / 0.042;
    float leadingBeam = exp(-(dLine * dLine));

    float artBoost = (wedge * 0.75 + leadingBeam * 1.25) * radarDisk * env;
    col.rgb = clamp(col.rgb * half(1.0 + artBoost), half3(0.0), half3(col.a));

    float radialWeight = mix(0.16, 0.34, smoothstep(0.06, 0.46, r));
    float beamAdd = (wedge * radialWeight + leadingBeam * 0.52) * radarDisk * env;

    // Thin crisp sonar ping from exact touch origin
    float distO = length(fragCoord - uOrigin) / minDim;
    float dPing = (distO - p * 0.72) / 0.018;
    float originPing = exp(-(dPing * dPing)) * env * 0.28;

    float pull = clamp(uDrag, -1.0, 1.0);
    float dragWake = abs(pull) * 0.22 * rimBand * smoothstep(-0.08, 0.45, rel.x * sign(pull));

    float3 addLight = uAccent * (beamAdd + originPing + dragWake)
        + float3(0.88, 1.0, 0.92) * (leadingBeam * radarDisk * env * 0.22);
    col.rgb = clamp(col.rgb + half3(addLight) * col.a, half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * E-INK ZEN (refined):
 * - Serene restrained sumi-e water ripple radiating from exact touch origin
 * - Gently bends mountains, ink ring & drifting cloud layers with zero harsh flash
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
    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float p = clamp(uProgress, 0.0, 1.0);
    float fade = smoothstep(0.0, 0.10, p) * (1.0 - smoothstep(0.66, 1.0, p));

    float2 toOrigin = fragCoord - uOrigin;
    float distPx = length(toOrigin);
    float dist = distPx / minDim;
    float waveFront = p * 0.90;
    float delta = dist - waveFront;
    float dEnv = delta / 0.075;
    float env = exp(-(dEnv * dEnv)) * fade;
    float rippleWave = sin(delta * 34.0) * env;

    float2 dirO = toOrigin / max(distPx, 1.0);
    float2 displaced = clamp(fragCoord - dirO * (rippleWave * 5.2), float2(0.5), uResolution - float2(0.5));
    half4 src = contents.eval(displaced);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float crest = max(rippleWave, 0.0) * 0.18;
    float dHalo = (dist - waveFront) / 0.032;
    float outerHalo = exp(-(dHalo * dHalo)) * fade * 0.12;

    float2 rel = (fragCoord - uResolution * 0.5) / minDim;
    float dirSheen = smoothstep(-0.15, 0.48, rel.x * uDir) * fade * 0.05;
    float pull = clamp(uDrag, -1.0, 1.0);
    float dragBreath = abs(pull) * 0.10 * smoothstep(0.0, 0.48, rel.x * sign(pull) + 0.15);

    col.rgb = clamp(col.rgb + half3(uAccent * (crest + outerHalo + dirSheen + dragBreath)) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * ASTRAL COMPASS v2 (refined by GPT 6 Astra):
 * - Single-sample celestial gravitational ripple radiating from exact touch origin
 * - Periodic unit-vector orbital shooting-star comet (zero atan, zero pow, zero seam)
 * - 73 sparkling stardust grains via integer complex power z^73
 */
private const val ASTRAL_COMPASS_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

// Unit complex multiplication: integer harmonics stay periodic at every angle.
float2 astralMul(float2 a, float2 b) {
    return float2(a.x * b.x - a.y * b.y, a.x * b.y + a.y * b.x);
}

half4 main(float2 fragCoord) {
    float2 resolution = max(uResolution, float2(1.0));
    float dim = max(min(resolution.x, resolution.y), 1.0);
    float2 center = resolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.065, p)
              * (1.0 - smoothstep(0.76, 1.0, p));
    float disk = 1.0 - smoothstep(0.490, 0.500, radius);
    float material = smoothstep(0.305, 0.325, radius)
                   * (1.0 - smoothstep(0.490, 0.500, radius));

    // Touch-relative propagation; maximum dial distance is offset + 0.5 dim.
    float2 delta = fragCoord - uOrigin;
    float distPx = length(delta);
    float2 normal = delta / max(distPx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * (reach + 0.035) * 1.40;
    float c0 = wave / 0.0038;
    float c1 = (wave + 0.016) / 0.0065;
    float h0 = (wave + 0.009) / 0.025;
    float lead = exp(-c0 * c0) * env;
    float echo = exp(-c1 * c1) * env;
    float halo = exp(-h0 * h0) * env;
    // Bound displacement; no source refraction in the central clearing.
    float displacement = sin(wave * 145.0) * halo * material * 0.0025 * dim;
    float2 sampleAt = clamp(fragCoord - normal * displacement,
                            float2(0.5), resolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    // Start near the touch bearing. Center taps use twelve o'clock.
    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0) : float2(0.0, -1.0);
    float travel = dir * 5.20 * p;
    float2 heading = astralMul(start, float2(cos(travel), sin(travel)));
    // gap.x = cos(angle - head), gap.y = sin(angle - head).
    // Clamp only roundoff: exponents must never become positive.
    float2 gap = float2(dot(radial, heading),
                        radial.y * heading.x - radial.x * heading.y);
    float head = exp((clamp(gap.x, -1.0, 1.0) - 1.0) * 920.0);
    float2 behindA = astralMul(gap, float2(cos(0.13), dir * sin(0.13)));
    float2 behindB = astralMul(gap, float2(cos(0.36), dir * sin(0.36)));
    float2 behindC = astralMul(gap, float2(cos(0.70), dir * sin(0.70)));
    float wakeA = exp((clamp(behindA.x, -1.0, 1.0) - 1.0) * 170.0);
    float wakeB = exp((clamp(behindB.x, -1.0, 1.0) - 1.0) * 48.0);
    float wakeC = exp((clamp(behindC.x, -1.0, 1.0) - 1.0) * 24.0);
    float wake = 0.55 * wakeA + 0.29 * wakeB + 0.12 * wakeC;
    float laneX = (radius - 0.466) / 0.0032;
    float orbit = exp(-laneX * laneX);
    float auraX = (radius - 0.466) / 0.012;
    float aura = exp(-auraX * auraX);

    // 73 grains per revolution. Integer complex powers avoid angle wrapping.
    float2 z2 = astralMul(radial, radial);
    float2 z4 = astralMul(z2, z2);
    float2 z8 = astralMul(z4, z4);
    float2 z16 = astralMul(z8, z8);
    float2 z32 = astralMul(z16, z16);
    float2 z64 = astralMul(z32, z32);
    float2 z73 = astralMul(astralMul(z64, z8), radial);
    float grain = smoothstep(0.80, 0.995, z73.x);
    float shimmer = 0.35 + 0.65 * (0.5 + 0.5 * cos(p * 39.0 + z8.y * 3.0));
    float dustX = (radius - 0.472 - 0.0022 * z8.y) / 0.0019;
    float dust = exp(-dustX * dustX) * grain * shimmer * (wakeB + 0.5 * wakeC);

    float rim = smoothstep(0.414, 0.445, radius)
              * (1.0 - smoothstep(0.485, 0.496, radius));
    // Pull magnitude kills the sign discontinuity at zero exactly.
    float side = smoothstep(0.0, 0.90, radial.x * sign(pull));
    float dragLight = abs(pull) * side * rim;
    float3 silver = float3(0.89, 0.96, 1.0);
    float3 sapphire = float3(0.10, 0.24, 0.62);
    float3 metal = dir > 0.0 ? float3(0.61, 0.80, 1.0)
                            : float3(1.0, 0.73, 0.37);
    metal = mix(metal, clamp(uAccent, float3(0.0), float3(1.0)), 0.10);
    float3 light = disk * (silver * (lead * 0.46 + echo * 0.12)
                          + sapphire * halo * 0.17);
    light += env * disk * (silver * head * orbit * 0.80
                         + metal * (wake * orbit * 0.43
                                  + head * aura * 0.10 + dust * 0.44));
    light += mix(metal, silver, 0.65) * dragLight * (0.035 + aura * 0.13);
    // Multiplication reveals sampled tick/arc/star detail; addition reveals black.
    float boost = material * (lead * 0.70 + halo * 0.24)
                + rim * env * (head * aura * 0.30 + wake * orbit * 0.22)
                + dragLight * 0.16;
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
 * NIGHT EMBER v2 (designed by Claude Fable 5.2):
 * - Radiant heat-shimmer wave from exact touch origin (zero displacement inside 146 px disk)
 * - Molten magma surge (+1.0x bezel fissures) + counter-moving channel glow (-0.35x)
 * - Incandescent gold-white vein ignition gated strictly by warm fissure pixels; zero pow()/atan()
 */
private const val NIGHT_EMBER_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

// Unit complex product: adds two bearings without ever unwrapping an angle.
float2 emberMul(float2 a, float2 b) {
    return float2(a.x * b.x - a.y * b.y, a.x * b.y + a.y * b.x);
}

half4 main(float2 fragCoord) {
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    // Idle contract: untouched content, bit for bit.
    if (p <= 0.001 && abs(pull) <= 0.001) {
        half4 idle = contents.eval(fragCoord);
        return half4(idle.r, idle.g, idle.b, idle.a);
    }

    float2 resolution = max(uResolution, float2(1.0));
    float dim = max(min(resolution.x, resolution.y), 1.0);
    float2 center = resolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.08, p)
              * (1.0 - smoothstep(0.68, 1.0, p));

    // Stone ring only. The safety disk (r <= 146 / 480 = 0.3042) has ring = 0.
    float ring = smoothstep(0.3065, 0.3185, radius)
               * (1.0 - smoothstep(0.4925, 0.4995, radius));
    float bezel = smoothstep(0.3705, 0.3755, radius)
                * (1.0 - smoothstep(0.4885, 0.4925, radius));
    float channel = ring * (1.0 - smoothstep(0.3705, 0.3755, radius));

    // Radiant heat front from the exact touch origin; crosses the far rim by p = 0.72.
    float2 fromTouch = fragCoord - uOrigin;
    float distPx = length(fromTouch);
    float2 normal = fromTouch / max(distPx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * (reach + 0.04) / 0.72;
    float wideX = wave / 0.052;
    float crestX = wave / 0.013;
    float packet = exp(-(wideX * wideX)) * env;
    float crest = exp(-(crestX * crestX)) * env;
    float haze = sin(wave * 84.0) * packet;

    // Heat shimmer: at most about 1.2 px at 480 px, and none in the safety disk.
    float2 sampleAt = clamp(fragCoord - normal * (ring * haze * dim * 0.0025),
                            float2(0.5), resolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);
    // Molten pixels are red without blue; obsidian is neutral and near black.
    float warm = src.r - src.b;
    float vein = smoothstep(0.30, 0.80, warm);
    float halo = smoothstep(0.03, 0.40, warm);

    // Ember surge: starts at the touch bearing (twelve o'clock for centre taps)
    // and glides around the bezel. Screen y points down, so positive is clockwise.
    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0) : float2(0.0, -1.0);
    float travel = dir * 4.40 * p;
    float2 heading = emberMul(start, float2(cos(travel), sin(travel)));
    // gap.x = cos(bearing - head), gap.y = sin(bearing - head).
    float2 gap = float2(clamp(dot(radial, heading), -1.0, 1.0),
                        radial.y * heading.x - radial.x * heading.y);
    float head = exp((gap.x - 1.0) * 30.0);
    float lobe = exp((gap.x - 1.0) * 5.0);
    float2 behind = emberMul(gap, float2(cos(0.55), dir * sin(0.55)));
    float wake = exp((clamp(behind.x, -1.0, 1.0) - 1.0) * 9.0);
    float surge = (0.50 * head + 0.28 * lobe + 0.34 * wake) * env;

    // The magma channel answers the other way at 0.35x, like the Canvas layer.
    float counterTravel = -0.35 * travel;
    float2 counterHeading = emberMul(start, float2(cos(counterTravel),
                                                   sin(counterTravel)));
    float counter = exp((clamp(dot(radial, counterHeading), -1.0, 1.0) - 1.0)
                        * 7.0) * env;

    // Pull magnitude removes the sign discontinuity at zero.
    float side = smoothstep(0.0, 0.90, radial.x * sign(pull));
    float dragLight = abs(pull) * side * ring;

    float3 gold = float3(1.0, 0.714, 0.282);
    float3 copper = float3(0.761, 0.255, 0.047);
    float3 whiteGold = float3(1.0, 0.925, 0.745);
    float3 deepEmber = float3(0.48, 0.11, 0.016);
    // Keep every accent component active while limiting accidental cold input.
    float3 accent = clamp(uAccent, float3(0.45, 0.12, 0.0),
                                   float3(1.0, 0.75, 0.32));
    // Matching resolver accents give exactly molten gold / ember copper.
    float3 ember = mix(dir > 0.0 ? gold : copper, accent, 0.18);

    float lift = bezel * surge + channel * counter * 0.55;
    // Multiplication stokes what already glows; black stays black.
    float boost = ring * packet * 0.32
                + lift * (0.30 + 0.60 * halo)
                + dragLight * 0.26;
    // Addition is the incandescent bloom, gated by the sampled veins.
    float3 light = ember * vein * (lift * 0.42 + ring * packet * 0.20
                                 + dragLight * 0.22);
    light += whiteGold * vein * bezel * head * env * 0.30;
    light += ember * halo * (lift * 0.13 + dragLight * 0.05);
    light += deepEmber * (lift * 0.11 + ring * crest * 0.13 + dragLight * 0.04);
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * CHRONO BRASS (designed by Claude Fable 5.2):
 * - Fine warm-ivory sapphire crest + champagne shoulder from the exact touch origin
 * - Directional polished-metal specular sweep around the brass bezel (champagne gold on
 *   NEXT, bronze-silver on PREV) that catches the engraved gold indices
 * - Counter-moving sheen on the skeleton wheel + live drag rail response
 */
private const val CHRONO_BRASS_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

// Unit complex product: adds two bearings without ever unwrapping an angle.
float2 chronoMul(float2 a, float2 b) {
    return float2(a.x * b.x - a.y * b.y, a.x * b.y + a.y * b.x);
}

half4 main(float2 fragCoord) {
    float2 resolution = max(uResolution, float2(1.0));
    float dim = max(min(resolution.x, resolution.y), 1.0);
    float2 center = resolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float px = 1.0 / dim;
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.06, p)
              * (1.0 - smoothstep(0.74, 1.0, p));

    float disk = 1.0 - smoothstep(0.490, 0.500, radius);
    float material = smoothstep(0.322, 0.328, radius) * disk;
    float bezel = smoothstep(0.4125, 0.4165, radius)
                * (1.0 - smoothstep(0.4885, 0.4925, radius));
    float gear = smoothstep(0.324, 0.329, radius)
               * (1.0 - smoothstep(0.4045, 0.4095, radius));

    // Crest from the exact touch origin; the far edge is crossed by p = 0.74.
    float2 delta = fragCoord - uOrigin;
    float distPx = length(delta);
    float2 normal = delta / max(distPx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float wave = distPx / dim - p * (reach + 0.03) / 0.74;
    float c0 = wave / (1.15 * px);
    float c1 = (wave + 5.0 * px) / (4.0 * px);
    float c2 = (wave + 15.0 * px) / (15.0 * px);
    float lead = exp(-c0 * c0) * env;
    float shoulder = exp(-c1 * c1) * env;
    float glow = exp(-c2 * c2) * env;
    // Crystal caustic: strongest along the 10:30 key-light axis.
    float2 keyLight = float2(-0.7071068, -0.7071068);
    float facet = dot(normal, keyLight);
    float glint = 0.40 + 0.60 * facet * facet;

    // Sub-pixel compression on the metal only; the black centre is never displaced.
    float2 sampleAt = clamp(
        fragCoord - normal * ((lead * 0.70 + shoulder * 0.30) * material),
        float2(0.5), resolution - float2(0.5));
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);
    float lum = dot(float3(src.r, src.g, src.b), float3(0.2126, 0.7152, 0.0722));
    float engraved = smoothstep(0.14, 0.58, lum);

    // Specular head starts at the touch bearing. Centre taps use twelve o'clock.
    // Screen y points down, so a positive turn is clockwise.
    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0) : float2(0.0, -1.0);
    float travel = dir * 4.40 * p;
    float2 heading = chronoMul(start, float2(cos(travel), sin(travel)));
    // gap.x = cos(bearing - head), gap.y = sin(bearing - head).
    float2 gap = float2(dot(radial, heading),
                        radial.y * heading.x - radial.x * heading.y);
    float gx = clamp(gap.x, -1.0, 1.0);
    float core = exp((gx - 1.0) * 300.0);
    float lobe = exp((gx - 1.0) * 16.0);
    float2 behind = chronoMul(gap, float2(cos(0.22), dir * sin(0.22)));
    float wake = exp((clamp(behind.x, -1.0, 1.0) - 1.0) * 44.0);
    float twin = exp((-gx - 1.0) * 22.0);
    float sweep = (0.90 * core + 0.40 * lobe + 0.22 * wake + 0.14 * twin) * env;

    // The wheel answers the other way at 0.42x, like the Canvas plane beneath it.
    float counterTravel = -0.42 * travel;
    float2 counterHeading = chronoMul(start, float2(cos(counterTravel),
                                                    sin(counterTravel)));
    float counterLobe = exp((clamp(dot(radial, counterHeading), -1.0, 1.0) - 1.0)
                            * 9.0) * env;

    // Polished rails at r = 228.4 and r = 200.4 of the 480-unit dial.
    float railA = (radius - 0.4758) / (1.5 * px);
    float railB = (radius - 0.4175) / (1.3 * px);
    float rails = max(exp(-railA * railA), exp(-railB * railB));

    // Pull magnitude removes the sign discontinuity at zero.
    float side = smoothstep(0.0, 0.90, radial.x * sign(pull));
    float dragLight = abs(pull) * side * bezel;

    float3 ivory = float3(1.0, 0.957, 0.863);
    float3 champagne = float3(1.0, 0.851, 0.541);
    float3 bronzeSilver = float3(0.765, 0.788, 0.796);
    float3 accent = clamp(uAccent, float3(0.0), float3(1.0));
    // Matching resolver accents give exactly champagne / bronze-silver.
    float3 metal = mix(dir > 0.0 ? champagne : bronzeSilver, accent, 0.18);
    float3 crestTint = mix(ivory, metal, 0.24);

    float3 light = disk * (crestTint * lead * glint * 0.50
                         + metal * shoulder * 0.13
                         + metal * glow * 0.035);
    light += metal * sweep * bezel * (rails * 0.46 + engraved * 0.40 + 0.03);
    light += ivory * core * env * bezel * (rails * 0.40 + engraved * 0.30);
    light += mix(metal, ivory, 0.35) * dragLight
           * (rails * 0.16 + engraved * 0.07 + 0.02);
    // Multiplication lifts sampled engraving; addition is what reads on OLED black.
    float boost = material * (lead * 0.60 + shoulder * 0.22)
                + bezel * sweep * 0.90
                + gear * counterLobe * 0.34
                + dragLight * 0.18;
    col.rgb = clamp(col.rgb * half(1.0 + boost) + half3(light) * col.a,
                    half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * SOLAR ECLIPSE (designed by SWE-2.1 XHigh):
 * - Crisp pearlescent shockwave from exact touch origin + periodic harmonic coronal flare
 * - Zero pow(), zero atan() seam, single child sample
 */
private const val SOLAR_ECLIPSE_AGSL = """
uniform shader contents;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uDir;
uniform float uDrag;
uniform float3 uAccent;

float2 eclipseMul(float2 a, float2 b) {
    return float2(a.x * b.x - a.y * b.y, a.x * b.y + a.y * b.x);
}

half4 main(float2 fragCoord) {
    float2 resolution = max(uResolution, float2(1.0));
    float dim = max(min(resolution.x, resolution.y), 1.0);
    float2 center = resolution * 0.5;
    float2 rel = (fragCoord - center) / dim;
    float radius = length(rel);
    float2 radial = rel / max(radius, 0.0001);
    float px = 1.0 / dim;
    float p = clamp(uProgress, 0.0, 1.0);
    float pull = clamp(uDrag, -1.0, 1.0);
    float dir = uDir < 0.0 ? -1.0 : 1.0;
    float env = smoothstep(0.0, 0.075, p)
              * (1.0 - smoothstep(0.72, 1.0, p));

    float2 fromTouch = fragCoord - uOrigin;
    float distancePx = length(fromTouch);
    float2 normal = fromTouch / max(distancePx, 1.0);
    float reach = 0.50 + length(uOrigin - center) / dim;
    float front = p * (reach + 0.07) * 1.32;
    float wave = distancePx / dim - front;
    float crestX = wave / (2.4 * px);
    float echoX = (wave + 0.018) / (4.8 * px);
    float haloX = (wave + 0.008) / 0.026;
    float packetX = wave / 0.042;
    float crest = exp(-(crestX * crestX)) * env;
    float echo = exp(-(echoX * echoX)) * env;
    float halo = exp(-(haloX * haloX)) * env;
    float packet = exp(-(packetX * packetX)) * env;
    float ripple = sin(wave * 165.0) * packet;

    float2 sampleAt = clamp(
        fragCoord - normal * (ripple * dim * 0.0015 + crest * 0.25),
        float2(0.5),
        resolution - float2(0.5)
    );
    half4 src = contents.eval(sampleAt);
    half4 col = half4(src.r, src.g, src.b, src.a);

    float2 originRel = uOrigin - center;
    float originLength = length(originRel);
    float2 start = originLength > 1.0
                 ? originRel / max(originLength, 1.0)
                 : float2(0.0, -1.0);
    float travel = dir * 5.35 * p;
    float2 heading = eclipseMul(start, float2(cos(travel), sin(travel)));

    float2 gap = float2(
        dot(radial, heading),
        radial.y * heading.x - radial.x * heading.y
    );
    float head = exp((clamp(gap.x, -1.0, 1.0) - 1.0) * 560.0);
    float2 behindA = eclipseMul(gap, float2(cos(0.12), dir * sin(0.12)));
    float2 behindB = eclipseMul(gap, float2(cos(0.32), dir * sin(0.32)));
    float2 behindC = eclipseMul(gap, float2(cos(0.62), dir * sin(0.62)));
    float tailA = exp((clamp(behindA.x, -1.0, 1.0) - 1.0) * 180.0);
    float tailB = exp((clamp(behindB.x, -1.0, 1.0) - 1.0) * 70.0);
    float tailC = exp((clamp(behindC.x, -1.0, 1.0) - 1.0) * 34.0);
    float flareHead = head * env;
    float flareWake = (0.58 * tailA + 0.27 * tailB + 0.15 * tailC) * env;

    float rim = smoothstep(0.330, 0.345, radius)
              * (1.0 - smoothstep(0.470, 0.488, radius));
    float lane = 1.0 - smoothstep(0.8 * px, 2.2 * px, abs(radius - 0.338));
    float auraX = (radius - 0.370) / 0.048;
    float aura = exp(-(auraX * auraX)) * rim;
    float disk = 1.0 - smoothstep(0.488, 0.500, radius);

    float2 z2 = eclipseMul(radial, radial);
    float2 z3 = eclipseMul(z2, radial);
    float2 z4 = eclipseMul(z2, z2);
    float2 z7 = eclipseMul(z4, z3);
    float filament = 0.62 + 0.38 * (0.60 * z3.x + 0.40 * z7.x);
    float flare = (flareHead + 0.45 * flareWake) * lane * filament;

    float side = smoothstep(-0.08, 0.45, rel.x * sign(pull));
    float dragLight = abs(pull) * side * rim;

    float3 silver = float3(0.91, 0.95, 1.0);
    float3 paleGold = float3(1.0, 0.82, 0.48);
    float3 waveColor = mix(silver, paleGold, 0.36);
    float3 accent = clamp(uAccent, float3(0.0), float3(1.0));
    float3 nextColor = mix(mix(silver, paleGold, 0.58), accent, 0.12);
    float3 amber = float3(0.86, 0.42, 0.14);
    float3 indigo = float3(0.23, 0.18, 0.48);
    float3 prevColor = mix(mix(indigo, amber, 0.32), accent, 0.18);
    float3 flareColor = dir > 0.0 ? nextColor : prevColor;

    float waveLight = crest * 0.40 + echo * 0.14 + halo * 0.09;
    float3 light = waveColor * (waveLight * disk);
    light += flareColor * (flare * 0.46 + flareWake * aura * 0.15);
    light += silver * (flareHead * lane * 0.14);
    light += mix(flareColor, silver, 0.68)
           * (dragLight * (lane * 0.12 + aura * 0.045));

    float boost = rim * (halo * 0.20 + flare * 0.42 + dragLight * 0.12)
                + disk * packet * 0.05;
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
