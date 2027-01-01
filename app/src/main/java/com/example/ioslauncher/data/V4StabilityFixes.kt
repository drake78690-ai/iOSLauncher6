package com.example.ioslauncher.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ioslauncher.model.LauncherItem

data class ReconciledLayout(
    val pages: List<List<String>>,
    val dockPackages: List<String>,
    val folders: List<FolderBackupModel>
)

data class ReconciledCuratedHome(
    val homeItems: List<LauncherItem>,
    val dockIds: List<String>
)

data class ReconciledCuratedHomePages(
    val homePages: List<List<LauncherItem>>,
    val dockIds: List<String>
)

/**
 * Fixes v4 overflow / missing-app bugs and unifies Home Grid <-> Dock <-> Folder transfers.
 */
object V4StabilityFixes {
    const val DEFAULT_ITEMS_PER_PAGE = 20 // 4 columns x 5 rows
    const val PAGE0_MAX_ITEMS = 12        // 4 columns x 3 rows (below widgets row)
    const val EXTRA_PAGE_MAX_ITEMS = 20   // 4 columns x 5 rows (pages 1+)
    const val MAX_HOME_PAGES = 8
    const val MAX_DOCK_SLOTS = 4
    private const val FOLDER_PREFIX = "folder:"

    fun pageCapacity(pageIndex: Int): Int =
        if (pageIndex == 0) PAGE0_MAX_ITEMS else EXTRA_PAGE_MAX_ITEMS

    fun trimTrailingEmptyPages(pages: List<List<LauncherItem>>): List<List<LauncherItem>> {
        val mutable = pages.toMutableList()
        while (mutable.size > 1 && mutable.last().isEmpty()) {
            mutable.removeAt(mutable.lastIndex)
        }
        return mutable.ifEmpty { listOf(emptyList()) }
    }

    /**
     * Multi-page curated-home reconciliation for v6:
     * - Drops uninstalled or hidden app IDs cleanly from Dock, Folders, and every Home page.
     * - Collapses empty folders automatically.
     * - Prevents duplicates across Dock and all Home pages without dumping App Library apps.
     * - Respects page 0 (12 slots under widgets) and pages 1+ (20 slots), overflowing cleanly.
     */
    fun reconcileCuratedHomePages(
        installedAppIds: Set<String>,
        currentHomePages: List<List<LauncherItem>>,
        currentDockIds: List<String>,
        hiddenAppIds: Set<String>,
        page0MaxItems: Int = PAGE0_MAX_ITEMS,
        extraPageMaxItems: Int = EXTRA_PAGE_MAX_ITEMS,
        trimTrailingEmpty: Boolean = true
    ): ReconciledCuratedHomePages {
        val visibleInstalled = installedAppIds - hiddenAppIds
        val seen = mutableSetOf<String>()

        val cleanDock = currentDockIds
            .filter { it in visibleInstalled && seen.add(it) }
            .take(MAX_DOCK_SLOTS)

        val rawPages = currentHomePages.ifEmpty { listOf(emptyList()) }
        val resultPages = mutableListOf<MutableList<LauncherItem>>()
        val overflow = mutableListOf<LauncherItem>()

        for (page in rawPages) {
            val cleaned = mutableListOf<LauncherItem>()
            for (item in page) {
                when (item) {
                    is LauncherItem.App -> {
                        if (item.appId in visibleInstalled && seen.add(item.appId)) {
                            cleaned.add(item)
                        }
                    }
                    is LauncherItem.Folder -> {
                        val validIds = item.appIds.filter { it in visibleInstalled && seen.add(it) }
                        if (validIds.isNotEmpty()) {
                            cleaned.add(item.copy(appIds = validIds))
                        }
                    }
                }
            }
            val cap = if (resultPages.isEmpty()) page0MaxItems else extraPageMaxItems
            if (cleaned.size > cap) {
                overflow.addAll(cleaned.subList(cap, cleaned.size))
                resultPages.add(cleaned.subList(0, cap).toMutableList())
            } else {
                resultPages.add(cleaned)
            }
        }

        for (extra in overflow) {
            val targetIdx = resultPages.indices.firstOrNull { idx ->
                val cap = if (idx == 0) page0MaxItems else extraPageMaxItems
                resultPages[idx].size < cap
            } ?: -1
            if (targetIdx != -1) {
                resultPages[targetIdx].add(extra)
            } else if (resultPages.size < MAX_HOME_PAGES) {
                resultPages.add(mutableListOf(extra))
            }
        }

        val finalPages = if (trimTrailingEmpty) {
            trimTrailingEmptyPages(resultPages.map { it.toList() })
        } else {
            resultPages.map { it.toList() }.ifEmpty { listOf(emptyList()) }
        }

        return ReconciledCuratedHomePages(homePages = finalPages, dockIds = cleanDock)
    }

    /**
     * Curated-home reconciliation for v5 LauncherItem layout:
     * - Drops uninstalled or hidden app IDs cleanly from Dock, Folders, and Home.
     * - Collapses empty folders automatically.
     * - Prevents duplicates across Dock, Home apps, and Folders without forcibly
     *   filling the 12-slot curated Home screen with every App Library app.
     */
    fun reconcileCuratedHome(
        installedAppIds: Set<String>,
        currentHomeItems: List<LauncherItem>,
        currentDockIds: List<String>,
        hiddenAppIds: Set<String>,
        maxHomeItems: Int = 12
    ): ReconciledCuratedHome {
        val visibleInstalled = installedAppIds - hiddenAppIds
        val seen = mutableSetOf<String>()

        val cleanDock = currentDockIds
            .filter { it in visibleInstalled && seen.add(it) }
            .take(MAX_DOCK_SLOTS)

        val cleanHome = buildList {
            for (item in currentHomeItems) {
                if (size >= maxHomeItems) break
                when (item) {
                    is LauncherItem.App -> {
                        if (item.appId in visibleInstalled && seen.add(item.appId)) {
                            add(item)
                        }
                    }
                    is LauncherItem.Folder -> {
                        val validIds = item.appIds.filter { it in visibleInstalled && seen.add(it) }
                        if (validIds.isNotEmpty()) {
                            add(item.copy(appIds = validIds))
                        }
                    }
                }
            }
        }

        return ReconciledCuratedHome(homeItems = cleanHome, dockIds = cleanDock)
    }

    /**
     * Multi-page reconciliation guaranteeing zero lost apps across pages.
     */
    fun reconcileInstalledApps(
        installedPackages: Set<String>,
        currentPages: List<List<String>>,
        currentDock: List<String>,
        currentFolders: List<FolderBackupModel>,
        hiddenPackages: Set<String> = emptySet(),
        itemsPerPage: Int = DEFAULT_ITEMS_PER_PAGE
    ): ReconciledLayout {
        val visibleInstalled = installedPackages - hiddenPackages
        val seen = mutableSetOf<String>()

        val cleanDock = currentDock
            .filter { it in visibleInstalled && seen.add(it) }
            .take(MAX_DOCK_SLOTS)

        val cleanFolders = currentFolders.mapNotNull { folder ->
            val validPkgs = folder.packages.filter { it in visibleInstalled && seen.add(it) }
            if (validPkgs.isEmpty()) null else folder.copy(packages = validPkgs)
        }.associateBy { it.id }.toMutableMap()

        val cleanPages = mutableListOf<MutableList<String>>()
        for (page in currentPages) {
            val nextPage = mutableListOf<String>()
            for (token in page) {
                if (token.startsWith(FOLDER_PREFIX)) {
                    val fid = token.removePrefix(FOLDER_PREFIX)
                    if (cleanFolders.containsKey(fid)) nextPage.add(token)
                } else if (token in visibleInstalled && seen.add(token)) {
                    nextPage.add(token)
                }
            }
            if (nextPage.isNotEmpty()) cleanPages.add(nextPage)
        }

        val missing = (visibleInstalled - seen).sorted()
        for (pkg in missing) {
            val targetPage = cleanPages.firstOrNull { it.size < itemsPerPage }
            if (targetPage != null) targetPage.add(pkg)
            else cleanPages.add(mutableListOf(pkg))
        }

        if (cleanPages.isEmpty()) cleanPages.add(mutableListOf())

        return ReconciledLayout(
            pages = cleanPages.map { it.toList() },
            dockPackages = cleanDock,
            folders = cleanFolders.values.toList()
        )
    }

    fun moveBetweenHomeAndDock(
        layout: ReconciledLayout,
        pkg: String,
        toDock: Boolean,
        targetDockIndex: Int = MAX_DOCK_SLOTS - 1,
        targetPageIndex: Int = 0,
        itemsPerPage: Int = DEFAULT_ITEMS_PER_PAGE
    ): ReconciledLayout {
        val pages = layout.pages.map { it.toMutableList() }.toMutableList()
        val dock = layout.dockPackages.toMutableList()

        pages.forEach { it.remove(pkg) }
        dock.remove(pkg)
        val folders = layout.folders.mapNotNull { f ->
            val updated = f.packages - pkg
            if (updated.isEmpty()) null else f.copy(packages = updated)
        }

        if (toDock) {
            val insertAt = targetDockIndex.coerceIn(0, dock.size)
            dock.add(insertAt, pkg)
            if (dock.size > MAX_DOCK_SLOTS) {
                val bumped = dock.removeAt(dock.lastIndex)
                val destPage = pages.getOrNull(targetPageIndex)
                    ?: pages.firstOrNull { it.size < itemsPerPage }
                    ?: mutableListOf<String>().also { pages.add(it) }
                destPage.add(bumped)
            }
        } else {
            while (pages.size <= targetPageIndex) pages.add(mutableListOf())
            val page = pages[targetPageIndex]
            if (page.size < itemsPerPage) {
                page.add(pkg)
            } else {
                val overflowPage = pages.firstOrNull { it.size < itemsPerPage }
                    ?: mutableListOf<String>().also { pages.add(it) }
                overflowPage.add(pkg)
            }
        }

        return ReconciledLayout(
            pages = pages.filter { it.isNotEmpty() }.map { it.toList() }.ifEmpty { listOf(emptyList()) },
            dockPackages = dock,
            folders = folders
        )
    }

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
}

/**
 * Automatically refreshes launcher state whenever:
 * - the app resumes (fixing stale calendar permission / media access after Settings visit)
 * - any package is installed, updated, or removed
 */
@Composable
fun LauncherRuntimeRefreshEffect(
    context: Context,
    onRefresh: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val pkgReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                onRefresh()
            }
        }
        ContextCompat.registerReceiver(
            context,
            pkgReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(pkgReceiver) }
        }
    }
}
