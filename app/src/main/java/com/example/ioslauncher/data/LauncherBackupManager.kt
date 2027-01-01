package com.example.ioslauncher.data

import android.content.Context
import android.net.Uri
import com.example.ioslauncher.ui.glass.LiquidGlassConfig
import org.json.JSONArray
import org.json.JSONObject

data class FolderBackupModel(
    val id: String,
    val title: String,
    val packages: List<String>
)

data class LauncherBackupSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val pages: List<List<String>>,              // Home grid pages (item keys: appId/pkg or "folder:<id>")
    val dockPackages: List<String>,             // Bottom dock slots (up to 4)
    val folders: List<FolderBackupModel>,
    val lockedPackages: Set<String>,
    val hiddenPackages: Set<String>,
    val liquidGlassConfig: LiquidGlassConfig
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 6
    }
}

sealed interface BackupResult {
    data class Success(val message: String) : BackupResult
    data class Failure(val reason: String) : BackupResult
}

object LauncherBackupManager {

    fun encodeToJson(snapshot: LauncherBackupSnapshot): String {
        val root = JSONObject().apply {
            put("schemaVersion", snapshot.schemaVersion)
            put("exportedAtEpochMs", snapshot.exportedAtEpochMs)
            put("pages", JSONArray().apply {
                snapshot.pages.forEach { page ->
                    put(JSONArray().apply { page.forEach(::put) })
                }
            })
            put("dockPackages", JSONArray().apply { snapshot.dockPackages.forEach(::put) })
            put("folders", JSONArray().apply {
                snapshot.folders.forEach { folder ->
                    put(JSONObject().apply {
                        put("id", folder.id)
                        put("title", folder.title)
                        put("packages", JSONArray().apply { folder.packages.forEach(::put) })
                    })
                }
            })
            put("lockedPackages", JSONArray().apply { snapshot.lockedPackages.forEach(::put) })
            put("hiddenPackages", JSONArray().apply { snapshot.hiddenPackages.forEach(::put) })
            put("liquidGlassConfig", snapshot.liquidGlassConfig.toJson())
        }
        return root.toString(2)
    }

    fun decodeFromJson(rawJson: String): Result<LauncherBackupSnapshot> = runCatching {
        val root = JSONObject(rawJson)
        val version = when {
            root.has("schemaVersion") -> root.optInt("schemaVersion", 5)
            root.has("version") -> root.optInt("version", 5)
            else -> 5
        }
        require(version in 1..LauncherBackupSnapshot.CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schema version: $version"
        }

        val foldersList = mutableListOf<FolderBackupModel>()
        val pages: List<List<String>> = if (root.has("pages")) {
            val pagesJson = root.optJSONArray("pages") ?: JSONArray()
            List(pagesJson.length()) { idx ->
                val arr = pagesJson.optJSONArray(idx) ?: JSONArray()
                List(arr.length()) { j -> arr.optString(j) }.filter { it.isNotBlank() }
            }
        } else {
            val homeItemsArr = root.optJSONArray("homeItems") ?: JSONArray()
            val singlePage = buildList {
                for (i in 0 until homeItemsArr.length()) {
                    val obj = homeItemsArr.optJSONObject(i) ?: continue
                    when (obj.optString("type")) {
                        "app" -> {
                            val id = obj.optString("appId")
                            if (id.isNotBlank()) add(id)
                        }
                        "folder" -> {
                            val fid = obj.optString("id")
                            val name = obj.optString("name", "Folder")
                            val idsArr = obj.optJSONArray("appIds") ?: JSONArray()
                            val ids = List(idsArr.length()) { j -> idsArr.optString(j) }.filter { it.isNotBlank() }
                            if (fid.isNotBlank() && ids.isNotEmpty()) {
                                foldersList.add(FolderBackupModel(fid, name, ids))
                                add("folder:$fid")
                            }
                        }
                    }
                }
            }
            listOf(singlePage)
        }

        val dockJson = root.optJSONArray("dockPackages") ?: root.optJSONArray("dockIds") ?: JSONArray()
        val dock = List(dockJson.length()) { dockJson.optString(it) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)

        val folders = if (root.has("folders")) {
            val foldersJson = root.optJSONArray("folders") ?: JSONArray()
            List(foldersJson.length()) { i ->
                val obj = foldersJson.getJSONObject(i)
                val pkgsArr = obj.optJSONArray("packages") ?: JSONArray()
                FolderBackupModel(
                    id = obj.getString("id"),
                    title = obj.optString("title", "Folder"),
                    packages = List(pkgsArr.length()) { pkgsArr.optString(it) }.filter { it.isNotBlank() }
                )
            }
        } else foldersList

        val lockedJson = root.optJSONArray("lockedPackages") ?: root.optJSONArray("lockedAppIds") ?: JSONArray()
        val locked = (0 until lockedJson.length()).map { lockedJson.optString(it) }.filter { it.isNotBlank() }.toSet()

        val hiddenJson = root.optJSONArray("hiddenPackages") ?: root.optJSONArray("hiddenAppIds") ?: JSONArray()
        val hidden = (0 until hiddenJson.length()).map { hiddenJson.optString(it) }.filter { it.isNotBlank() }.toSet()

        val glassConfig = LiquidGlassConfig.fromJson(root.optJSONObject("liquidGlassConfig"))

        LauncherBackupSnapshot(
            schemaVersion = version,
            exportedAtEpochMs = root.optLong("exportedAtEpochMs", System.currentTimeMillis()),
            pages = pages,
            dockPackages = dock,
            folders = folders,
            lockedPackages = locked,
            hiddenPackages = hidden,
            liquidGlassConfig = glassConfig
        )
    }

    fun exportToUri(context: Context, uri: Uri, snapshot: LauncherBackupSnapshot): BackupResult {
        return runCatching {
            val payload = encodeToJson(snapshot)
            context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file stream")
            BackupResult.Success("Backup exported (${snapshot.pages.size} pages, ${snapshot.folders.size} folders)")
        }.getOrElse { BackupResult.Failure(it.message ?: "Export failed") }
    }

    fun importFromUri(context: Context, uri: Uri): Result<LauncherBackupSnapshot> {
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            } ?: error("Unable to read backup file")
            decodeFromJson(raw).getOrThrow()
        }
    }
}
