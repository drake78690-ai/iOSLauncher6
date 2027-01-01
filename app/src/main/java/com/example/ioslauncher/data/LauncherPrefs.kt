package com.example.ioslauncher.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.model.LauncherItem
import com.example.ioslauncher.model.LauncherSettings
import com.example.ioslauncher.model.WallpaperMode
import com.example.ioslauncher.ui.glass.GlassToneVariant
import com.example.ioslauncher.ui.glass.LiquidGlassConfig
import com.example.ioslauncher.ui.glass.LiquidGlassPreferences
import com.example.ioslauncher.ui.glass.glassinessToIntensity
import com.example.ioslauncher.ui.glass.hueSatToColorArgb
import com.example.ioslauncher.ui.glass.toGlassIconStyle
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class LauncherPrefs(private val context: Context) {

    private val prefs = context.getSharedPreferences("ios_launcher_prefs_v5", Context.MODE_PRIVATE)
    private val legacyPrefs = context.getSharedPreferences("ios_launcher_prefs_v4", Context.MODE_PRIVATE)
    private val glassPrefs = LiquidGlassPreferences(context)

    companion object {
        private const val KEY_HOME_ITEMS = "home_items_json"
        private const val KEY_HOME_PAGES = "home_pages_json"
        private const val KEY_HAS_SEEDED = "has_seeded_layout"
        private const val KEY_DOCK_APPS = "ordered_dock_apps"
        private const val KEY_CUSTOM_ICONS = "custom_icons_json"
        private const val KEY_SETTINGS = "launcher_settings_json"
        private const val KEY_QUICK_NOTE = "quick_note_text"
        private const val KEY_HIDDEN_APPS = "hidden_app_ids_json"
        private const val KEY_LOCKED_APPS = "locked_app_ids_json"
        private const val KEY_WALLPAPER_PATH = "custom_wallpaper_path"
        private const val DELIM = "|||"
    }

    init {
        if (!prefs.contains(KEY_HOME_ITEMS) && !prefs.contains(KEY_HOME_PAGES) && legacyPrefs.contains(KEY_HOME_ITEMS)) {
            prefs.edit()
                .putString(KEY_HOME_ITEMS, legacyPrefs.getString(KEY_HOME_ITEMS, null))
                .putString(KEY_DOCK_APPS, legacyPrefs.getString(KEY_DOCK_APPS, ""))
                .putString(KEY_CUSTOM_ICONS, legacyPrefs.getString(KEY_CUSTOM_ICONS, null))
                .putString(KEY_QUICK_NOTE, legacyPrefs.getString(KEY_QUICK_NOTE, "Tap to jot a quick note..."))
                .apply()
        }
    }

    fun hasSeededLayout(): Boolean =
        prefs.getBoolean(KEY_HAS_SEEDED, false) ||
            prefs.contains(KEY_HOME_PAGES) ||
            prefs.contains(KEY_HOME_ITEMS)

    fun markLayoutSeeded() {
        prefs.edit().putBoolean(KEY_HAS_SEEDED, true).apply()
    }

    private fun chunkIntoHomePages(flat: List<LauncherItem>): List<List<LauncherItem>> {
        if (flat.isEmpty()) return listOf(emptyList())
        val pages = mutableListOf<List<LauncherItem>>()
        pages.add(flat.take(V4StabilityFixes.PAGE0_MAX_ITEMS))
        var idx = V4StabilityFixes.PAGE0_MAX_ITEMS
        while (idx < flat.size && pages.size < V4StabilityFixes.MAX_HOME_PAGES) {
            val end = (idx + V4StabilityFixes.EXTRA_PAGE_MAX_ITEMS).coerceAtMost(flat.size)
            pages.add(flat.subList(idx, end).toList())
            idx = end
        }
        return pages.ifEmpty { listOf(emptyList()) }
    }

    fun getHomePages(): List<List<LauncherItem>> {
        val rawPages = prefs.getString(KEY_HOME_PAGES, null)
        if (!rawPages.isNullOrBlank()) {
            val parsed = parseHomePages(rawPages)
            if (parsed.isNotEmpty()) return parsed
        }
        val legacyFlat = getHomeItems()
        return chunkIntoHomePages(legacyFlat)
    }

    fun setHomePages(pages: List<List<LauncherItem>>) {
        val normalized = pages.ifEmpty { listOf(emptyList()) }
        val pagesArr = JSONArray()
        normalized.forEach { page -> pagesArr.put(serializeHomeItems(page)) }
        prefs.edit()
            .putString(KEY_HOME_PAGES, pagesArr.toString())
            .putString(KEY_HOME_ITEMS, serializeHomeItems(normalized.flatten()).toString())
            .putBoolean(KEY_HAS_SEEDED, true)
            .apply()
    }

    private fun parseHomePages(raw: String): List<List<LauncherItem>> = try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val pageArr = arr.optJSONArray(i) ?: continue
                add(parseHomeItems(pageArr.toString()))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun getHomeItems(): List<LauncherItem> {
        val raw = prefs.getString(KEY_HOME_ITEMS, null) ?: return emptyList()
        return parseHomeItems(raw)
    }

    private fun parseHomeItems(raw: String): List<LauncherItem> = try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                when (obj.optString("type")) {
                    "app" -> {
                        val appId = obj.optString("appId")
                        if (appId.isNotBlank()) add(LauncherItem.App(appId))
                    }
                    "folder" -> {
                        val id = obj.optString("id")
                        val name = obj.optString("name", "Folder")
                        val idsJson = obj.optJSONArray("appIds") ?: JSONArray()
                        val ids = buildList {
                            for (j in 0 until idsJson.length()) {
                                val s = idsJson.optString(j)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                        if (id.isNotBlank() && ids.isNotEmpty()) {
                            add(LauncherItem.Folder(id, name, ids))
                        }
                    }
                }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun serializeHomeItems(items: List<LauncherItem>): JSONArray {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            when (item) {
                is LauncherItem.App -> {
                    obj.put("type", "app")
                    obj.put("appId", item.appId)
                }
                is LauncherItem.Folder -> {
                    obj.put("type", "folder")
                    obj.put("id", item.id)
                    obj.put("name", item.name)
                    val idsArr = JSONArray()
                    item.appIds.forEach { idsArr.put(it) }
                    obj.put("appIds", idsArr)
                }
            }
            arr.put(obj)
        }
        return arr
    }

    fun setHomeItems(items: List<LauncherItem>) {
        setHomePages(chunkIntoHomePages(items))
    }

    fun getDockAppIds(): List<String> =
        prefs.getString(KEY_DOCK_APPS, "")
            ?.split(DELIM)
            ?.filter { it.isNotBlank() }
            ?.take(4)
            ?: emptyList()

    fun setDockAppIds(ids: List<String>) {
        prefs.edit().putString(KEY_DOCK_APPS, ids.take(4).joinToString(DELIM)).apply()
    }

    fun getHiddenAppIds(): Set<String> = getStringSetJson(KEY_HIDDEN_APPS)

    fun setHiddenAppIds(ids: Set<String>) = setStringSetJson(KEY_HIDDEN_APPS, ids)

    fun getLockedAppIds(): Set<String> = getStringSetJson(KEY_LOCKED_APPS)

    fun setLockedAppIds(ids: Set<String>) = setStringSetJson(KEY_LOCKED_APPS, ids)

    private fun getStringSetJson(key: String): Set<String> {
        val raw = prefs.getString(key, null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun setStringSetJson(key: String, ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun getCustomIconPaths(): Map<String, String> {
        val raw = prefs.getString(KEY_CUSTOM_ICONS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k ->
                val v = obj.optString(k)
                if (v.isNotBlank()) map[k] = v
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun setCustomIconPath(appId: String, path: String?) {
        val current = getCustomIconPaths().toMutableMap()
        if (path.isNullOrBlank()) current.remove(appId) else current[appId] = path
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_CUSTOM_ICONS, obj.toString()).apply()
    }

    fun clearAllCustomIcons() {
        prefs.edit().remove(KEY_CUSTOM_ICONS).apply()
    }

    fun getCustomWallpaperPath(): String? = prefs.getString(KEY_WALLPAPER_PATH, null)

    fun setCustomWallpaperPath(path: String?) {
        if (path.isNullOrBlank()) prefs.edit().remove(KEY_WALLPAPER_PATH).apply()
        else prefs.edit().putString(KEY_WALLPAPER_PATH, path).apply()
    }

    fun getSettings(): LauncherSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return LauncherSettings()
        return parseSettings(raw)
    }

    fun getLiquidGlassConfig(): LiquidGlassConfig {
        if (glassPrefs.hasSavedConfig()) return glassPrefs.load()
        // Seed initial Liquid Glass config from LauncherSettings so both start in sync
        val s = getSettings()
        return LiquidGlassConfig(
            iconStyleMode = s.iconStyleMode.toGlassIconStyle(),
            toneVariant = when (s.iconStyleMode) {
                IconStyleMode.LIGHT -> GlassToneVariant.LIGHT
                IconStyleMode.DARK -> GlassToneVariant.DARK
                IconStyleMode.AUTO -> GlassToneVariant.AUTO
                else -> GlassToneVariant.DARK
            },
            glassIntensity = glassinessToIntensity(s.glassiness),
            tintColorArgb = hueSatToColorArgb(s.tintHue, s.tintSaturation),
            tintStrength = s.tintSaturation.coerceIn(0.15f, 1f),
            largeIconsEnabled = s.largeIcons,
            gyroGlintEnabled = s.parallaxEnabled,
            glintIntensity = 0.80f,
            highRefresh120HzMode = true
        ).also { glassPrefs.save(it) }
    }

    fun setLiquidGlassConfig(config: LiquidGlassConfig) {
        glassPrefs.save(config)
    }

    private fun parseSettings(raw: String): LauncherSettings = try {
        val obj = JSONObject(raw)
        val badgeStyle = BadgeStyle.entries.find {
            it.name == obj.optString("badgeStyle", BadgeStyle.NUMBERS.name)
        } ?: BadgeStyle.NUMBERS
        val iconStyle = IconStyleMode.entries.find {
            it.name == obj.optString("iconStyleMode", IconStyleMode.LIGHT.name)
        } ?: IconStyleMode.LIGHT
        val wallpaperMode = WallpaperMode.entries.find {
            it.name == obj.optString("wallpaperMode", WallpaperMode.SPLIT_PLASTER.name)
        } ?: WallpaperMode.SPLIT_PLASTER

        LauncherSettings(
            wallpaperMode = wallpaperMode,
            wallpaperDim = obj.optDouble("wallpaperDim", 0.0).toFloat().coerceIn(0f, 0.7f),
            iconStyleMode = iconStyle,
            useIosStyleIcons = obj.optBoolean("useIosStyleIcons", true),
            tintHue = obj.optDouble("tintHue", 4.0).toFloat().coerceIn(0f, 360f),
            tintSaturation = obj.optDouble("tintSaturation", 0.72).toFloat().coerceIn(0f, 1f),
            largeIcons = obj.optBoolean("largeIcons", false),
            badgeStyle = badgeStyle,
            glassiness = obj.optDouble("glassiness", 0.28).toFloat().coerceIn(0.08f, 0.78f),
            blurIntensity = obj.optDouble("blurIntensity", 18.0).toFloat().coerceIn(0f, 32f),
            parallaxEnabled = obj.optBoolean("parallaxEnabled", true),
            useGpsWeather = obj.optBoolean("useGpsWeather", false)
        )
    } catch (_: Exception) {
        LauncherSettings()
    }

    private fun serializeSettings(s: LauncherSettings): JSONObject = JSONObject()
        .put("wallpaperMode", s.wallpaperMode.name)
        .put("wallpaperDim", s.wallpaperDim.toDouble())
        .put("iconStyleMode", s.iconStyleMode.name)
        .put("useIosStyleIcons", s.useIosStyleIcons)
        .put("tintHue", s.tintHue.toDouble())
        .put("tintSaturation", s.tintSaturation.toDouble())
        .put("largeIcons", s.largeIcons)
        .put("badgeStyle", s.badgeStyle.name)
        .put("glassiness", s.glassiness.toDouble())
        .put("blurIntensity", s.blurIntensity.toDouble())
        .put("parallaxEnabled", s.parallaxEnabled)
        .put("useGpsWeather", s.useGpsWeather)

    fun setSettings(settings: LauncherSettings) {
        prefs.edit().putString(KEY_SETTINGS, serializeSettings(settings).toString()).apply()
    }

    fun getQuickNote(): String =
        prefs.getString(KEY_QUICK_NOTE, "Tap to jot a quick note...") ?: ""

    fun setQuickNote(note: String) {
        prefs.edit().putString(KEY_QUICK_NOTE, note).apply()
    }

    fun exportBackupToUri(uri: Uri): Boolean {
        return try {
            val dockIds = getDockAppIds()
            val hiddenIds = getHiddenAppIds()
            val lockedIds = getLockedAppIds()
            val homePages = getHomePages()
            val homeItems = homePages.flatten()
            val glassConfig = getLiquidGlassConfig()

            val dockArr = JSONArray().also { arr -> dockIds.forEach { arr.put(it) } }
            val hiddenArr = JSONArray().also { arr -> hiddenIds.forEach { arr.put(it) } }
            val lockedArr = JSONArray().also { arr -> lockedIds.forEach { arr.put(it) } }

            val customIconsObj = JSONObject()
            getCustomIconPaths().forEach { (appId, path) ->
                val file = File(path)
                if (file.exists() && file.length() < 400_000L) {
                    val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    customIconsObj.put(appId, b64)
                }
            }

            val homePagesJson = JSONArray()
            val foldersArr = JSONArray()
            val pagesMirrorArr = JSONArray()
            homePages.forEach { page ->
                homePagesJson.put(serializeHomeItems(page))
                val pageTokens = JSONArray()
                page.forEach { item ->
                    when (item) {
                        is LauncherItem.App -> pageTokens.put(item.appId)
                        is LauncherItem.Folder -> {
                            pageTokens.put("folder:${item.id}")
                            foldersArr.put(
                                JSONObject()
                                    .put("id", item.id)
                                    .put("title", item.name)
                                    .put("packages", JSONArray().also { a -> item.appIds.forEach(a::put) })
                            )
                        }
                    }
                }
                pagesMirrorArr.put(pageTokens)
            }

            val root = JSONObject()
                .put("version", 6)
                .put("schemaVersion", LauncherBackupSnapshot.CURRENT_SCHEMA_VERSION)
                .put("exportedAtEpochMs", System.currentTimeMillis())
                .put("homePages", homePagesJson)
                .put("homeItems", serializeHomeItems(homeItems))
                .put("dockIds", dockArr)
                .put("hiddenAppIds", hiddenArr)
                .put("lockedAppIds", lockedArr)
                .put("settings", serializeSettings(getSettings()))
                .put("liquidGlassConfig", glassConfig.toJson())
                .put("quickNote", getQuickNote())
                .put("customIconsBase64", customIconsObj)
                .put("pages", pagesMirrorArr)
                .put("dockPackages", dockArr)
                .put("folders", foldersArr)
                .put("lockedPackages", lockedArr)
                .put("hiddenPackages", hiddenArr)

            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            true
        } catch (_: Exception) {
            false
        }
    }

    fun importBackupFromUri(uri: Uri): Boolean {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.use { inp ->
                inp.bufferedReader(Charsets.UTF_8).readText()
            } ?: return false

            val root = JSONObject(raw)
            val hasModern = root.has("homePages") || root.has("homeItems") || root.has("settings")
            val hasPackItems = root.has("pages") || root.has("dockPackages") || root.has("liquidGlassConfig")
            if (!hasModern && !hasPackItems) return false

            if (root.has("homePages")) {
                root.optJSONArray("homePages")?.let {
                    val parsed = parseHomePages(it.toString())
                    setHomePages(parsed.ifEmpty { listOf(emptyList()) })
                }
            } else if (root.has("pages")) {
                val decoded = LauncherBackupManager.decodeFromJson(raw).getOrNull()
                if (decoded != null) {
                    val folderMap = decoded.folders.associateBy { it.id }
                    val restoredPages = decoded.pages.map { pageTokens ->
                        pageTokens.mapNotNull { token ->
                            if (token.startsWith("folder:")) {
                                val f = folderMap[token.removePrefix("folder:")]
                                if (f != null && f.packages.isNotEmpty()) {
                                    LauncherItem.Folder(f.id, f.title, f.packages)
                                } else null
                            } else if (token.isNotBlank()) {
                                LauncherItem.App(token)
                            } else null
                        }
                    }
                    setHomePages(restoredPages.ifEmpty { listOf(emptyList()) })
                }
            } else if (root.has("homeItems")) {
                root.optJSONArray("homeItems")?.let {
                    setHomeItems(parseHomeItems(it.toString()))
                }
            }

            (root.optJSONArray("dockIds") ?: root.optJSONArray("dockPackages"))?.let { arr ->
                val ids = buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
                setDockAppIds(ids)
            }

            (root.optJSONArray("hiddenAppIds") ?: root.optJSONArray("hiddenPackages"))?.let { arr ->
                val ids = buildSet {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
                setHiddenAppIds(ids)
            }

            (root.optJSONArray("lockedAppIds") ?: root.optJSONArray("lockedPackages"))?.let { arr ->
                val ids = buildSet {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
                setLockedAppIds(ids)
            }

            root.optJSONObject("settings")?.let {
                setSettings(parseSettings(it.toString()))
            }

            root.optJSONObject("liquidGlassConfig")?.let {
                setLiquidGlassConfig(LiquidGlassConfig.fromJson(it))
            }

            if (root.has("quickNote")) {
                setQuickNote(root.optString("quickNote", ""))
            }

            root.optJSONObject("customIconsBase64")?.let { iconsObj ->
                val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
                val newMap = getCustomIconPaths().toMutableMap()
                iconsObj.keys().forEach { appId ->
                    val b64 = iconsObj.optString(appId)
                    if (b64.isNotBlank()) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        if (bytes.size < 450_000) {
                            val safeName = appId.hashCode().toUInt().toString(16) + ".png"
                            val outFile = File(dir, safeName)
                            FileOutputStream(outFile).use { it.write(bytes) }
                            newMap[appId] = outFile.absolutePath
                        }
                    }
                }
                val mapJson = JSONObject()
                newMap.forEach { (k, v) -> mapJson.put(k, v) }
                prefs.edit().putString(KEY_CUSTOM_ICONS, mapJson.toString()).apply()
            }
            markLayoutSeeded()
            true
        } catch (_: Exception) {
            false
        }
    }
}
