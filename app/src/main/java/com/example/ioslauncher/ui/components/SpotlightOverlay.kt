package com.example.ioslauncher.ui.components

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.data.WidgetDataProvider
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.model.ContactHit
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.search.SpotlightAppEntry
import com.example.ioslauncher.search.SpotlightEngine
import com.example.ioslauncher.search.SpotlightResult
import com.example.ioslauncher.search.SystemActionType
import java.net.URLEncoder

private fun findTorchCameraId(cameraManager: CameraManager): String? {
    val ids = runCatching { cameraManager.cameraIdList }.getOrNull() ?: return null
    val backWithFlash = ids.firstOrNull { id ->
        runCatching {
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }.getOrDefault(false)
    }
    if (backWithFlash != null) return backWithFlash
    return ids.firstOrNull { id ->
        runCatching {
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }.getOrDefault(false)
    }
}

private fun openWifiPanel(context: Context) {
    val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Intent(Settings.Panel.ACTION_WIFI).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
    } else {
        Intent(Settings.ACTION_WIFI_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
    }
    val opened = runCatching { context.startActivity(panelIntent) }.isSuccess
    if (!opened) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIFI_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
            )
        }.onFailure {
            Toast.makeText(context, "Unable to open Wi-Fi settings", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun SpotlightOverlay(
    apps: List<AppItem>,
    provider: WidgetDataProvider,
    glassiness: Float,
    badgeStyle: BadgeStyle,
    effectiveIconStyle: IconStyleMode,
    lockedAppIds: Set<String>,
    customIconIds: Set<String> = emptySet(),
    contactsRefreshKey: Int,
    onRequestContactsPermission: () -> Unit,
    onLaunchApp: (AppItem, Rect?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }

    val cameraManager = remember(context) {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    val torchCameraId = remember(cameraManager) {
        cameraManager?.let { findTorchCameraId(it) }
    }
    var isTorchOn by remember { mutableStateOf(false) }

    DisposableEffect(cameraManager, torchCameraId) {
        if (cameraManager != null && torchCameraId != null) {
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchCameraId) isTorchOn = enabled
                }

                override fun onTorchModeUnavailable(cameraId: String) {
                    if (cameraId == torchCameraId) isTorchOn = false
                }
            }
            runCatching { cameraManager.registerTorchCallback(callback, null) }
            onDispose {
                runCatching { cameraManager.unregisterTorchCallback(callback) }
            }
        } else {
            onDispose { }
        }
    }

    fun toggleTorch() {
        val cm = cameraManager
        val camId = torchCameraId
        if (cm == null || camId == null) {
            Toast.makeText(context, "Flashlight unavailable on this device", Toast.LENGTH_SHORT).show()
            return
        }
        val targetState = !isTorchOn
        runCatching {
            cm.setTorchMode(camId, targetState)
            isTorchOn = targetState
        }.onFailure {
            Toast.makeText(context, "Unable to toggle flashlight", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        try { focusRequester.requestFocus() } catch (_: Exception) {}
    }

    val appById = remember(apps) { apps.associateBy { it.id } }
    val searchEntries = remember(apps) {
        apps.map { SpotlightAppEntry(packageName = it.id, label = it.label, isHidden = false) }
    }
    val engineResults = remember(query, searchEntries) {
        SpotlightEngine.search(query, searchEntries, includeHidden = false, maxApps = 24)
    }

    val systemActions = remember(engineResults) {
        engineResults.filterIsInstance<SpotlightResult.SystemAction>()
    }

    val inlineCalcCard: Pair<String, String>? = remember(engineResults) {
        engineResults.firstNotNullOfOrNull { res ->
            when (res) {
                is SpotlightResult.UnitConversion -> res.query to res.formatted
                is SpotlightResult.MathAnswer -> "${res.expression} =" to res.formatted
                else -> null
            }
        }
    }

    val hasContactsPerm = remember(contactsRefreshKey) { provider.hasContactsPermission() }
    val contactHits: List<ContactHit> = remember(query, hasContactsPerm) {
        if (hasContactsPerm) provider.searchContacts(query.trim()) else emptyList()
    }

    val filtered = remember(query, apps, engineResults) {
        if (query.isBlank()) apps.take(12)
        else engineResults
            .filterIsInstance<SpotlightResult.AppMatch>()
            .mapNotNull { appById[it.entry.packageName] }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .clickable(enabled = false) {}
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            "Apps, sqrt(144)+pi, 100 sqm to sqft, wifi, torch...",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.14f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.12f),
                        focusedBorderColor = Color.White.copy(alpha = 0.42f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cancel",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable { onDismiss() }
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                )
            }

            // System Quick Actions (Wi-Fi Panel & Torch Toggle)
            if (systemActions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    systemActions.forEach { action ->
                        val isTorch = action.type == SystemActionType.TORCH
                        val isActive = isTorch && isTorchOn
                        val accentColor = when {
                            isTorch && isActive -> Color(0xFFFFD60A)
                            isTorch -> Color.White.copy(alpha = 0.85f)
                            else -> Color(0xFF0A84FF)
                        }
                        val statusLabel = when {
                            isTorch && isTorchOn -> "ON"
                            isTorch -> "OFF"
                            else -> "Open"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(
                                    shape = RoundedCornerShape(20.dp),
                                    glassiness = (glassiness + 0.14f).coerceIn(0.28f, 0.72f),
                                    baseColor = if (isActive) Color(0xFF332A12) else Color(0xFF1F1C1E),
                                    cornerRadius = 20.dp
                                )
                                .clickable {
                                    when (action.type) {
                                        SystemActionType.WIFI -> openWifiPanel(context)
                                        SystemActionType.TORCH -> toggleTorch()
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = if (isActive) 0.28f else 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (action.type) {
                                        SystemActionType.WIFI -> Icons.Rounded.Wifi
                                        SystemActionType.TORCH -> if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
                                    },
                                    contentDescription = action.title,
                                    tint = accentColor
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(action.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (isTorch) {
                                        if (isTorchOn) "Tap to turn off flashlight" else "Tap to turn on flashlight"
                                    } else action.subtitle,
                                    color = Color.White.copy(alpha = 0.70f),
                                    fontSize = 12.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = statusLabel,
                                    color = accentColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Inline Scientific Math & Extended Unit Conversion Card (powered by SpotlightEngine)
            if (inlineCalcCard != null) {
                val (labelText, valueText) = inlineCalcCard
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(20.dp),
                            glassiness = (glassiness + 0.14f).coerceIn(0.28f, 0.72f),
                            baseColor = Color(0xFF1F1C1E),
                            cornerRadius = 20.dp
                        )
                        .clickable {
                            clipboard.setText(AnnotatedString(valueText))
                            Toast.makeText(context, "Copied $valueText", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFF9F0A).copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Calculate, contentDescription = null, tint = Color(0xFFFFD60A))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(labelText, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                        Text(
                            valueText,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("Tap to copy", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                }
            }

            // Contacts matches or permission prompt
            if (query.trim().length >= 2) {
                if (contactHits.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(20.dp),
                                glassiness = (glassiness + 0.12f).coerceIn(0.24f, 0.72f),
                                baseColor = Color(0xFF1F1C1E),
                                cornerRadius = 20.dp
                            )
                            .padding(vertical = 4.dp)
                    ) {
                        contactHits.forEach { hit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0A84FF).copy(alpha = 0.28f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hit.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(hit.number, color = Color.White.copy(alpha = 0.65f), fontSize = 11.5.sp)
                                }
                                IconButton(
                                    onClick = {
                                        val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${hit.number}")).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        }
                                        context.startActivity(i)
                                    },
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF30D158).copy(alpha = 0.26f))
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Call", tint = Color(0xFF30D158), modifier = Modifier.size(17.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = {
                                        val digits = hit.number.filter { it.isDigit() }
                                        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        }
                                        try { context.startActivity(i) } catch (_: Exception) {}
                                    },
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF25D366).copy(alpha = 0.24f))
                                ) {
                                    Icon(Icons.Rounded.Message, contentDescription = "WhatsApp", tint = Color(0xFF30D158), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                } else if (!hasContactsPerm) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(RoundedCornerShape(16.dp), 0.22f, Color(0xFF1F1C1E), cornerRadius = 16.dp)
                            .clickable { onRequestContactsPermission() }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFF0A84FF), modifier = Modifier.size(18.dp))
                        Text("Allow Contacts to call & WhatsApp from Spotlight", color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (query.isBlank()) "Suggestions" else "Apps (${filtered.size})",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { app ->
                    AppIconView(
                        app = app,
                        showLabel = true,
                        badgeStyle = badgeStyle,
                        effectiveIconStyle = effectiveIconStyle,
                        isCustomIcon = app.id in customIconIds,
                        isLocked = app.id in lockedAppIds,
                        onTap = { rect -> onLaunchApp(app, rect) }
                    )
                }
            }

            // Web Search fallback row (escaped inner quotes fixed)
            if (query.trim().isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .liquidGlass(RoundedCornerShape(18.dp), 0.28f, Color(0xFF1F1C1E), cornerRadius = 18.dp)
                        .clickable {
                            val enc = URLEncoder.encode(query.trim(), "UTF-8")
                            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$enc")).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            try { context.startActivity(i) } catch (_: Exception) {}
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = Color(0xFF0A84FF), modifier = Modifier.size(20.dp))
                    Text(
                        text = "Search web for \"${query.trim()}\"",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
