package com.example.ui.underwater

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect

/**
 * Ambient ocean caustics & depth shader rendered on the GPU via AGSL (Android 13+/14+).
 */
const val CAUSTIC_BACKGROUND_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float3 uTopColor;
    uniform float3 uBottomColor;
    uniform float3 uCausticColor;
    uniform float uIntensity;
    uniform float2 uWaveOrigin;
    uniform float uWaveProgress;
    uniform float uWaveDir;
    uniform float2 uGyroTilt;

    float causticLayer(float2 uv, float t) {
        float2 p = uv * 4.2;
        float v1 = sin(p.x + t * 0.7 + sin(p.y * 1.3 - t * 0.5));
        float v2 = sin(p.y * 1.4 - t * 0.6 + cos(p.x * 1.1 + t * 0.4));
        float c = clamp(1.0 - abs(v1 + v2) * 0.5, 0.0, 1.0);
        return c * c * c;
    }

    half4 main(float2 fragCoord) {
        float2 res = max(uResolution, float2(1.0));
        float2 uv = fragCoord / res;
        float aspect = res.x / res.y;
        float2 scaledUv = float2(uv.x * aspect, uv.y) - uGyroTilt * 0.055;

        // Smooth depth gradient
        float depthFactor = smoothstep(0.0, 1.0, uv.y);
        float3 base = mix(uTopColor, uBottomColor, depthFactor);

        // Background-rising underwater swell & refraction when diving/surfacing
        float2 causticUv = scaledUv;
        float swellGlow = 0.0;
        float swellCrest = 0.0;
        if (uWaveProgress > 0.001) {
            float2 delta = fragCoord - uWaveOrigin;
            float distPx = length(delta);
            float2 radDir = distPx > 0.5 ? (delta / distPx) : float2(0.0, -1.0);
            float maxDiag = max(length(res) * 1.05, 1.0);
            float rNorm = distPx / maxDiag;
            float ang = atan(delta.y, delta.x);
            float organic = sin(ang * 5.0 + uTime * 0.9) * 0.022 + cos(ang * 3.0 - uTime * 0.7) * 0.018;

            if (uWaveDir > 0.0) {
                float swellT = clamp(uWaveProgress / 0.62, 0.0, 1.0);
                float easedSwell = 1.0 - pow(1.0 - swellT, 2.0);
                float frontR = easedSwell * 0.96 + organic;

                // Deep upwelling dome rising straight from the ocean floor under the finger
                float domeEnv = sin(clamp(uWaveProgress / 0.56, 0.0, 1.0) * 3.14159);
                float upwell = exp(-rNorm * rNorm * 14.0) * domeEnv;

                // Broad rolling primary & trailing wave crests swelling up in the background
                float d1 = (rNorm - frontR) / 0.105;
                float crest1 = exp(-d1 * d1) * (1.0 - swellT * 0.45);
                float d2 = (rNorm - (frontR - 0.17)) / 0.135;
                float crest2 = exp(-d2 * d2) * 0.52 * (1.0 - swellT * 0.62);
                float trough = exp(-pow((rNorm - (frontR - 0.085)) / 0.09, 2.0)) * (1.0 - swellT * 0.5);

                swellCrest = crest1 + crest2;
                swellGlow = upwell * 0.46 + crest1 * 0.40 + crest2 * 0.22;
                causticUv += radDir * (crest1 * 0.14 + crest2 * 0.07 + upwell * 0.08);
                base -= uBottomColor * trough * 0.22;
            } else {
                float settleEnv = sin(uWaveProgress * 3.14159);
                float frontR = (1.0 - uWaveProgress) * 0.85 + organic;
                float dBack = (rNorm - frontR) / 0.16;
                swellCrest = exp(-dBack * dBack) * settleEnv * 0.65;
                swellGlow = swellCrest * 0.35;
                causticUv -= radDir * (swellCrest * 0.08);
            }
        }

        // Volumetric sun shafts from top center (subtly follow gyroscope tilt)
        float rayAngle = (uv.x - 0.5 - uGyroTilt.x * 0.12) * 2.2 + (uv.y - uGyroTilt.y * 0.08) * 0.35;
        float rays = sin(rayAngle * 5.0 + uTime * 0.25) * 0.5 + 0.5;
        float rayFade = (1.0 - smoothstep(0.0, 0.85, uv.y)) * 0.12 * uIntensity;
        base += uCausticColor * rays * rayFade;

        // Dual drifting caustic filaments (amplified where the background swell rises)
        float c1 = causticLayer(causticUv, uTime * 0.35);
        float c2 = causticLayer(causticUv * 1.35 + float2(1.7, -0.9), -uTime * 0.28);
        float causticMask = (1.0 - smoothstep(0.1, 0.95, uv.y)) * 0.16 * uIntensity + swellCrest * 0.24;
        base += uCausticColor * ((c1 * 0.6 + c2 * 0.4) * causticMask);

        // Luminous pearl-cyan crest highlight on the rising background water swell
        float3 swellTint = mix(uCausticColor, float3(0.88, 0.99, 1.0), 0.45);
        base += swellTint * swellGlow;

        return half4(half3(clamp(base, 0.0, 1.0)), 1.0);
    }
"""

/**
 * Interactive element refraction & submerged lighting AGSL shader.
 * Distorts and refracts pixels around the touch point as the element sinks underwater
 * and emits an expanding caustic ripple on release.
 */
const val WATER_REFRACTION_AGSL = """
    uniform shader composable;
    uniform float2 uResolution;
    uniform float2 uTouchPoint;
    uniform float uSink;
    uniform float uRipple;
    uniform float uIntensity;
    uniform float3 uTint;

    half4 main(float2 fragCoord) {
        float2 res = max(uResolution, float2(1.0));
        float2 delta = fragCoord - uTouchPoint;
        float dist = length(delta) + 0.001;
        float2 dir = delta / dist;

        // Expanding concentric water wave + localized depression under touch
        float wavePhase = dist * 0.055 - uRipple * 11.5;
        float wave = sin(wavePhase) * exp(-dist * 0.0065);
        float depression = exp(-dist * 0.0085) * uSink;

        float rippleWeight = (1.0 - smoothstep(0.0, 1.0, uRipple)) * step(0.001, uRipple);
        float amp = (uSink * 5.5 + rippleWeight * 6.5) * uIntensity;
        float2 offset = dir * (wave * amp + depression * 3.0 * uIntensity);

        // Subtle optical dispersion across R/G/B channels
        float2 uvBase = clamp(fragCoord + offset, float2(0.0), res - float2(1.0));
        float2 uvRed = clamp(fragCoord + offset * 1.22, float2(0.0), res - float2(1.0));
        float2 uvBlue = clamp(fragCoord + offset * 0.78, float2(0.0), res - float2(1.0));

        half4 base = composable.eval(uvBase);
        half4 rSample = composable.eval(uvRed);
        half4 bSample = composable.eval(uvBlue);
        half3 refracted = half3(rSample.r, base.g, bSample.b);

        // Soft caustic specular highlight + liquid glass tint
        float crest = clamp(wave * 0.5 + 0.5, 0.0, 1.0);
        float highlight = (crest * 0.42 + depression * 0.62) * (uSink * 0.72 + rippleWeight * 0.55) * uIntensity;
        half3 glassSpec = mix(refracted, half3(1.0), half(clamp(highlight * 0.18, 0.0, 0.24) * base.a));
        half3 tinted = mix(glassSpec, half3(uTint), half(clamp(highlight * 0.22, 0.0, 0.30) * base.a));

        return half4(tinted, base.a);
    }
"""

/**
 * GPU-accelerated Liquid Glass surface shader (API 33+):
 * Renders curved-bezel Fresnel rim refraction, chromatic edge iridescence,
 * and dynamic specular reflections that shift with ocean waves and device gyroscope tilt.
 * Outputs premultiplied alpha for Compose ShaderBrush.
 */
const val LIQUID_GLASS_SURFACE_AGSL = """
    uniform float2 uResolution;
    uniform float uCornerRadius;
    uniform float uTime;
    uniform float2 uTilt;
    uniform float3 uAccent;
    uniform float uIsDark;

    float sdRoundBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
    }

    half4 main(float2 fragCoord) {
        float2 res = max(uResolution, float2(2.0));
        float2 halfRes = res * 0.5;
        float2 p = fragCoord - halfRes;
        float r = clamp(uCornerRadius, 2.0, min(halfRes.x, halfRes.y));

        float d = sdRoundBox(p, halfRes - float2(1.0), r);
        float inside = 1.0 - smoothstep(-1.5, 0.5, d);

        // Curved liquid-glass bezel band (~22px inside the edge)
        float bezel = smoothstep(-22.0, -1.0, d) * inside;
        float sharpRim = smoothstep(-4.0, -0.5, d) * inside;

        // Light vector shifts dynamically as the glass sheet rocks on waves & gyro tilt
        float2 uvNorm = p / max(halfRes, float2(1.0));
        float2 lightDir = normalize(float2(-0.65 + uTilt.y * 0.28, -0.75 - uTilt.x * 0.28));
        float fresnelDir = clamp(dot(normalize(uvNorm + float2(0.0001)), lightDir) * 0.5 + 0.5, 0.0, 1.0);
        float backRimDir = clamp(dot(normalize(uvNorm + float2(0.0001)), -lightDir) * 0.5 + 0.5, 0.0, 1.0);

        // Moving internal liquid sheen across the glass face
        float sheenCoord = uvNorm.x * 0.65 + uvNorm.y * 0.75 + uTilt.y * 0.16 - uTilt.x * 0.16;
        float liquidWave = sin(sheenCoord * 3.1 + uTime * 0.55) * 0.5 + 0.5;
        float topGloss = (1.0 - smoothstep(-0.95, 0.15, uvNorm.y)) * inside;

        float3 specColor = float3(1.0, 1.0, 1.0);
        float3 iridColor = mix(uAccent, float3(0.70, 0.97, 1.0), 0.45);

        float baseAlpha = mix(0.04, 0.07, uIsDark) * inside;
        float glossAlpha = topGloss * mix(0.14, 0.10, uIsDark) + liquidWave * 0.045 * inside;
        float bezelAlpha = bezel * (0.10 + 0.24 * fresnelDir) + sharpRim * (0.20 + 0.36 * fresnelDir + 0.14 * backRimDir);

        float3 col = mix(iridColor, specColor, clamp(fresnelDir * 0.7 + topGloss * 0.3, 0.0, 1.0));
        col = mix(col, uAccent, sharpRim * backRimDir * 0.55);

        float outAlpha = clamp(baseAlpha + glossAlpha + bezelAlpha, 0.0, 0.58);
        return half4(half3(col * outAlpha), half(outAlpha));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class UnderwaterRefractionEffectHolder {
    private val shader = RuntimeShader(WATER_REFRACTION_AGSL)

    fun buildRenderEffect(
        width: Float,
        height: Float,
        touchX: Float,
        touchY: Float,
        sink: Float,
        ripple: Float,
        intensity: Float,
        tintColor: Color
    ): ComposeRenderEffect {
        shader.setFloatUniform("uResolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
        shader.setFloatUniform("uTouchPoint", touchX, touchY)
        shader.setFloatUniform("uSink", sink)
        shader.setFloatUniform("uRipple", ripple)
        shader.setFloatUniform("uIntensity", intensity)
        shader.setFloatUniform("uTint", tintColor.red, tintColor.green, tintColor.blue)
        return RenderEffect.createRuntimeShaderEffect(shader, "composable").asComposeRenderEffect()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class LiquidGlassShaderHolder {
    private val shader = RuntimeShader(LIQUID_GLASS_SURFACE_AGSL)
    val brush: ShaderBrush = ShaderBrush(shader)

    private var lastW = -1f
    private var lastH = -1f
    private var lastCorner = -1f
    private var lastAccentArgb = 0
    private var lastDark = -1f

    fun updateBrush(
        width: Float,
        height: Float,
        cornerRadiusPx: Float,
        time: Float,
        tiltX: Float,
        tiltY: Float,
        accentColor: Color,
        isDark: Boolean
    ): ShaderBrush {
        val safeW = width.coerceAtLeast(2f)
        val safeH = height.coerceAtLeast(2f)
        if (safeW != lastW || safeH != lastH) {
            shader.setFloatUniform("uResolution", safeW, safeH)
            lastW = safeW
            lastH = safeH
        }
        if (cornerRadiusPx != lastCorner) {
            shader.setFloatUniform("uCornerRadius", cornerRadiusPx)
            lastCorner = cornerRadiusPx
        }
        val argb = accentColor.toArgb()
        if (argb != lastAccentArgb) {
            shader.setFloatUniform("uAccent", accentColor.red, accentColor.green, accentColor.blue)
            lastAccentArgb = argb
        }
        val darkF = if (isDark) 1f else 0f
        if (darkF != lastDark) {
            shader.setFloatUniform("uIsDark", darkF)
            lastDark = darkF
        }
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uTilt", tiltX, tiltY)
        return brush
    }
}
