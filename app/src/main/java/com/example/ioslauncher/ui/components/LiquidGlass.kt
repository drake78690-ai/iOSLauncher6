package com.example.ioslauncher.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ioslauncher.ui.glass.GlassShaderHolder
import com.example.ioslauncher.ui.glass.lerpColor
import com.example.ioslauncher.ui.glass.toPackedArgb
import com.example.ioslauncher.ui.theme.LocalLiquidGlassConfig
import com.example.ioslauncher.ui.theme.LocalTiltOffset
import kotlin.math.min

/**
 * Liquid Glass 2.0 surface modifier used across Dock, Smart Stacks, Folders,
 * Quick Actions, Spotlight, and App Library.
 * On API 33+ with 120Hz shader mode active, renders the AGSL SDF Fresnel +
 * dual-lobe gyroscope specular glint shader; falls back to crisp GPU gradients otherwise.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    glassiness: Float,
    baseColor: Color = Color(0xFF181619),
    borderWidth: Dp = 1.dp,
    highlightBoost: Float = 1f,
    cornerRadius: Dp = 24.dp
): Modifier {
    val tilt = LocalTiltOffset.current
    val glassConfig = LocalLiquidGlassConfig.current
    val alpha = glassiness.coerceIn(0.06f, 0.85f)
    val effectiveTilt = if (glassConfig.gyroGlintEnabled) tilt else Offset(-0.35f, -0.55f)
    val useShader = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && glassConfig.highRefresh120HzMode
    val shaderHolder = if (useShader) remember { GlassShaderHolder() } else null

    if (useShader && shaderHolder != null) {
        val accentTint = if (glassConfig.iconStyleMode == com.example.ioslauncher.ui.glass.IconStyleMode.TINTED) {
            lerpColor(baseColor, glassConfig.tintColor, 0.24f * glassConfig.tintStrength)
        } else {
            baseColor
        }
        val highlightColor = if (glassConfig.iconStyleMode == com.example.ioslauncher.ui.glass.IconStyleMode.TINTED) {
            lerpColor(Color.White, glassConfig.tintColor, 0.22f)
        } else {
            Color(0xFFF5FAFF)
        }
        val glintStrength = (
            (if (glassConfig.gyroGlintEnabled) glassConfig.glintIntensity else 0.36f) * highlightBoost
        ).coerceIn(0.15f, 1.35f)
        val tintWithBaseAlpha = accentTint.copy(alpha = (alpha * 1.15f).coerceIn(0.12f, 0.92f))

        val baseMod = this
            .clip(shape)
            .drawBehind {
                val rPx = min(cornerRadius.toPx(), min(size.width, size.height) * 0.5f)
                shaderHolder.shader.apply {
                    setFloatUniform("uSize", size.width, size.height)
                    setFloatUniform("uTilt", effectiveTilt.x, effectiveTilt.y)
                    setFloatUniform("uCornerRadius", rPx)
                    setFloatUniform("uIntensity", glassConfig.glassIntensity.coerceIn(0.32f, 1.0f))
                    setFloatUniform("uGlintStrength", glintStrength)
                    setColorUniform("uBaseTint", tintWithBaseAlpha.toPackedArgb())
                    setColorUniform("uHighlightColor", highlightColor.toPackedArgb())
                }
                drawRect(brush = shaderHolder.brush, size = size)
            }

        return if (highlightBoost > 1.25f) {
            baseMod.border(borderWidth, Color.White.copy(alpha = 0.85f), shape)
        } else {
            baseMod
        }
    }

    // Fallback GPU gradient path (API < 33 or 120Hz shader mode turned off)
    val rimAlpha = ((0.55f - alpha * 0.30f).coerceIn(0.20f, 0.62f)) * highlightBoost * glassConfig.glintIntensity
    val oppRimAlpha = (rimAlpha * 0.25f).coerceIn(0.05f, 0.20f)
    val sheenAlpha = ((0.20f - alpha * 0.14f).coerceIn(0.04f, 0.22f)) * highlightBoost

    val gx = effectiveTilt.x * 260f
    val gy = effectiveTilt.y * 260f

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = rimAlpha.coerceIn(0f, 1f)),
            Color.White.copy(alpha = oppRimAlpha.coerceIn(0f, 1f)),
            Color.White.copy(alpha = (rimAlpha * 0.58f).coerceIn(0f, 1f))
        ),
        start = Offset(gx, gy),
        end = Offset(420f + gx, 420f + gy)
    )

    val sheenBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = sheenAlpha.coerceIn(0f, 1f)),
            Color.Transparent,
            Color.White.copy(alpha = (sheenAlpha * 0.32f).coerceIn(0f, 1f))
        ),
        start = Offset(gx * 0.4f, gy * 0.4f),
        end = Offset(280f + gx * 0.4f, 320f + gy * 0.4f)
    )

    return this
        .clip(shape)
        .background(baseColor.copy(alpha = alpha), shape)
        .drawWithContent {
            drawRect(brush = sheenBrush)
            drawContent()
        }
        .border(borderWidth, borderBrush, shape)
}
