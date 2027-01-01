package com.example.ioslauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.model.LauncherSettings
import com.example.ioslauncher.model.WallpaperMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: LauncherSettings,
    notifAccessEnabled: Boolean,
    calendarGranted: Boolean,
    contactsGranted: Boolean,
    locationGranted: Boolean,
    hiddenCount: Int,
    lockedCount: Int,
    onSettingsChange: (LauncherSettings) -> Unit,
    onPickWallpaperPhoto: () -> Unit,
    onSampleWallpaperHue: () -> Unit,
    onOpenGlassStudio: () -> Unit = {},
    onOpenNotificationAccess: () -> Unit,
    onRequestCalendar: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestLocation: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onResetLayout: () -> Unit,
    onClearCustomIcons: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "iOS Launcher v6 Settings",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            // --- WALLPAPER ---
            SectionLabel("Wallpaper")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WallpaperMode.entries.forEach { mode ->
                    val selected = settings.wallpaperMode == mode
                    ChipOption(
                        label = mode.label,
                        selected = selected,
                        modifier = Modifier.weight(1f)
                    ) {
                        onSettingsChange(settings.copy(wallpaperMode = mode))
                        if (mode == WallpaperMode.CUSTOM_PHOTO) onPickWallpaperPhoto()
                    }
                }
            }
            if (settings.wallpaperMode == WallpaperMode.CUSTOM_PHOTO) {
                TextButton(onClick = onPickWallpaperPhoto) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Choose Wallpaper Photo", color = Color(0xFF0A84FF))
                }
            }
            SliderRow(
                title = "Home Dim",
                valueLabel = "${(settings.wallpaperDim * 100).toInt()}%",
                value = settings.wallpaperDim,
                range = 0f..0.7f,
                accent = Color(0xFF8E8E93)
            ) { onSettingsChange(settings.copy(wallpaperDim = it)) }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            // --- LIQUID GLASS 2.0 ---
            SectionLabel("Liquid Glass 2.0")
            ActionRow(
                title = "Open Liquid Glass 2.0 Studio",
                subtitle = "Live 3-icon preview, presets, tone, 120Hz AGSL shader & glint",
                icon = Icons.Rounded.AutoAwesome,
                accent = Color(0xFF93C5FD),
                onClick = {
                    onDismiss()
                    onOpenGlassStudio()
                }
            )
            SliderRow(
                title = "Ultraclear → Tinted Glass",
                valueLabel = "${(settings.glassiness * 100).toInt()}%",
                value = settings.glassiness,
                range = 0.08f..0.78f,
                accent = Color(0xFF0A84FF)
            ) { onSettingsChange(settings.copy(glassiness = it)) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gyroscope Glint & Parallax", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Shifts glass rim highlights & wallpaper as you tilt", color = Color.White.copy(alpha = 0.58f), fontSize = 11.5.sp)
                }
                Switch(
                    checked = settings.parallaxEnabled,
                    onCheckedChange = { onSettingsChange(settings.copy(parallaxEnabled = it)) }
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            // --- ICON STYLE ---
            SectionLabel("App Icons")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconStyleMode.entries.forEach { mode ->
                    ChipOption(
                        label = mode.label,
                        selected = settings.iconStyleMode == mode,
                        modifier = Modifier.weight(1f)
                    ) {
                        onSettingsChange(settings.copy(iconStyleMode = mode))
                    }
                }
            }

            if (settings.iconStyleMode == IconStyleMode.TINTED) {
                val previewTint = Color.hsv(settings.tintHue, settings.tintSaturation, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(previewTint)
                                .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        )
                        Text("Tint Color", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                    TextButton(onClick = onSampleWallpaperHue) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sample Wallpaper", color = Color(0xFF0A84FF), fontSize = 12.5.sp)
                    }
                }
                SliderRow(
                    title = "Tint Hue",
                    valueLabel = "${settings.tintHue.toInt()}°",
                    value = settings.tintHue,
                    range = 0f..360f,
                    accent = previewTint
                ) { onSettingsChange(settings.copy(tintHue = it)) }
                SliderRow(
                    title = "Tint Intensity",
                    valueLabel = "${(settings.tintSaturation * 100).toInt()}%",
                    value = settings.tintSaturation,
                    range = 0.15f..1f,
                    accent = previewTint
                ) { onSettingsChange(settings.copy(tintSaturation = it)) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("iPhone-Style Icons", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Built-in iOS icons & auto-squircle for all other apps", color = Color.White.copy(alpha = 0.58f), fontSize = 11.5.sp)
                }
                Switch(
                    checked = settings.useIosStyleIcons,
                    onCheckedChange = { onSettingsChange(settings.copy(useIosStyleIcons = it)) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Large Icons (Hide Labels)", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Larger squircles with cleaner label-free spacing", color = Color.White.copy(alpha = 0.58f), fontSize = 11.5.sp)
                }
                Switch(
                    checked = settings.largeIcons,
                    onCheckedChange = { onSettingsChange(settings.copy(largeIcons = it)) }
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            // --- BADGES ---
            SectionLabel("Notification Badges")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BadgeStyle.entries.forEach { style ->
                    ChipOption(
                        label = style.label,
                        selected = settings.badgeStyle == style,
                        modifier = Modifier.weight(1f)
                    ) { onSettingsChange(settings.copy(badgeStyle = style)) }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            // --- PERMISSIONS ---
            SectionLabel("Live Integrations & Permissions")
            ActionRow(
                title = if (notifAccessEnabled) "Badges & Now Playing Active" else "Enable Badges & Now Playing",
                subtitle = if (notifAccessEnabled) "Notification listener connected" else "Required for red dots & Live Media card",
                icon = Icons.Rounded.Notifications,
                accent = if (notifAccessEnabled) Color(0xFF30D158) else Color(0xFFFF9F0A),
                onClick = onOpenNotificationAccess
            )
            ActionRow(
                title = if (calendarGranted) "Calendar Connected" else "Allow Calendar Access",
                subtitle = "Today's events inside Smart Stack Slot 2",
                icon = Icons.Rounded.CalendarToday,
                accent = if (calendarGranted) Color(0xFF30D158) else Color(0xFF0A84FF),
                onClick = onRequestCalendar
            )
            ActionRow(
                title = if (locationGranted) "Weather Location Allowed" else "Allow Coarse Location",
                subtitle = if (settings.useGpsWeather) "Using live city coordinates" else "Currently fixed to Kolkata (toggle in Weather)",
                icon = Icons.Rounded.LocationOn,
                accent = if (locationGranted) Color(0xFF30D158) else Color(0xFF0A84FF),
                onClick = onRequestLocation
            )
            ActionRow(
                title = if (contactsGranted) "Spotlight Contacts Connected" else "Allow Contacts in Spotlight",
                subtitle = "Quick Call & WhatsApp shortcuts in search",
                icon = Icons.Rounded.Contacts,
                accent = if (contactsGranted) Color(0xFF30D158) else Color(0xFF0A84FF),
                onClick = onRequestContacts
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            // --- SECURITY & BACKUP ---
            SectionLabel("Vault & Backup")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFBF5AF2), modifier = Modifier.size(18.dp))
                Text(
                    "$hiddenCount hidden · $lockedCount locked  (manage via App Library → Hidden)",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.5.sp
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0A84FF).copy(alpha = 0.22f))
                        .clickable { onExportBackup() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Text("Export JSON", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF30D158).copy(alpha = 0.22f))
                        .clickable { onImportBackup() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Text("Restore JSON", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onClearCustomIcons) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Custom Icons", color = Color(0xFFFF9F0A), fontSize = 13.sp)
                }
                TextButton(onClick = onResetLayout) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = Color(0xFFFF453A), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Layout", color = Color(0xFFFF453A), fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = Color.White.copy(alpha = 0.56f),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp
    )
}

@Composable
private fun ChipOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.10f))
            .clickable { onClick() }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accent
            )
        )
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 11.5.sp)
        }
    }
}
