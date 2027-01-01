package com.example.ioslauncher.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiquidGlassCustomizeSheet(
    config: LiquidGlassConfig,
    tiltOffset: Offset,
    onConfigChange: (LiquidGlassConfig) -> Unit,
    onSampleWallpaperHue: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val isSystemDark = isSystemInDarkTheme()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E121B).copy(alpha = 0.94f),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Liquid Glass 2.0", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Icons, specular rim & transparency",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(false to "Small", true to "Large").forEach { (large, label) ->
                        val selected = config.largeIconsEnabled == large
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onConfigChange(config.copy(largeIconsEnabled = large))
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // Live 3-icon preview strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(config, tiltOffset, isSystemDark, cornerRadius = 24.dp)
                    .padding(vertical = 14.dp, horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tileSize = if (config.largeIconsEnabled) 58.dp else 48.dp
                listOf(
                    Triple(Icons.Rounded.Phone, Color(0xFF22C55E), "Phone"),
                    Triple(Icons.Rounded.PhotoCamera, Color(0xFF60A5FA), "Camera"),
                    Triple(Icons.Rounded.Settings, Color(0xFF94A3B8), "Settings")
                ).forEach { (icon, base, name) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(tileSize)
                                .liquidGlassSurface(
                                    config = config,
                                    tiltOffset = tiltOffset,
                                    isSystemDark = isSystemDark,
                                    cornerRadius = 15.dp,
                                    customAccent = if (config.iconStyleMode == IconStyleMode.DEFAULT) base else null
                                )
                                .liquidGlassIconRim(config, tiltOffset, cornerRadius = 15.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = name,
                                tint = when (config.iconStyleMode) {
                                    IconStyleMode.DEFAULT -> Color.White
                                    IconStyleMode.DARK -> base.copy(alpha = 0.85f)
                                    IconStyleMode.CLEAR -> if (config.resolveDarkTone(isSystemDark)) Color.White.copy(alpha = 0.92f) else Color(0xFF1F2937)
                                    IconStyleMode.TINTED -> config.tintColor
                                },
                                modifier = Modifier.size(if (config.largeIconsEnabled) 30.dp else 25.dp)
                            )
                        }
                        if (!config.largeIconsEnabled) {
                            Spacer(Modifier.height(4.dp))
                            Text(name, fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }
            }

            // Style mode selector: Default / Dark / Clear / Tinted
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconStyleMode.entries.forEach { mode ->
                    val selected = config.iconStyleMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) Color.White.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) Color.White.copy(alpha = 0.48f) else Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfigChange(config.copy(iconStyleMode = mode))
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(mode.label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            if (config.iconStyleMode.supportsTone) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassToneVariant.entries.forEach { tone ->
                        val selected = config.toneVariant == tone
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) Color.White.copy(alpha = 0.18f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onConfigChange(config.copy(toneVariant = tone))
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tone.label, fontSize = 12.sp)
                        }
                    }
                }
            }

            if (config.iconStyleMode == IconStyleMode.TINTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LIQUID_GLASS_TINT_PRESETS.forEach { preset ->
                            val selected = config.tintColorArgb == preset.colorArgb
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.colorArgb))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onConfigChange(config.copy(tintColorArgb = preset.colorArgb))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = preset.name,
                                        tint = Color(0xFF0B1020),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (onSampleWallpaperHue != null) {
                        TextButton(onClick = onSampleWallpaperHue) {
                            Icon(Icons.Rounded.Colorize, contentDescription = "Sample", modifier = Modifier.size(16.dp), tint = Color(0xFF93C5FD))
                            Spacer(Modifier.width(4.dp))
                            Text("Sample", color = Color(0xFF93C5FD), fontSize = 12.sp)
                        }
                    }
                }
            }

            // Glass intensity slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Glass Intensity", fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f))
                    Text("${(config.glassIntensity * 100).toInt()}%", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                }
                Slider(
                    value = config.glassIntensity,
                    onValueChange = { onConfigChange(config.copy(glassIntensity = it)) },
                    valueRange = 0.15f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color(0xFF93C5FD),
                        inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                    )
                )
            }

            // 120Hz AGSL shader toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("120Hz AGSL Shader Glass", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("GPU Fresnel rim refraction on Android 13+", fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f))
                }
                Switch(
                    checked = config.highRefresh120HzMode,
                    onCheckedChange = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfigChange(config.copy(highRefresh120HzMode = it))
                    }
                )
            }

            // Gyroscope glint toggle + intensity
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF93C5FD))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Gyroscope Specular Glint", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Live rim sheen when tilting your device", fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f))
                    }
                }
                Switch(
                    checked = config.gyroGlintEnabled,
                    onCheckedChange = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfigChange(config.copy(gyroGlintEnabled = it))
                    }
                )
            }

            if (config.gyroGlintEnabled) {
                Slider(
                    value = config.glintIntensity,
                    onValueChange = { onConfigChange(config.copy(glintIntensity = it)) },
                    valueRange = 0.2f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White.copy(alpha = 0.85f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    )
                )
            }
        }
    }
}
