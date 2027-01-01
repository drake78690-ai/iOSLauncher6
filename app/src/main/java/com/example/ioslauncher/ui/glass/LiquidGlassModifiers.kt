package com.example.ioslauncher.ui.glass

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * AGSL shader (API 33+) computing a rounded-rect SDF Fresnel edge, dual-lobe
 * gyroscope specular glint, and subtle inner chromatic sheen without blurring child content.
 */
internal const val LIQUID_GLASS_SPECULAR_AGSL = """
uniform float2 uSize;
uniform float2 uTilt;
uniform float uCornerRadius;
uniform float uIntensity;
uniform float uGlintStrength;
layout(color) uniform half4 uBaseTint;
layout(color) uniform half4 uHighlightColor;

float roundedBoxSdf(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + float2(radius, radius);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

half4 main(float2 fragCoord) {
    float2 halfSize = uSize * 0.5;
    float2 p = fragCoord - halfSize;
    float r = clamp(uCornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float dist = roundedBoxSdf(p, halfSize, r);

    if (dist > 1.0) {
        return half4(0.0);
    }

    // Smooth SDF anti-aliased edge
    float edgeMask = clamp(1.0 - smoothstep(-1.0, 0.6, dist), 0.0, 1.0);
    float innerDist = max(-dist, 0.0);
    float rimWidth = clamp(min(uSize.x, uSize.y) * 0.065, 2.0, 9.0);
    float rimFactor = clamp(1.0 - innerDist / rimWidth, 0.0, 1.0);
    rimFactor = rimFactor * rimFactor;

    // Approximate outward normal along bevel
    float eps = 1.5;
    float dx = roundedBoxSdf(p + float2(eps, 0.0), halfSize, r) - roundedBoxSdf(p - float2(eps, 0.0), halfSize, r);
    float dy = roundedBoxSdf(p + float2(0.0, eps), halfSize, r) - roundedBoxSdf(p - float2(0.0, eps), halfSize, r);
    float2 normal = normalize(float2(dx, dy) + float2(0.0001, 0.0001));

    // Gyroscope-driven virtual light direction
    float2 lightDir = normalize(float2(-0.55 + uTilt.x * 0.85, -0.75 + uTilt.y * 0.85));
    float primarySpec = pow(max(dot(normal, lightDir), 0.0), 3.0);
    float oppositeBounce = pow(max(dot(normal, -lightDir), 0.0), 4.0) * 0.55;

    // Subtle moving diagonal glass sheen (edge0 < edge1 for strict Vulkan/Adreno GLSL compliance)
    float2 uv = fragCoord / max(uSize, float2(1.0, 1.0));
    float sheenCoord = dot(uv - 0.5, lightDir);
    float sheenBand = 1.0 - smoothstep(-0.15, 0.45, abs(sheenCoord + 0.12));

    // Edge tint dispersion (cool rim on primary side, warm-white on opposite)
    float specAlpha = (rimFactor * (primarySpec * 0.88 + oppositeBounce * 0.52 + 0.18) + sheenBand * 0.08) * uGlintStrength;
    half3 baseRgb = uBaseTint.rgb;
    float baseAlpha = uBaseTint.a * uIntensity;

    half3 combinedRgb = mix(baseRgb, uHighlightColor.rgb, clamp(specAlpha * 0.9, 0.0, 1.0));
    float finalAlpha = clamp(baseAlpha + specAlpha * 0.65, 0.0, 0.96) * edgeMask;

    // Premultiplied alpha output required by AGSL RuntimeShader
    return half4(combinedRgb * finalAlpha, finalAlpha);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class GlassShaderHolder {
    val shader = RuntimeShader(LIQUID_GLASS_SPECULAR_AGSL)
    val brush = ShaderBrush(shader)
}

/**
 * Draws a crisp Liquid Glass 2.0 surface BEHIND the composable's content (icons/text stay sharp).
 * On API 33+, runs the AGSL Fresnel + gyroscope glint shader; on older APIs, falls back gracefully
 * to a multi-stop translucent gradient & specular stroke.
 */
@Composable
fun Modifier.liquidGlassSurface(
    config: LiquidGlassConfig,
    tiltOffset: Offset,
    isSystemDark: Boolean,
    cornerRadius: Dp = 26.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    customAccent: Color? = null,
    surfaceAlphaScale: Float = 1.0f
): Modifier {
    val isDark = config.resolveDarkTone(isSystemDark)
    val shaderHolder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && config.highRefresh120HzMode) {
        remember { GlassShaderHolder() }
    } else null

    val baseTint = when (config.iconStyleMode) {
        IconStyleMode.TINTED -> {
            val accent = customAccent ?: config.tintColor
            val mixBase = if (isDark) Color(0xFF0E1420) else Color(0xFFF3F7FF)
            lerpColor(mixBase, accent, 0.28f * config.tintStrength)
                .copy(alpha = (if (isDark) 0.56f else 0.44f) * surfaceAlphaScale)
        }
        IconStyleMode.CLEAR -> {
            if (isDark) Color(0xFF10151F).copy(alpha = 0.46f * surfaceAlphaScale)
            else Color(0xFFFFFFFF).copy(alpha = 0.30f * surfaceAlphaScale)
        }
        IconStyleMode.DARK -> Color(0xFF12151C).copy(alpha = 0.72f * surfaceAlphaScale)
        IconStyleMode.DEFAULT -> {
            if (isDark) Color(0xFF1A202C).copy(alpha = 0.52f * surfaceAlphaScale)
            else Color(0xFFFFFFFF).copy(alpha = 0.46f * surfaceAlphaScale)
        }
    }

    val effectiveTilt = if (config.gyroGlintEnabled) tiltOffset else Offset(-0.35f, -0.55f)
    val highlightColor = if (customAccent != null) {
        lerpColor(Color.White, customAccent, 0.22f)
    } else Color(0xFFF5FAFF)

    return this
        .clip(shape)
        .drawBehind {
            val rPx = min(cornerRadius.toPx(), min(size.width, size.height) * 0.5f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHolder != null) {
                shaderHolder.shader.apply {
                    setFloatUniform("uSize", size.width, size.height)
                    setFloatUniform("uTilt", effectiveTilt.x, effectiveTilt.y)
                    setFloatUniform("uCornerRadius", rPx)
                    setFloatUniform("uIntensity", config.glassIntensity)
                    setFloatUniform(
                        "uGlintStrength",
                        if (config.gyroGlintEnabled) config.glintIntensity else 0.38f
                    )
                    setColorUniform("uBaseTint", baseTint.toPackedArgb())
                    setColorUniform("uHighlightColor", highlightColor.toPackedArgb())
                }
                drawRect(brush = shaderHolder.brush, size = size)
            } else {
                drawRoundRect(
                    color = baseTint.copy(alpha = (baseTint.alpha * config.glassIntensity).coerceIn(0f, 0.92f)),
                    cornerRadius = CornerRadius(rPx, rPx),
                    size = size
                )
                val gx = (0.5f + effectiveTilt.x * 0.5f) * size.width
                val gy = (0.5f + effectiveTilt.y * 0.5f) * size.height
                val sheenBrush = Brush.radialGradient(
                    colors = listOf(
                        highlightColor.copy(alpha = 0.26f * config.glintIntensity),
                        Color.Transparent
                    ),
                    center = Offset(gx, gy),
                    radius = min(size.width, size.height) * 0.95f
                )
                drawRoundRect(
                    brush = sheenBrush,
                    cornerRadius = CornerRadius(rPx, rPx),
                    size = size
                )
                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        highlightColor.copy(alpha = 0.58f * config.glintIntensity),
                        highlightColor.copy(alpha = 0.08f),
                        highlightColor.copy(alpha = 0.32f * config.glintIntensity)
                    ),
                    start = Offset(gx * 0.3f, 0f),
                    end = Offset(size.width - gx * 0.2f, size.height)
                )
                drawRoundRect(
                    brush = rimBrush,
                    cornerRadius = CornerRadius(rPx, rPx),
                    size = size,
                    style = Stroke(width = 1.25.dp.toPx())
                )
            }
        }
}

/**
 * Applies real-time backdrop blur ONLY to a dedicated wallpaper/backdrop layer behind the Dock,
 * Spotlight overlay, or Folders. Never apply directly to icon containers (Modifier.blur blurs content itself).
 */
fun Modifier.backdropBlurLayer(radiusDp: Dp): Modifier = this.graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radiusDp > 0.dp) {
        val px = radiusDp.toPx()
        renderEffect = AndroidRenderEffect
            .createBlurEffect(px, px, Shader.TileMode.MIRROR)
            .asComposeRenderEffect()
    }
}

/**
 * Computes a ColorFilter matching iOS 26/27 Home Screen icon looks:
 * DEFAULT (original colors), DARK (lower brightness/rich contrast),
 * CLEAR (monochrome glass light/dark), TINTED (luminance-mapped single accent hue).
 */
@Composable
fun rememberLiquidGlassIconFilter(
    config: LiquidGlassConfig,
    isSystemDark: Boolean
): ColorFilter? {
    val isDark = config.resolveDarkTone(isSystemDark)
    return remember(config.iconStyleMode, isDark, config.tintColorArgb, config.tintStrength) {
        when (config.iconStyleMode) {
            IconStyleMode.DEFAULT -> null
            IconStyleMode.DARK -> {
                val m = ColorMatrix().apply {
                    setToScale(0.76f, 0.76f, 0.80f, 1.0f)
                }
                ColorFilter.colorMatrix(m)
            }
            IconStyleMode.CLEAR -> {
                val matrix = ColorMatrix().apply {
                    setToSaturation(0f)
                }
                val vals = matrix.values
                if (isDark) {
                    vals[0] *= 0.88f; vals[1] *= 0.88f; vals[2] *= 0.88f; vals[4] = 28f
                    vals[5] *= 0.90f; vals[6] *= 0.90f; vals[7] *= 0.90f; vals[9] = 30f
                    vals[10] *= 0.96f; vals[11] *= 0.96f; vals[12] *= 0.96f; vals[14] = 38f
                    vals[18] = 0.86f
                } else {
                    vals[0] *= 0.65f; vals[1] *= 0.65f; vals[2] *= 0.65f; vals[4] = 20f
                    vals[5] *= 0.67f; vals[6] *= 0.67f; vals[7] *= 0.67f; vals[9] = 22f
                    vals[10] *= 0.72f; vals[11] *= 0.72f; vals[12] *= 0.72f; vals[14] = 26f
                    vals[18] = 0.88f
                }
                ColorFilter.colorMatrix(ColorMatrix(vals))
            }
            IconStyleMode.TINTED -> {
                val c = config.tintColor
                val s = config.tintStrength.coerceIn(0.2f, 1.0f)
                val lumR = 0.299f
                val lumG = 0.587f
                val lumB = 0.114f
                val boost = if (isDark) 1.08f else 0.88f
                val tr = c.red * boost
                val tg = c.green * boost
                val tb = c.blue * boost
                val vals = floatArrayOf(
                    lumR * tr * s + (1f - s), lumG * tr * s, lumB * tr * s, 0f, if (isDark) 8f else -4f,
                    lumR * tg * s, lumG * tg * s + (1f - s), lumB * tg * s, 0f, if (isDark) 8f else -4f,
                    lumR * tb * s, lumG * tb * s, lumB * tb * s + (1f - s), 0f, if (isDark) 10f else -4f,
                    0f, 0f, 0f, 0.94f, 0f
                )
                ColorFilter.colorMatrix(ColorMatrix(vals))
            }
        }
    }
}

/**
 * Adds a subtle inner highlight ring directly around squircle app icons in Clear / Tinted / Dark modes.
 */
fun Modifier.liquidGlassIconRim(
    config: LiquidGlassConfig,
    tiltOffset: Offset,
    cornerRadius: Dp = 14.dp
): Modifier = this.drawWithContent {
    drawContent()
    if (config.iconStyleMode != IconStyleMode.DEFAULT) {
        val rPx = cornerRadius.toPx()
        val gx = if (config.gyroGlintEnabled) tiltOffset.x else -0.35f
        val gy = if (config.gyroGlintEnabled) tiltOffset.y else -0.55f
        val rimBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.55f * config.glintIntensity),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.25f * config.glintIntensity)
            ),
            start = Offset((0.5f + gx * 0.5f) * size.width, (0.5f + gy * 0.5f) * size.height),
            end = Offset((0.5f - gx * 0.5f) * size.width, (0.5f - gy * 0.5f) * size.height)
        )
        drawRoundRect(
            brush = rimBrush,
            cornerRadius = CornerRadius(rPx, rPx),
            size = size,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

internal fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}

internal fun Color.toPackedArgb(): Int {
    val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
