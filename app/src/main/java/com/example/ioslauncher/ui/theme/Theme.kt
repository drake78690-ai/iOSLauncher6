package com.example.ioslauncher.ui.theme

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.ioslauncher.ui.glass.LiquidGlassConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

object SplitPlasterColors {
    val CrimsonLeft = Color(0xFFB61E24)
    val CrimsonDeep = Color(0xFF9E181E)
    val OffWhiteRight = Color(0xFFEAE4DA)
    val OffWhiteWarm = Color(0xFFDFD8CC)

    val GlassDarkBase = Color(0xFF1A1618)
    val TextPrimary = Color.White
    val TextSecondary = Color(0xB8FFFFFF)
    val BadgeRed = Color(0xFFFF3B30)
}

/**
 * True iOS continuous-curvature superellipse squircle (|x|^n + |y|^n = 1).
 */
fun iosSquircleShape(exponent: Float = 4.6f): Shape = GenericShape { size, _ ->
    val rx = size.width * 0.5f
    val ry = size.height * 0.5f
    val cx = rx
    val cy = ry
    val p = 2f / exponent
    val steps = 96
    for (i in 0..steps) {
        val theta = (2.0 * PI * i) / steps
        val c = cos(theta).toFloat()
        val s = sin(theta).toFloat()
        val x = cx + rx * sign(c) * abs(c).pow(p)
        val y = cy + ry * sign(s) * abs(s).pow(p)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

val AppSquircleShape: Shape = iosSquircleShape(4.6f)
val AppLargeSquircleShape: Shape = iosSquircleShape(4.5f)
val WidgetCardShape: Shape = RoundedCornerShape(24.dp)
val DockBarShape: Shape = RoundedCornerShape(34.dp)
val SearchPillShape: Shape = RoundedCornerShape(22.dp)

val LocalTiltOffset = compositionLocalOf { Offset(-0.35f, -0.55f) }
val LocalLiquidGlassConfig = compositionLocalOf { LiquidGlassConfig() }
