package com.example.ioslauncher.ui.screens

import android.Manifest
import android.content.ComponentName
import android.content.pm.ShortcutInfo
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ioslauncher.data.AppRepository
import com.example.ioslauncher.data.BadgeNotificationListener
import com.example.ioslauncher.data.LauncherPrefs
import com.example.ioslauncher.data.LauncherRuntimeRefreshEffect
import com.example.ioslauncher.data.V4StabilityFixes
import com.example.ioslauncher.data.WidgetDataProvider
import com.example.ioslauncher.data.isNotificationAccessEnabled
import com.example.ioslauncher.data.openNotificationAccessSettings
import com.example.ioslauncher.media.NowPlayingRepository
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.model.LauncherItem
import com.example.ioslauncher.model.LauncherSettings
import com.example.ioslauncher.model.WallpaperMode
import com.example.ioslauncher.security.AppLockManager
import com.example.ioslauncher.ui.components.AppIconView
import com.example.ioslauncher.ui.components.AppPickerSheet
import com.example.ioslauncher.ui.components.DockBar
import com.example.ioslauncher.ui.components.FolderIconView
import com.example.ioslauncher.ui.components.FolderMiniGrid
import com.example.ioslauncher.ui.components.FolderModal
import com.example.ioslauncher.ui.components.HomeWidgetsRow
import com.example.ioslauncher.ui.components.QuickActionsMenu
import com.example.ioslauncher.ui.components.SettingsSheet
import com.example.ioslauncher.ui.components.SplitPlasterBackground
import com.example.ioslauncher.ui.components.SpotlightOverlay
import com.example.ioslauncher.ui.components.liquidGlass
import com.example.ioslauncher.ui.glass.GlassToneVariant
import com.example.ioslauncher.ui.glass.LiquidGlassConfig
import com.example.ioslauncher.ui.glass.LiquidGlassCustomizeSheet
import com.example.ioslauncher.ui.glass.colorArgbToHueSat
import com.example.ioslauncher.ui.glass.glassinessToIntensity
import com.example.ioslauncher.ui.glass.hueSatToColorArgb
import com.example.ioslauncher.ui.glass.intensityToGlassiness
import com.example.ioslauncher.ui.glass.rememberGyroTiltOffset
import com.example.ioslauncher.ui.glass.toGlassIconStyle
import com.example.ioslauncher.ui.glass.toModelIconStyle
import com.example.ioslauncher.ui.theme.LocalLiquidGlassConfig
import com.example.ioslauncher.ui.theme.LocalTiltOffset
import com.example.ioslauncher.ui.theme.SearchPillShape
import com.example.ioslauncher.util.authenticateUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val GRID_COLUMNS = 4
private const val DOCK_CONTAINER_KEY = "__DOCK_CONTAINER__"
private const val HOME_GRID_PREFIX = "__HOME_GRID__:"

private enum class DragSource { HOME, DOCK }

private fun pageKey(pageIndex: Int, itemId: String): String = "p$pageIndex:$itemId"
private fun homeGridKey(pageIndex: Int): String = "$HOME_GRID_PREFIX$pageIndex"

@Composable
fun LauncherScreen(
    repository: AppRepository,
    prefs: LauncherPrefs
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val lifecycleOwner = LocalLifecycleOwner.current
    val widgetProvider = remember { WidgetDataProvider(context) }
    val appLockManager = remember { AppLockManager(context, sessionTimeoutMs = 60_000L) }

    var settings by remember { mutableStateOf(prefs.getSettings()) }
    var glassConfig by remember { mutableStateOf(prefs.getLiquidGlassConfig()) }
    var customIconPaths by remember { mutableStateOf(prefs.getCustomIconPaths()) }
    var customWallpaperPath by remember { mutableStateOf(prefs.getCustomWallpaperPath()) }
    var quickNote by remember { mutableStateOf(prefs.getQuickNote()) }
    var hiddenAppIds by remember { mutableStateOf(prefs.getHiddenAppIds()) }
    var lockedAppIds by remember { mutableStateOf(prefs.getLockedAppIds()) }
    val customIconIds = remember(customIconPaths) { customIconPaths.keys }

    LaunchedEffect(lockedAppIds, hiddenAppIds) {
        appLockManager.setLockedPackages(lockedAppIds)
        appLockManager.setHiddenPackages(hiddenAppIds)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                appLockManager.relockNow()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                repository.refreshDynamicClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun applySettings(updated: LauncherSettings) {
        settings = updated
        prefs.setSettings(updated)
        val syncedGlass = glassConfig.copy(
            iconStyleMode = updated.iconStyleMode.toGlassIconStyle(),
            toneVariant = when (updated.iconStyleMode) {
                IconStyleMode.LIGHT -> GlassToneVariant.LIGHT
                IconStyleMode.DARK -> GlassToneVariant.DARK
                IconStyleMode.AUTO -> GlassToneVariant.AUTO
                else -> glassConfig.toneVariant
            },
            glassIntensity = glassinessToIntensity(updated.glassiness),
            tintColorArgb = hueSatToColorArgb(updated.tintHue, updated.tintSaturation),
            tintStrength = updated.tintSaturation.coerceIn(0.15f, 1f),
            largeIconsEnabled = updated.largeIcons,
            gyroGlintEnabled = updated.parallaxEnabled
        )
        glassConfig = syncedGlass
        prefs.setLiquidGlassConfig(syncedGlass)
    }

    fun applyGlassConfig(updated: LiquidGlassConfig) {
        glassConfig = updated
        prefs.setLiquidGlassConfig(updated)
        val (hue, sat) = colorArgbToHueSat(updated.tintColorArgb)
        val syncedSettings = settings.copy(
            iconStyleMode = updated.iconStyleMode.toModelIconStyle(updated.toneVariant),
            tintHue = hue,
            tintSaturation = sat,
            largeIcons = updated.largeIconsEnabled,
            glassiness = intensityToGlassiness(updated.glassIntensity),
            parallaxEnabled = updated.gyroGlintEnabled
        )
        settings = syncedSettings
        prefs.setSettings(syncedSettings)
    }

    val effectiveIconStyle = when (settings.iconStyleMode) {
        IconStyleMode.AUTO -> if (systemDark) IconStyleMode.DARK else IconStyleMode.LIGHT
        else -> settings.iconStyleMode
    }

    LaunchedEffect(Unit) {
        while (true) {
            repository.refreshDynamicClock()
            val waitMs = (60_000L - (System.currentTimeMillis() % 60_000L)) + 250L
            delay(waitMs)
        }
    }

    val appsFlow = remember(effectiveIconStyle, settings.tintHue, settings.tintSaturation, customIconPaths, settings.useIosStyleIcons) {
        repository.observeInstalledApps(
            effectiveStyle = effectiveIconStyle,
            tintHue = settings.tintHue,
            tintSaturation = settings.tintSaturation,
            customIconPaths = customIconPaths,
            useIosStyleIcons = settings.useIosStyleIcons
        )
    }
    val rawApps by appsFlow.collectAsState(initial = emptyList())
    val badgeCounts by BadgeNotificationListener.badgeCounts.collectAsState()

    val allApps = remember(rawApps, badgeCounts) {
        rawApps.map { app -> app.copy(badgeCount = badgeCounts[app.packageName] ?: 0) }
    }
    val appById = remember(allApps) { allApps.associateBy { it.id } }

    val visibleApps = remember(allApps, hiddenAppIds) { allApps.filterNot { it.id in hiddenAppIds } }
    val hiddenApps = remember(allApps, hiddenAppIds) { allApps.filter { it.id in hiddenAppIds } }

    var homePages by remember { mutableStateOf(prefs.getHomePages()) }
    var dockIds by remember { mutableStateOf(prefs.getDockAppIds()) }

    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingSource by remember { mutableStateOf<DragSource?>(null) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var draggingOriginPage by remember { mutableIntStateOf(0) }
    var draggingDockAppId by remember { mutableStateOf<String?>(null) }
    var dragFingerPos by remember { mutableStateOf(Offset.Zero) }
    var hoveredTargetKey by remember { mutableStateOf<String?>(null) }
    var spawnedNewPageThisDrag by remember { mutableStateOf(false) }

    var screenWidthPx by remember { mutableFloatStateOf(0f) }
    var bottomChromeHeightPx by remember { mutableIntStateOf(0) }
    val bottomChromeHeightDp = remember(bottomChromeHeightPx, density) {
        if (bottomChromeHeightPx > 0) with(density) { bottomChromeHeightPx.toDp() } else 164.dp
    }
    val edgeThresholdPx = with(density) { 48.dp.toPx() }
    val ghostHalfOffsetPx = with(density) { 36.dp.toPx() }

    // Seed default layout on first launch or reconcile uninstalled/hidden/duplicate items across all Home pages
    LaunchedEffect(allApps, hiddenAppIds) {
        if (allApps.isNotEmpty() && draggingKey == null) {
            val allEmpty = homePages.all { it.isEmpty() }
            if (!prefs.hasSeededLayout() && allEmpty && dockIds.isEmpty()) {
                val seedApps = visibleApps.ifEmpty { allApps }
                val defaultDock = seedApps.take(4).map { it.id }
                val defaultHome = seedApps.drop(4).take(10).map { LauncherItem.App(it.id) }
                dockIds = defaultDock
                homePages = listOf(defaultHome)
                prefs.setDockAppIds(defaultDock)
                prefs.setHomePages(listOf(defaultHome))
            } else {
                val reconciled = V4StabilityFixes.reconcileCuratedHomePages(
                    installedAppIds = appById.keys,
                    currentHomePages = homePages,
                    currentDockIds = dockIds,
                    hiddenAppIds = hiddenAppIds,
                    trimTrailingEmpty = true
                )
                if (reconciled.homePages != homePages || reconciled.dockIds != dockIds) {
                    homePages = reconciled.homePages
                    dockIds = reconciled.dockIds
                    prefs.setHomePages(reconciled.homePages)
                    prefs.setDockAppIds(reconciled.dockIds)
                }
            }
        }
    }

    val appLibraryPageIndex = homePages.size
    val totalPageCount = homePages.size + 1
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPageCount })

    // Keep bounds map pruned when pages shrink
    LaunchedEffect(homePages.size) {
        val validPrefixSet = (0 until homePages.size).map { "p$it:" }
        val staleKeys = itemBounds.keys.filter { key ->
            when {
                key.startsWith(HOME_GRID_PREFIX) -> {
                    val idx = key.removePrefix(HOME_GRID_PREFIX).toIntOrNull()
                    idx == null || idx >= homePages.size
                }
                key.startsWith("p") && key.contains(":") -> validPrefixSet.none { key.startsWith(it) }
                else -> false
            }
        }
        staleKeys.forEach { itemBounds.remove(it) }
    }

    // Drift-free gyroscope glint (TYPE_GAME_ROTATION_VECTOR with baseline capture)
    val tiltOffset by rememberGyroTiltOffset(
        enabled = settings.parallaxEnabled && glassConfig.gyroGlintEnabled
    )

    var showSpotlight by remember { mutableStateOf(false) }
    var isJiggleMode by remember { mutableStateOf(false) }
    var quickMenuApp by remember { mutableStateOf<AppItem?>(null) }
    var quickMenuShortcuts by remember { mutableStateOf<List<ShortcutInfo>>(emptyList()) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var showHomePicker by remember { mutableStateOf(false) }
    var folderPickerTargetId by remember { mutableStateOf<String?>(null) }
    var appPendingAddToFolder by remember { mutableStateOf<AppItem?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showGlassStudio by remember { mutableStateOf(false) }

    var calendarRefreshKey by remember { mutableIntStateOf(0) }
    var contactsRefreshKey by remember { mutableIntStateOf(0) }

    LauncherRuntimeRefreshEffect(context) {
        calendarRefreshKey++
        contactsRefreshKey++
        NowPlayingRepository.attach(
            context = context,
            listenerComponent = ComponentName(context, BadgeNotificationListener::class.java)
        )
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        calendarRefreshKey++
        Toast.makeText(context, if (granted) "Calendar connected" else "Calendar denied", Toast.LENGTH_SHORT).show()
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        contactsRefreshKey++
        Toast.makeText(context, if (granted) "Contacts connected" else "Contacts denied", Toast.LENGTH_SHORT).show()
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            applySettings(settings.copy(useGpsWeather = true))
            Toast.makeText(context, "Weather using device location", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Location permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    var appIdPendingCustomIcon by remember { mutableStateOf<String?>(null) }
    val customIconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val targetId = appIdPendingCustomIcon
        appIdPendingCustomIcon = null
        if (uri != null && targetId != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) { repository.saveCustomIcon(targetId, uri) }
                if (savedPath != null) {
                    prefs.setCustomIconPath(targetId, savedPath)
                    customIconPaths = prefs.getCustomIconPaths()
                }
            }
        }
    }

    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) { repository.saveCustomWallpaper(uri) }
                if (savedPath != null) {
                    prefs.setCustomWallpaperPath(savedPath)
                    customWallpaperPath = savedPath
                    applySettings(settings.copy(wallpaperMode = WallpaperMode.CUSTOM_PHOTO))
                    Toast.makeText(context, "Wallpaper updated", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun sampleHueFromWallpaper() {
        scope.launch {
            val hue = withContext(Dispatchers.IO) {
                repository.sampleWallpaperHue(
                    if (settings.wallpaperMode == WallpaperMode.CUSTOM_PHOTO) customWallpaperPath else null
                )
            }
            applySettings(settings.copy(tintHue = hue))
            Toast.makeText(context, "Tint hue sampled (${hue.toInt()}°)", Toast.LENGTH_SHORT).show()
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { prefs.exportBackupToUri(uri) }
                Toast.makeText(
                    context,
                    if (ok) "Backup exported successfully" else "Export failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { prefs.importBackupFromUri(uri) }
                if (ok) {
                    val loadedPages = prefs.getHomePages()
                    homePages = loadedPages
                    dockIds = prefs.getDockAppIds()
                    hiddenAppIds = prefs.getHiddenAppIds()
                    lockedAppIds = prefs.getLockedAppIds()
                    settings = prefs.getSettings()
                    glassConfig = prefs.getLiquidGlassConfig()
                    quickNote = prefs.getQuickNote()
                    customIconPaths = prefs.getCustomIconPaths()
                    repository.clearIconCache()
                    if (pagerState.currentPage > loadedPages.size) {
                        pagerState.animateScrollToPage(loadedPages.lastIndex)
                    }
                    Toast.makeText(context, "Backup restored", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Invalid backup file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val jiggleTransition = rememberInfiniteTransition(label = "jiggle")
    val jiggleAngle by jiggleTransition.animateFloat(
        initialValue = -1.9f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 125, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggleAngle"
    )

    fun persistHomePages(next: List<List<LauncherItem>>, trimTrailing: Boolean = true) {
        val wasOnHome = pagerState.currentPage < homePages.size
        val cleaned = if (trimTrailing) {
            V4StabilityFixes.trimTrailingEmptyPages(next)
        } else {
            next.ifEmpty { listOf(emptyList()) }
        }
        homePages = cleaned
        prefs.setHomePages(cleaned)
        if (wasOnHome && pagerState.currentPage >= cleaned.size) {
            scope.launch { pagerState.animateScrollToPage(cleaned.lastIndex) }
        } else if (pagerState.currentPage > cleaned.size) {
            scope.launch { pagerState.animateScrollToPage(cleaned.size) }
        }
    }

    fun persistDock(next: List<String>) {
        dockIds = next.take(4)
        prefs.setDockAppIds(dockIds)
    }

    fun findFolderPage(folderId: String): Pair<Int, Int>? {
        homePages.forEachIndexed { pIdx, items ->
            val iIdx = items.indexOfFirst { it is LauncherItem.Folder && it.id == folderId }
            if (iIdx != -1) return pIdx to iIdx
        }
        return null
    }

    fun addItemWithOverflow(pages: MutableList<MutableList<LauncherItem>>, preferredPage: Int, item: LauncherItem): Boolean {
        val p = preferredPage.coerceIn(0, pages.lastIndex)
        if (pages[p].size < V4StabilityFixes.pageCapacity(p)) {
            pages[p].add(item)
            return true
        }
        val otherIdx = pages.indices.firstOrNull { pages[it].size < V4StabilityFixes.pageCapacity(it) }
        if (otherIdx != null) {
            pages[otherIdx].add(item)
            return true
        }
        if (pages.size < V4StabilityFixes.MAX_HOME_PAGES) {
            pages.add(mutableListOf(item))
            return true
        }
        return false
    }

    fun gatedLaunch(app: AppItem, rect: Rect?) {
        if (app.id in lockedAppIds || app.id in hiddenAppIds) {
            if (appLockManager.isVaultUnlocked()) {
                repository.launchApp(app, view, rect)
            } else {
                authenticateUser(
                    context = context,
                    title = "Unlock ${app.label}",
                    subtitle = "Confirm identity to open",
                    onSuccess = {
                        appLockManager.markUnlocked()
                        repository.launchApp(app, view, rect)
                    },
                    onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                )
            }
        } else {
            repository.launchApp(app, view, rect)
        }
    }

    fun openQuickMenu(app: AppItem) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        quickMenuShortcuts = repository.getAppShortcuts(app)
        quickMenuApp = app
    }

    fun findHoveredKey(finger: Offset, excludeBoundsKey: String?, activePage: Int): String? {
        val pagePrefix = "p$activePage:"
        itemBounds.entries.firstOrNull { (k, rect) ->
            k != excludeBoundsKey &&
                k.startsWith("dock:") &&
                rect.contains(finger)
        }?.let { return it.key }

        itemBounds.entries.firstOrNull { (k, rect) ->
            k != excludeBoundsKey &&
                k.startsWith(pagePrefix) &&
                rect.contains(finger)
        }?.let { return it.key }

        if (itemBounds[DOCK_CONTAINER_KEY]?.contains(finger) == true) return DOCK_CONTAINER_KEY
        val gKey = homeGridKey(activePage)
        if (itemBounds[gKey]?.contains(finger) == true) return gKey
        return null
    }

    val edgeHoverDir by remember(edgeThresholdPx) {
        derivedStateOf {
            when {
                draggingKey == null || screenWidthPx <= 0f -> 0
                dragFingerPos.x < edgeThresholdPx -> -1
                dragFingerPos.x > screenWidthPx - edgeThresholdPx -> 1
                else -> 0
            }
        }
    }

    // Jiggle Mode edge-drag auto-flip & new-page spawning
    LaunchedEffect(draggingKey, edgeHoverDir) {
        if (draggingKey == null || edgeHoverDir == 0) return@LaunchedEffect
        delay(520L)
        while (draggingKey != null && edgeHoverDir != 0) {
            val cur = pagerState.currentPage.coerceIn(0, homePages.lastIndex)
            if (edgeHoverDir == -1) {
                if (cur > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    hoveredTargetKey = null
                    pagerState.animateScrollToPage(cur - 1)
                    val activeKey = draggingKey ?: break
                    hoveredTargetKey = findHoveredKey(
                        dragFingerPos,
                        if (draggingSource == DragSource.HOME) pageKey(draggingOriginPage, activeKey) else activeKey,
                        cur - 1
                    )
                }
            } else if (edgeHoverDir == 1) {
                if (cur < homePages.lastIndex) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    hoveredTargetKey = null
                    pagerState.animateScrollToPage(cur + 1)
                    val activeKey = draggingKey ?: break
                    hoveredTargetKey = findHoveredKey(
                        dragFingerPos,
                        if (draggingSource == DragSource.HOME) pageKey(draggingOriginPage, activeKey) else activeKey,
                        cur + 1
                    )
                } else if (
                    homePages.size < V4StabilityFixes.MAX_HOME_PAGES &&
                    homePages[cur].isNotEmpty() &&
                    !spawnedNewPageThisDrag
                ) {
                    spawnedNewPageThisDrag = true
                    val nextPageIdx = homePages.size
                    homePages = homePages + listOf(emptyList())
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    hoveredTargetKey = null
                    pagerState.animateScrollToPage(nextPageIdx)
                }
            }
            delay(780L)
        }
    }

    // Smoothly slide Dock + Search + Page Dots away when swiping into App Library
    val dockShiftFraction by remember(appLibraryPageIndex) {
        derivedStateOf {
            val pos = pagerState.currentPage + pagerState.currentPageOffsetFraction
            val lastHome = (appLibraryPageIndex - 1).coerceAtLeast(0).toFloat()
            ((pos - lastHome) / 1f).coerceIn(0f, 1f)
        }
    }

    fun completeDragDrop() {
        val src = draggingSource
        val srcKey = draggingKey
        val srcPage = draggingOriginPage
        val dropPage = pagerState.targetPage.coerceIn(0, homePages.lastIndex)
        val dockAppId = draggingDockAppId
        val excludeKey = if (src == DragSource.HOME && srcKey != null) pageKey(srcPage, srcKey) else srcKey
        val tgtKey = hoveredTargetKey ?: findHoveredKey(dragFingerPos, excludeKey, dropPage)

        val nextPages = homePages.map { it.toMutableList() }.toMutableList()

        if (src == DragSource.HOME && srcKey != null && srcPage in nextPages.indices) {
            val fromIdx = nextPages[srcPage].indexOfFirst { it.itemId == srcKey }
            if (fromIdx != -1) {
                val draggedItem = nextPages[srcPage][fromIdx]
                val dropPrefix = "p$dropPage:"
                when {
                    tgtKey != null && tgtKey.startsWith("dock:") && draggedItem is LauncherItem.App -> {
                        val targetDockId = tgtKey.removePrefix("dock:")
                        val dockIdx = dockIds.indexOf(targetDockId)
                        if (dockIdx != -1) {
                            val nextDock = dockIds.toMutableList()
                            nextDock[dockIdx] = draggedItem.appId
                            nextPages[srcPage][fromIdx] = LauncherItem.App(targetDockId)
                            persistDock(nextDock)
                            persistHomePages(nextPages)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                    tgtKey == DOCK_CONTAINER_KEY && draggedItem is LauncherItem.App && dockIds.size < 4 -> {
                        if (draggedItem.appId !in dockIds) {
                            nextPages[srcPage].removeAt(fromIdx)
                            persistDock(dockIds + draggedItem.appId)
                            persistHomePages(nextPages)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                    tgtKey != null && tgtKey.startsWith(dropPrefix) -> {
                        val targetItemId = tgtKey.removePrefix(dropPrefix)
                        val toIdx = nextPages[dropPage].indexOfFirst { it.itemId == targetItemId }
                        if (toIdx != -1 && !(srcPage == dropPage && toIdx == fromIdx)) {
                            val targetItem = nextPages[dropPage][toIdx]
                            if (draggedItem is LauncherItem.App && targetItem is LauncherItem.App) {
                                val merged = LauncherItem.Folder(
                                    id = UUID.randomUUID().toString(),
                                    name = "Folder",
                                    appIds = listOf(targetItem.appId, draggedItem.appId)
                                )
                                nextPages[dropPage][toIdx] = merged
                                nextPages[srcPage].removeAt(fromIdx)
                                persistHomePages(nextPages)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (draggedItem is LauncherItem.App && targetItem is LauncherItem.Folder) {
                                nextPages[dropPage][toIdx] = targetItem.copy(
                                    appIds = (targetItem.appIds + draggedItem.appId).distinct()
                                )
                                nextPages[srcPage].removeAt(fromIdx)
                                persistHomePages(nextPages)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (srcPage == dropPage) {
                                val moved = nextPages[srcPage].removeAt(fromIdx)
                                nextPages[dropPage].add(toIdx, moved)
                                persistHomePages(nextPages)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                // Cross-page folder/item drop
                                val cap = V4StabilityFixes.pageCapacity(dropPage)
                                if (nextPages[dropPage].size < cap) {
                                    nextPages[srcPage].removeAt(fromIdx)
                                    nextPages[dropPage].add(toIdx.coerceIn(0, nextPages[dropPage].size), draggedItem)
                                } else {
                                    // Swap with target item so zero apps are ever lost
                                    nextPages[dropPage][toIdx] = draggedItem
                                    nextPages[srcPage][fromIdx] = targetItem
                                }
                                persistHomePages(nextPages)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        } else {
                            persistHomePages(nextPages)
                        }
                    }
                    srcPage != dropPage -> {
                        val cap = V4StabilityFixes.pageCapacity(dropPage)
                        if (nextPages[dropPage].size < cap) {
                            nextPages[srcPage].removeAt(fromIdx)
                            nextPages[dropPage].add(draggedItem)
                            persistHomePages(nextPages)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else {
                            Toast.makeText(context, "Page ${dropPage + 1} is full", Toast.LENGTH_SHORT).show()
                            persistHomePages(nextPages)
                        }
                    }
                    else -> persistHomePages(nextPages)
                }
            } else {
                persistHomePages(nextPages)
            }
        } else if (src == DragSource.DOCK && dockAppId != null) {
            val fromDockIdx = dockIds.indexOf(dockAppId)
            val dropPrefix = "p$dropPage:"
            if (fromDockIdx != -1) {
                when {
                    tgtKey != null && tgtKey.startsWith("dock:") -> {
                        val tgtDockId = tgtKey.removePrefix("dock:")
                        val toDockIdx = dockIds.indexOf(tgtDockId)
                        if (toDockIdx != -1 && toDockIdx != fromDockIdx) {
                            val nextDock = dockIds.toMutableList()
                            val moved = nextDock.removeAt(fromDockIdx)
                            nextDock.add(toDockIdx, moved)
                            persistDock(nextDock)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        persistHomePages(nextPages)
                    }
                    tgtKey != null && tgtKey.startsWith("${dropPrefix}app:") -> {
                        val targetItemId = tgtKey.removePrefix(dropPrefix)
                        val homeIdx = nextPages[dropPage].indexOfFirst { it.itemId == targetItemId }
                        val homeItem = nextPages[dropPage].getOrNull(homeIdx) as? LauncherItem.App
                        if (homeIdx != -1 && homeItem != null) {
                            val nextDock = dockIds.toMutableList()
                            nextDock[fromDockIdx] = homeItem.appId
                            nextPages[dropPage][homeIdx] = LauncherItem.App(dockAppId)
                            persistDock(nextDock)
                            persistHomePages(nextPages)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else {
                            persistHomePages(nextPages)
                        }
                    }
                    tgtKey == homeGridKey(dropPage) || (srcPage != dropPage && tgtKey != DOCK_CONTAINER_KEY) || (tgtKey != null && tgtKey != DOCK_CONTAINER_KEY) -> {
                        val cap = V4StabilityFixes.pageCapacity(dropPage)
                        if (nextPages[dropPage].size < cap) {
                            persistDock(dockIds.filterNot { it == dockAppId })
                            nextPages[dropPage].add(LauncherItem.App(dockAppId))
                            persistHomePages(nextPages)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else {
                            Toast.makeText(context, "Page ${dropPage + 1} is full", Toast.LENGTH_SHORT).show()
                            persistHomePages(nextPages)
                        }
                    }
                    else -> persistHomePages(nextPages)
                }
            } else {
                persistHomePages(nextPages)
            }
        } else {
            persistHomePages(nextPages)
        }

        draggingSource = null
        draggingKey = null
        draggingDockAppId = null
        hoveredTargetKey = null
        spawnedNewPageThisDrag = false
    }

    val openFolder = remember(openFolderId, homePages) {
        homePages.asSequence().flatten().filterIsInstance<LauncherItem.Folder>().find { it.id == openFolderId }
    }

    val dockApps = remember(dockIds, appById, hiddenAppIds) {
        dockIds.filterNot { it in hiddenAppIds }.mapNotNull { appById[it] }
    }

    val activeHomePage = pagerState.currentPage.coerceIn(0, homePages.lastIndex)

    BackHandler(
        enabled = showSpotlight || isJiggleMode || quickMenuApp != null || openFolderId != null ||
            showSettingsSheet || showGlassStudio || pagerState.currentPage != 0
    ) {
        when {
            quickMenuApp != null -> quickMenuApp = null
            openFolderId != null -> openFolderId = null
            showSpotlight -> showSpotlight = false
            showGlassStudio -> showGlassStudio = false
            showSettingsSheet -> showSettingsSheet = false
            isJiggleMode -> isJiggleMode = false
            pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    CompositionLocalProvider(
        LocalTiltOffset provides tiltOffset,
        LocalLiquidGlassConfig provides glassConfig
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    screenWidthPx = coords.size.width.toFloat()
                }
        ) {
            SplitPlasterBackground(
                mode = settings.wallpaperMode,
                customWallpaperPath = customWallpaperPath,
                dimAlpha = settings.wallpaperDim,
                parallaxEnabled = settings.parallaxEnabled
            )

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = draggingKey == null && draggingDockAppId == null,
                beyondViewportPageCount = if (draggingKey != null) homePages.size else 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                if (page < homePages.size) {
                    val pageItems = homePages.getOrNull(page).orEmpty()
                    val visiblePageItems = remember(pageItems, hiddenAppIds, appById) {
                        pageItems.mapNotNull { item ->
                            when (item) {
                                is LauncherItem.App -> if (item.appId in hiddenAppIds || item.appId !in appById) null else item
                                is LauncherItem.Folder -> {
                                    val appsLeft = item.appIds.filterNot { it in hiddenAppIds }.filter { it in appById }
                                    if (appsLeft.isEmpty()) null else item.copy(appIds = appsLeft)
                                }
                            }
                        }
                    }
                    val rows = ceil(visiblePageItems.size / GRID_COLUMNS.toFloat()).toInt().coerceAtLeast(1)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .pointerInput(isJiggleMode) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    if (!isJiggleMode && dragAmount > 26f) showSpotlight = true
                                }
                            }
                            .pointerInput(isJiggleMode) {
                                detectTapGestures(
                                    onTap = { if (isJiggleMode) isJiggleMode = false },
                                    onLongPress = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        isJiggleMode = true
                                    }
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isJiggleMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(
                                        onClick = { showHomePicker = true },
                                        modifier = Modifier.size(36.dp).liquidGlass(CircleShape, 0.36f, Color.White, cornerRadius = 18.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Add apps", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = { showGlassStudio = true },
                                        modifier = Modifier.size(36.dp).liquidGlass(CircleShape, 0.36f, Color.White, cornerRadius = 18.dp)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Liquid Glass Studio", tint = Color(0xFF93C5FD), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { showSettingsSheet = true },
                                        modifier = Modifier.size(36.dp).liquidGlass(CircleShape, 0.36f, Color.White, cornerRadius = 18.dp)
                                    ) {
                                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .liquidGlass(SearchPillShape, 0.42f, Color.White, cornerRadius = 22.dp)
                                        .clickable { isJiggleMode = false }
                                        .padding(horizontal = 18.dp, vertical = 7.dp)
                                ) {
                                    Text("Done", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        if (page == 0) {
                            HomeWidgetsRow(
                                provider = widgetProvider,
                                glassiness = settings.glassiness,
                                useGpsWeather = settings.useGpsWeather,
                                onToggleGpsWeather = { enabled ->
                                    if (enabled && !widgetProvider.hasLocationPermission()) {
                                        locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    } else {
                                        applySettings(settings.copy(useGpsWeather = enabled))
                                    }
                                },
                                quickNote = quickNote,
                                onSaveNote = {
                                    quickNote = it
                                    prefs.setQuickNote(it)
                                },
                                onRequestCalendarPermission = {
                                    calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR)
                                },
                                calendarRefreshKey = calendarRefreshKey,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 14.dp)
                                .padding(bottom = bottomChromeHeightDp)
                                .onGloballyPositioned { coords ->
                                    itemBounds[homeGridKey(page)] = coords.boundsInWindow()
                                }
                                .clickable(enabled = isJiggleMode) { isJiggleMode = false }
                        ) {
                            if (visiblePageItems.isEmpty() && isJiggleMode) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .padding(horizontal = 22.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = if (draggingKey != null) "Drop here for Page ${page + 1}" else "Empty page · Drop icons or tap +",
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(if (settings.largeIcons) 22.dp else 18.dp)
                                ) {
                                    for (r in 0 until rows) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceAround
                                        ) {
                                            for (c in 0 until GRID_COLUMNS) {
                                                val idx = r * GRID_COLUMNS + c
                                                val item = visiblePageItems.getOrNull(idx)
                                                if (item == null) {
                                                    Spacer(modifier = Modifier.width(78.dp))
                                                } else {
                                                    val bKey = pageKey(page, item.itemId)
                                                    val isDraggingThis = draggingSource == DragSource.HOME &&
                                                        draggingOriginPage == page &&
                                                        draggingKey == item.itemId
                                                    val isHovered = hoveredTargetKey == bKey

                                                    Box(
                                                        modifier = Modifier
                                                            .onGloballyPositioned { coords ->
                                                                itemBounds[bKey] = coords.boundsInWindow()
                                                            }
                                                            .graphicsLayer { alpha = if (isDraggingThis) 0.18f else 1f }
                                                            .pointerInput(item.itemId, isJiggleMode, page) {
                                                                if (isJiggleMode) {
                                                                    detectDragGestures(
                                                                        onDragStart = { startOffset ->
                                                                            val b = itemBounds[bKey] ?: Rect.Zero
                                                                            draggingSource = DragSource.HOME
                                                                            draggingOriginPage = page
                                                                            draggingKey = item.itemId
                                                                            draggingDockAppId = null
                                                                            spawnedNewPageThisDrag = false
                                                                            dragFingerPos = Offset(b.left + startOffset.x, b.top + startOffset.y)
                                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                        },
                                                                        onDrag = { change, dragAmount ->
                                                                            change.consume()
                                                                            dragFingerPos += dragAmount
                                                                            val curPage = pagerState.currentPage.coerceIn(0, homePages.lastIndex)
                                                                            hoveredTargetKey = findHoveredKey(
                                                                                dragFingerPos,
                                                                                pageKey(draggingOriginPage, item.itemId),
                                                                                curPage
                                                                            )
                                                                        },
                                                                        onDragEnd = { completeDragDrop() },
                                                                        onDragCancel = { completeDragDrop() }
                                                                    )
                                                                }
                                                            }
                                                    ) {
                                                        when (item) {
                                                            is LauncherItem.App -> {
                                                                val app = appById[item.appId]
                                                                if (app != null) {
                                                                    AppIconView(
                                                                        app = app,
                                                                        showLabel = true,
                                                                        largeIcon = settings.largeIcons,
                                                                        badgeStyle = settings.badgeStyle,
                                                                        effectiveIconStyle = effectiveIconStyle,
                                                                        isCustomIcon = app.id in customIconIds,
                                                                        isLocked = app.id in lockedAppIds,
                                                                        isJiggleMode = isJiggleMode,
                                                                        jiggleAngle = if (idx % 2 == 0) jiggleAngle else -jiggleAngle,
                                                                        isHighlightedTarget = isHovered,
                                                                        onTap = { rect -> gatedLaunch(app, rect) },
                                                                        onLongPress = { openQuickMenu(app) },
                                                                        onRemoveBadgeTap = {
                                                                            val next = homePages.map { it.toMutableList() }.toMutableList()
                                                                            if (page in next.indices) {
                                                                                next[page].removeAll { it.itemId == item.itemId }
                                                                                persistHomePages(next)
                                                                            }
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                            is LauncherItem.Folder -> {
                                                                val folderApps = item.appIds.mapNotNull { appById[it] }
                                                                FolderIconView(
                                                                    name = item.name,
                                                                    apps = folderApps,
                                                                    glassiness = settings.glassiness,
                                                                    badgeStyle = settings.badgeStyle,
                                                                    largeIcon = settings.largeIcons,
                                                                    isJiggleMode = isJiggleMode,
                                                                    jiggleAngle = if (idx % 2 == 0) jiggleAngle else -jiggleAngle,
                                                                    isHighlightedTarget = isHovered,
                                                                    onTap = { openFolderId = item.id },
                                                                    onDeleteTap = {
                                                                        val next = homePages.map { it.toMutableList() }.toMutableList()
                                                                        if (page in next.indices) {
                                                                            val fIdx = next[page].indexOfFirst { it.itemId == item.itemId }
                                                                            if (fIdx != -1) {
                                                                                next[page].removeAt(fIdx)
                                                                                folderApps.forEach { fa ->
                                                                                    addItemWithOverflow(next, page, LauncherItem.App(fa.id))
                                                                                }
                                                                                persistHomePages(next)
                                                                            }
                                                                        }
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    AppLibraryPage(
                        visibleApps = visibleApps,
                        hiddenApps = hiddenApps,
                        glassiness = settings.glassiness,
                        badgeStyle = settings.badgeStyle,
                        effectiveIconStyle = effectiveIconStyle,
                        largeIcons = settings.largeIcons,
                        lockedAppIds = lockedAppIds,
                        customIconIds = customIconIds,
                        onLaunchApp = { app, rect -> gatedLaunch(app, rect) },
                        onLongPressApp = { app, _ -> openQuickMenu(app) },
                        onRequestUnlockHidden = { onUnlocked ->
                            if (appLockManager.isVaultUnlocked()) {
                                onUnlocked()
                            } else {
                                authenticateUser(
                                    context = context,
                                    title = "Unlock Hidden Apps",
                                    subtitle = "Authenticate to view your vault",
                                    onSuccess = {
                                        appLockManager.markUnlocked()
                                        onUnlocked()
                                    },
                                    onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                                )
                            }
                        }
                    )
                }
            }

            // Persistent Search pill + Page Dots + DockBar (slides off smoothly entering App Library)
            if (dockShiftFraction < 0.995f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .graphicsLayer {
                            translationX = -dockShiftFraction * screenWidthPx
                            alpha = 1f - (dockShiftFraction * 0.6f)
                        }
                        .onGloballyPositioned { coords ->
                            if (coords.size.height > 0) bottomChromeHeightPx = coords.size.height
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .liquidGlass(
                                shape = SearchPillShape,
                                glassiness = (settings.glassiness + 0.06f).coerceIn(0.14f, 0.72f),
                                baseColor = Color(0xFF1A1618),
                                borderWidth = 0.8.dp,
                                cornerRadius = 22.dp
                            )
                            .clickable(enabled = dockShiftFraction < 0.2f) { showSpotlight = true }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("Search", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(totalPageCount) { i ->
                            val isSelected = pagerState.currentPage == i
                            val isAppLibDot = i == appLibraryPageIndex
                            if (isAppLibDot) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = "App Library",
                                    tint = Color.White.copy(alpha = if (isSelected) 0.95f else 0.42f),
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(if (isSelected) 7.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (isSelected) 0.95f else 0.35f))
                                        .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    DockBar(
                        dockApps = dockApps,
                        glassiness = settings.glassiness,
                        badgeStyle = settings.badgeStyle,
                        effectiveIconStyle = effectiveIconStyle,
                        largeIcons = settings.largeIcons,
                        lockedAppIds = lockedAppIds,
                        customIconIds = customIconIds,
                        isJiggleMode = isJiggleMode,
                        jiggleAngle = jiggleAngle,
                        draggingDockAppId = draggingDockAppId,
                        hoveredTargetKey = hoveredTargetKey,
                        onRegisterBounds = { key, rect -> itemBounds[key] = rect },
                        onDockDragStart = { app, startOffset ->
                            val key = "dock:${app.id}"
                            val b = itemBounds[key] ?: Rect.Zero
                            draggingSource = DragSource.DOCK
                            draggingOriginPage = pagerState.currentPage.coerceIn(0, homePages.lastIndex)
                            draggingKey = key
                            draggingDockAppId = app.id
                            spawnedNewPageThisDrag = false
                            dragFingerPos = Offset(b.left + startOffset.x, b.top + startOffset.y)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDockDragDelta = { dragAmount ->
                            dragFingerPos += dragAmount
                            val curPage = pagerState.currentPage.coerceIn(0, homePages.lastIndex)
                            hoveredTargetKey = findHoveredKey(dragFingerPos, draggingKey, curPage)
                        },
                        onDockDragEnd = { completeDragDrop() },
                        onLaunchApp = { app, rect -> gatedLaunch(app, rect) },
                        onLongPressApp = { app, _ -> openQuickMenu(app) },
                        onRemoveFromDock = { app -> persistDock(dockIds.filterNot { it == app.id }) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Edge-drag visual glow indicators during Jiggle Mode cross-page drag
            if (draggingKey != null && edgeHoverDir == -1 && pagerState.currentPage > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(34.dp)
                        .fillMaxHeight(0.55f)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                            ),
                            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                        )
                )
            }
            if (draggingKey != null && edgeHoverDir == 1) {
                val willSpawnNewPage = pagerState.currentPage == homePages.lastIndex &&
                    homePages.size < V4StabilityFixes.MAX_HOME_PAGES &&
                    homePages[pagerState.currentPage.coerceIn(0, homePages.lastIndex)].isNotEmpty() &&
                    !spawnedNewPageThisDrag
                if (pagerState.currentPage < homePages.lastIndex || willSpawnNewPage) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(38.dp)
                            .fillMaxHeight(0.55f)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = if (willSpawnNewPage) 0.36f else 0.28f))
                                ),
                                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (willSpawnNewPage) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New page",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Floating drag ghost
            if (draggingKey != null) {
                val ghostModifier = Modifier
                    .offset {
                        IntOffset(
                            (dragFingerPos.x - ghostHalfOffsetPx).roundToInt(),
                            (dragFingerPos.y - ghostHalfOffsetPx).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = 1.15f
                        scaleY = 1.15f
                        alpha = 0.94f
                    }

                when {
                    draggingSource == DragSource.DOCK && draggingDockAppId != null -> {
                        appById[draggingDockAppId]?.let { app ->
                            Box(modifier = ghostModifier) {
                                AppIconView(
                                    app = app,
                                    showLabel = false,
                                    largeIcon = settings.largeIcons,
                                    badgeStyle = settings.badgeStyle,
                                    effectiveIconStyle = effectiveIconStyle,
                                    isCustomIcon = app.id in customIconIds
                                )
                            }
                        }
                    }
                    draggingKey!!.startsWith("app:") -> {
                        val app = appById[draggingKey!!.removePrefix("app:")]
                        if (app != null) {
                            Box(modifier = ghostModifier) {
                                AppIconView(
                                    app = app,
                                    showLabel = false,
                                    largeIcon = settings.largeIcons,
                                    badgeStyle = settings.badgeStyle,
                                    effectiveIconStyle = effectiveIconStyle,
                                    isCustomIcon = app.id in customIconIds
                                )
                            }
                        }
                    }
                    draggingKey!!.startsWith("folder:") -> {
                        val folder = homePages
                            .asSequence()
                            .flatten()
                            .filterIsInstance<LauncherItem.Folder>()
                            .find { it.itemId == draggingKey }
                        if (folder != null) {
                            val folderApps = folder.appIds.mapNotNull { appById[it] }
                            Box(modifier = ghostModifier) {
                                FolderMiniGrid(
                                    apps = folderApps,
                                    glassiness = settings.glassiness,
                                    largeIcon = settings.largeIcons,
                                    isHighlightedTarget = true
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showSpotlight, enter = fadeIn(), exit = fadeOut()) {
                SpotlightOverlay(
                    apps = visibleApps,
                    provider = widgetProvider,
                    glassiness = settings.glassiness,
                    badgeStyle = settings.badgeStyle,
                    effectiveIconStyle = effectiveIconStyle,
                    lockedAppIds = lockedAppIds,
                    customIconIds = customIconIds,
                    contactsRefreshKey = contactsRefreshKey,
                    onRequestContactsPermission = {
                        contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    onLaunchApp = { app, rect ->
                        showSpotlight = false
                        gatedLaunch(app, rect)
                    },
                    onDismiss = { showSpotlight = false }
                )
            }

            if (openFolder != null) {
                val folderApps = openFolder.appIds.filterNot { it in hiddenAppIds }.mapNotNull { appById[it] }
                FolderModal(
                    folderName = openFolder.name,
                    apps = folderApps,
                    glassiness = settings.glassiness,
                    badgeStyle = settings.badgeStyle,
                    effectiveIconStyle = effectiveIconStyle,
                    largeIcons = settings.largeIcons,
                    lockedAppIds = lockedAppIds,
                    customIconIds = customIconIds,
                    onRename = { newName ->
                        val next = homePages.map { pageList ->
                            pageList.map { item ->
                                if (item is LauncherItem.Folder && item.id == openFolder.id) {
                                    item.copy(name = newName)
                                } else item
                            }
                        }
                        persistHomePages(next)
                    },
                    onLaunchApp = { app, rect ->
                        openFolderId = null
                        gatedLaunch(app, rect)
                    },
                    onRemoveAppFromFolder = { app ->
                        val loc = findFolderPage(openFolder.id)
                        if (loc != null) {
                            val (pIdx, iIdx) = loc
                            val updated = homePages.map { it.toMutableList() }.toMutableList()
                            val current = updated[pIdx][iIdx] as LauncherItem.Folder
                            val remaining = current.appIds.filterNot { it == app.id }
                            if (remaining.isEmpty()) {
                                updated[pIdx].removeAt(iIdx)
                                openFolderId = null
                            } else {
                                updated[pIdx][iIdx] = current.copy(appIds = remaining)
                            }
                            addItemWithOverflow(updated, pIdx, LauncherItem.App(app.id))
                            persistHomePages(updated)
                        }
                    },
                    onAddAppsClick = { folderPickerTargetId = openFolder.id },
                    onDismiss = { openFolderId = null }
                )
            }

            quickMenuApp?.let { app ->
                val isOnHome = homePages.any { pageList ->
                    pageList.any { it is LauncherItem.App && it.appId == app.id }
                }
                val isLocked = app.id in lockedAppIds
                val isHidden = app.id in hiddenAppIds
                QuickActionsMenu(
                    app = app,
                    shortcuts = quickMenuShortcuts,
                    isOnHome = isOnHome,
                    isLocked = isLocked,
                    isHidden = isHidden,
                    glassiness = settings.glassiness,
                    effectiveIconStyle = effectiveIconStyle,
                    isCustomIcon = app.id in customIconIds,
                    onShortcutClick = { repository.launchShortcut(it) },
                    onEditHomeScreen = { isJiggleMode = true },
                    onChangeIcon = {
                        appIdPendingCustomIcon = app.id
                        customIconPicker.launch("image/*")
                    },
                    onToggleLock = {
                        authenticateUser(
                            context = context,
                            title = if (isLocked) "Unlock App Setting" else "Lock ${app.label}",
                            subtitle = "Confirm identity to change lock",
                            onSuccess = {
                                val next = if (isLocked) lockedAppIds - app.id else lockedAppIds + app.id
                                lockedAppIds = next
                                prefs.setLockedAppIds(next)
                                Toast.makeText(
                                    context,
                                    if (isLocked) "${app.label} unlocked" else "${app.label} locked",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    },
                    onToggleHide = {
                        authenticateUser(
                            context = context,
                            title = if (isHidden) "Unhide ${app.label}" else "Hide & Lock ${app.label}",
                            subtitle = "Confirm identity",
                            onSuccess = {
                                val next = if (isHidden) hiddenAppIds - app.id else hiddenAppIds + app.id
                                hiddenAppIds = next
                                prefs.setHiddenAppIds(next)
                                Toast.makeText(
                                    context,
                                    if (isHidden) "${app.label} restored" else "${app.label} moved to Hidden Vault",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    },
                    onAddToFolder = { appPendingAddToFolder = app },
                    onRemoveFromHome = {
                        val next = homePages.map { pageList ->
                            pageList.filterNot { it is LauncherItem.App && it.appId == app.id }
                        }
                        persistHomePages(next)
                    },
                    onAppInfo = { repository.openAppInfo(app) },
                    onUninstall = { repository.uninstallApp(app.packageName) },
                    onDismiss = { quickMenuApp = null }
                )
            }

            if (showHomePicker) {
                val pageList = homePages.getOrNull(activeHomePage).orEmpty()
                val selectedOnPage = pageList.filterIsInstance<LauncherItem.App>().map { it.appId }.toSet()
                val cap = V4StabilityFixes.pageCapacity(activeHomePage)
                AppPickerSheet(
                    title = "Home Page ${activeHomePage + 1} Apps",
                    allApps = visibleApps,
                    initialSelectedIds = selectedOnPage,
                    onConfirm = { newSet ->
                        val nextPages = homePages.map { it.toMutableList() }.toMutableList()
                        val existingFolders = nextPages[activeHomePage].filterIsInstance<LauncherItem.Folder>()
                        val room = (cap - existingFolders.size).coerceAtLeast(0)
                        val kept = nextPages[activeHomePage]
                            .filterNot { it is LauncherItem.App && it.appId !in newSet }
                            .toMutableList()
                        val alreadyPresent = kept.filterIsInstance<LauncherItem.App>().map { it.appId }.toSet()
                        val addedIds = newSet.filterNot { it in alreadyPresent }
                        val fitting = addedIds.take(room)
                        fitting.forEach { id -> kept.add(LauncherItem.App(id)) }
                        nextPages[activeHomePage] = kept.take(cap).toMutableList()
                        // Spill extra selected apps cleanly to subsequent pages
                        addedIds.drop(room).forEach { id ->
                            addItemWithOverflow(nextPages, (activeHomePage + 1).coerceAtMost(nextPages.lastIndex), LauncherItem.App(id))
                        }
                        persistHomePages(nextPages)
                        showHomePicker = false
                    },
                    onDismiss = { showHomePicker = false }
                )
            }

            folderPickerTargetId?.let { targetId ->
                val loc = findFolderPage(targetId)
                val folder = loc?.let { (p, i) -> homePages[p][i] as? LauncherItem.Folder }
                if (folder != null && loc != null) {
                    AppPickerSheet(
                        title = "Apps in ${folder.name}",
                        allApps = visibleApps,
                        initialSelectedIds = folder.appIds.toSet(),
                        onConfirm = { newSet ->
                            val next = homePages.map { pageList ->
                                pageList.mapNotNull { item ->
                                    if (item is LauncherItem.Folder && item.id == targetId) {
                                        if (newSet.isEmpty()) null else item.copy(appIds = newSet.toList())
                                    } else item
                                }
                            }
                            persistHomePages(next)
                            folderPickerTargetId = null
                        },
                        onDismiss = { folderPickerTargetId = null }
                    )
                }
            }

            appPendingAddToFolder?.let { app ->
                val nextPages = homePages.map { pageList ->
                    pageList.filterNot { it is LauncherItem.App && it.appId == app.id }.toMutableList()
                }.toMutableList()
                var firstFolderLoc: Pair<Int, Int>? = null
                for (pIdx in nextPages.indices) {
                    val fIdx = nextPages[pIdx].indexOfFirst { it is LauncherItem.Folder }
                    if (fIdx != -1) {
                        firstFolderLoc = pIdx to fIdx
                        break
                    }
                }
                if (firstFolderLoc == null) {
                    val newFolder = LauncherItem.Folder(UUID.randomUUID().toString(), "Folder", listOf(app.id))
                    addItemWithOverflow(nextPages, activeHomePage, newFolder)
                } else {
                    val (pIdx, fIdx) = firstFolderLoc
                    val f = nextPages[pIdx][fIdx] as LauncherItem.Folder
                    nextPages[pIdx][fIdx] = f.copy(appIds = (f.appIds + app.id).distinct())
                }
                persistHomePages(nextPages)
                appPendingAddToFolder = null
            }

            if (showGlassStudio) {
                LiquidGlassCustomizeSheet(
                    config = glassConfig,
                    tiltOffset = tiltOffset,
                    onConfigChange = { applyGlassConfig(it) },
                    onSampleWallpaperHue = { sampleHueFromWallpaper() },
                    onDismiss = { showGlassStudio = false }
                )
            }

            if (showSettingsSheet) {
                SettingsSheet(
                    settings = settings,
                    notifAccessEnabled = isNotificationAccessEnabled(context),
                    calendarGranted = widgetProvider.hasCalendarPermission(),
                    contactsGranted = widgetProvider.hasContactsPermission(),
                    locationGranted = widgetProvider.hasLocationPermission(),
                    hiddenCount = hiddenAppIds.size,
                    lockedCount = lockedAppIds.size,
                    onSettingsChange = { updated -> applySettings(updated) },
                    onPickWallpaperPhoto = { wallpaperPicker.launch("image/*") },
                    onSampleWallpaperHue = { sampleHueFromWallpaper() },
                    onOpenGlassStudio = { showGlassStudio = true },
                    onOpenNotificationAccess = { openNotificationAccessSettings(context) },
                    onRequestCalendar = { calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR) },
                    onRequestContacts = { contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS) },
                    onRequestLocation = { locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                    onExportBackup = { exportBackupLauncher.launch("iOSLauncher-v6-backup.json") },
                    onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                    onResetLayout = {
                        val seedApps = visibleApps.ifEmpty { allApps }
                        persistDock(seedApps.take(4).map { it.id })
                        persistHomePages(listOf(seedApps.drop(4).take(10).map { LauncherItem.App(it.id) }))
                        scope.launch { pagerState.animateScrollToPage(0) }
                        showSettingsSheet = false
                        Toast.makeText(context, "Layout reset", Toast.LENGTH_SHORT).show()
                    },
                    onClearCustomIcons = {
                        prefs.clearAllCustomIcons()
                        repository.deleteAllCustomIconFiles()
                        customIconPaths = emptyMap()
                        Toast.makeText(context, "Custom icons cleared", Toast.LENGTH_SHORT).show()
                    },
                    onDismiss = { showSettingsSheet = false }
                )
            }
        }
    }
}
