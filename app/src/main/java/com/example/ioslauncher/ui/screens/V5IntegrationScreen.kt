package com.example.ioslauncher.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.data.BackupResult
import com.example.ioslauncher.data.LauncherBackupManager
import com.example.ioslauncher.data.LauncherBackupSnapshot
import com.example.ioslauncher.data.LauncherRuntimeRefreshEffect
import com.example.ioslauncher.data.V4StabilityFixes
import com.example.ioslauncher.media.NowPlayingRepository
import com.example.ioslauncher.search.SpotlightAppEntry
import com.example.ioslauncher.search.SpotlightEngine
import com.example.ioslauncher.search.SpotlightResult
import com.example.ioslauncher.security.AppLockManager
import com.example.ioslauncher.security.BiometricVaultGate
import com.example.ioslauncher.ui.glass.LiquidGlassCustomizeSheet
import com.example.ioslauncher.ui.glass.LiquidGlassPreferences
import com.example.ioslauncher.ui.glass.liquidGlassSurface
import com.example.ioslauncher.ui.glass.rememberGyroTiltOffset
import com.example.ioslauncher.ui.widgets.NowPlayingSmartStack

/**
 * Reference integration hub wiring every v5 "Liquid Glass Edition" module together.
 * Hook these composables into your existing HomeScreen/Dock/Settings routes as needed.
 */
@Composable
fun V5IntegrationScreen(
    sampleApps: List<SpotlightAppEntry>,
    pages: List<List<String>>,
    dockPackages: List<String>,
    onApplyRestoredBackup: (LauncherBackupSnapshot) -> Unit
) {
    val context = LocalContext.current
    val isSystemDark = isSystemInDarkTheme()
    val glassPrefs = remember { LiquidGlassPreferences(context) }
    val appLockManager = remember { AppLockManager(context) }

    var glassConfig by remember { mutableStateOf(glassPrefs.load()) }
    val tiltOffset by rememberGyroTiltOffset(enabled = glassConfig.gyroGlintEnabled)

    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showVaultGate by remember { mutableStateOf(false) }
    var spotlightQuery by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var hasCalendarPerm by remember { mutableStateOf(V4StabilityFixes.hasCalendarPermission(context)) }

    LauncherRuntimeRefreshEffect(context) {
        hasCalendarPerm = V4StabilityFixes.hasCalendarPermission(context)
        NowPlayingRepository.refreshAccessFlag(context)
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCalendarPerm = granted
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val snapshot = LauncherBackupSnapshot(
                pages = pages,
                dockPackages = dockPackages,
                folders = emptyList(),
                lockedPackages = appLockManager.getLockedPackages(),
                hiddenPackages = appLockManager.getHiddenPackages(),
                liquidGlassConfig = glassConfig
            )
            val result = LauncherBackupManager.exportToUri(context, uri, snapshot)
            statusBanner = when (result) {
                is BackupResult.Success -> result.message
                is BackupResult.Failure -> "Export error: ${result.reason}"
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            LauncherBackupManager.importFromUri(context, uri)
                .onSuccess { snapshot ->
                    glassConfig = snapshot.liquidGlassConfig
                    glassPrefs.save(snapshot.liquidGlassConfig)
                    appLockManager.setLockedPackages(snapshot.lockedPackages)
                    appLockManager.setHiddenPackages(snapshot.hiddenPackages)
                    onApplyRestoredBackup(snapshot)
                    statusBanner = "Restored v${snapshot.schemaVersion} backup"
                }
                .onFailure { err ->
                    statusBanner = "Restore error: ${err.message}"
                }
        }
    }

    val spotlightResults = remember(spotlightQuery, sampleApps) {
        SpotlightEngine.search(spotlightQuery, sampleApps)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1120), Color(0xFF162238), Color(0xFF0B0F1A))
                )
            )
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            NowPlayingSmartStack(
                config = glassConfig,
                tiltOffset = tiltOffset,
                nextCalendarEvent = if (hasCalendarPerm) "Calendar synced & ready" else null,
                hasCalendarPermission = hasCalendarPerm,
                onRequestCalendarPermission = {
                    calendarPermissionLauncher.launch(android.Manifest.permission.READ_CALENDAR)
                }
            )

            OutlinedTextField(
                value = spotlightQuery,
                onValueChange = { spotlightQuery = it },
                placeholder = { Text("Spotlight: apps, 18% of 250, 5 km to mi...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (spotlightResults.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(glassConfig, tiltOffset, isSystemDark, cornerRadius = 22.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    spotlightResults.take(5).forEach { item ->
                        val text = when (item) {
                            is SpotlightResult.MathAnswer -> "= ${item.formatted}"
                            is SpotlightResult.UnitConversion -> item.formatted
                            is SpotlightResult.AppMatch -> item.entry.label
                            is SpotlightResult.SystemAction -> "${item.title} · ${item.subtitle}"
                            is SpotlightResult.WebFallback -> "Search web for \"${item.query}\""
                        }
                        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(onClick = { showCustomizeSheet = true }, modifier = Modifier.weight(1f)) {
                    Text("Customize Glass")
                }
                Button(onClick = { showVaultGate = true }, modifier = Modifier.weight(1f)) {
                    Text("Hidden Vault")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { exportBackupLauncher.launch("ioslauncher-v6-backup.json") },
                    modifier = Modifier.weight(1f)
                ) { Text("Backup JSON") }
                Button(
                    onClick = { importBackupLauncher.launch(arrayOf("application/json")) },
                    modifier = Modifier.weight(1f)
                ) { Text("Restore JSON") }
            }

            statusBanner?.let {
                Text(it, color = Color(0xFF93C5FD), fontSize = 12.sp)
            }
        }

        if (showVaultGate) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { showVaultGate = false }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                BiometricVaultGate(
                    onUnlocked = {
                        appLockManager.markUnlocked()
                        showVaultGate = false
                        statusBanner = "Hidden Vault unlocked"
                    },
                    onErrorMessage = { statusBanner = it }
                )
            }
        }

        if (showCustomizeSheet) {
            LiquidGlassCustomizeSheet(
                config = glassConfig,
                tiltOffset = tiltOffset,
                onConfigChange = { updated ->
                    glassConfig = updated
                    glassPrefs.save(updated)
                },
                onDismiss = { showCustomizeSheet = false }
            )
        }
    }
}
