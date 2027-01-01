package com.example.ioslauncher.data

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.ui.icons.IosIconPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.math.roundToInt

class AppRepository(private val context: Context) {

    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val clockTickFlow = MutableStateFlow(IosIconPack.currentTimeKey())

    fun clearIconCache() {
        iconCache.clear()
    }

    fun refreshDynamicClock() {
        val next = IosIconPack.currentTimeKey()
        if (clockTickFlow.value != next) {
            clockTickFlow.value = next
        }
    }

    fun observeInstalledApps(
        effectiveStyle: IconStyleMode,
        tintHue: Float,
        tintSaturation: Float,
        customIconPaths: Map<String, String>,
        useIosStyleIcons: Boolean = true
    ): Flow<List<AppItem>> = callbackFlow {
        val hueBucket = (tintHue / 2f).roundToInt()
        val satBucket = (tintSaturation * 20f).roundToInt()

        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
                trySend(loadApps(effectiveStyle, tintHue, tintSaturation, hueBucket, satBucket, customIconPaths, useIosStyleIcons, clockTickFlow.value))
            }
            override fun onPackageAdded(packageName: String?, user: UserHandle?) {
                trySend(loadApps(effectiveStyle, tintHue, tintSaturation, hueBucket, satBucket, customIconPaths, useIosStyleIcons, clockTickFlow.value))
            }
            override fun onPackageChanged(packageName: String?, user: UserHandle?) {
                trySend(loadApps(effectiveStyle, tintHue, tintSaturation, hueBucket, satBucket, customIconPaths, useIosStyleIcons, clockTickFlow.value))
            }
            override fun onPackagesAvailable(
                packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean
            ) {
                trySend(loadApps(effectiveStyle, tintHue, tintSaturation, hueBucket, satBucket, customIconPaths, useIosStyleIcons, clockTickFlow.value))
            }
            override fun onPackagesUnavailable(
                packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean
            ) {
                trySend(loadApps(effectiveStyle, tintHue, tintSaturation, hueBucket, satBucket, customIconPaths, useIosStyleIcons, clockTickFlow.value))
            }
        }

        launcherApps.registerCallback(callback)
        val tickJob = launch {
            clockTickFlow.collect { timeKey ->
                trySend(loadApps(effectiveStyle, tintHue, tintSaturation, hueBucket, satBucket, customIconPaths, useIosStyleIcons, timeKey))
            }
        }
        awaitClose {
            tickJob.cancel()
            launcherApps.unregisterCallback(callback)
        }
    }.flowOn(Dispatchers.IO)

    private fun loadApps(
        effectiveStyle: IconStyleMode,
        tintHue: Float,
        tintSaturation: Float,
        hueBucket: Int,
        satBucket: Int,
        customIconPaths: Map<String, String>,
        useIosStyleIcons: Boolean,
        timeKey: String
    ): List<AppItem> {
        val currentUser = Process.myUserHandle()
        val activities: List<LauncherActivityInfo> =
            launcherApps.getActivityList(null, currentUser)

        return activities
            .filter { it.applicationInfo.packageName != context.packageName }
            .map { info ->
                val id = info.componentName.flattenToShortString()
                val pkg = info.applicationInfo.packageName
                val lbl = info.label.toString()
                val customPath = customIconPaths[id]
                val dynamicSuffix = if (useIosStyleIcons && IosIconPack.isDynamicIcon(pkg, lbl)) "|$timeKey" else ""
                val cacheKey = "$id|${effectiveStyle.name}|$hueBucket|$satBucket|$useIosStyleIcons|$customPath$dynamicSuffix"
                val iconBitmap = iconCache[cacheKey] ?: run {
                    val custom = customPath?.let { loadCustomIconBitmap(it) }
                    val rawDrawable = info.getIcon(0) ?: context.packageManager.defaultActivityIcon
                    val rendered = custom ?: IosIconPack.renderAppIcon(
                        packageName = pkg,
                        label = lbl,
                        drawable = rawDrawable,
                        style = effectiveStyle,
                        tintHue = tintHue,
                        tintSaturation = tintSaturation,
                        useIosIcons = useIosStyleIcons,
                        sizePx = 256
                    )
                    rendered.asImageBitmap().also { iconCache[cacheKey] = it }
                }
                AppItem(
                    id = id,
                    label = lbl,
                    packageName = pkg,
                    componentName = info.componentName,
                    userHandle = info.user,
                    icon = iconBitmap,
                    categoryName = mapCategory(info.applicationInfo.category)
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun loadCustomIconBitmap(path: String): Bitmap? = try {
        val file = File(path)
        if (!file.exists()) null else BitmapFactory.decodeFile(file.absolutePath)
    } catch (_: Exception) {
        null
    }

    fun saveCustomIcon(appId: String, uri: Uri): String? = try {
        val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
        val safeName = appId.hashCode().toUInt().toString(16) + ".png"
        val outFile = File(dir, safeName)

        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        val side = min(raw.width, raw.height)
        val square = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, 192, 192, true)
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        iconCache.clear()
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }

    fun saveCustomWallpaper(uri: Uri): String? = try {
        val outFile = File(context.filesDir, "custom_wallpaper.jpg")
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val maxDim = 1920
        var sample = 1
        while (boundsOpts.outWidth / sample > maxDim || boundsOpts.outHeight / sample > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }

    fun sampleWallpaperHue(wallpaperPath: String?): Float {
        if (wallpaperPath.isNullOrBlank()) return 4f
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
            val bmp = BitmapFactory.decodeFile(wallpaperPath, opts) ?: return 4f
            var bestSat = -1f
            var bestHue = 210f
            val hsv = FloatArray(3)
            val stepX = (bmp.width / 16).coerceAtLeast(1)
            val stepY = (bmp.height / 16).coerceAtLeast(1)
            var y = 0
            while (y < bmp.height) {
                var x = 0
                while (x < bmp.width) {
                    val px = bmp.getPixel(x, y)
                    Color.colorToHSV(px, hsv)
                    if (hsv[2] in 0.25f..0.95f && hsv[1] > bestSat) {
                        bestSat = hsv[1]
                        bestHue = hsv[0]
                    }
                    x += stepX
                }
                y += stepY
            }
            bmp.recycle()
            bestHue
        } catch (_: Exception) {
            4f
        }
    }

    fun deleteAllCustomIconFiles() {
        try {
            File(context.filesDir, "custom_icons").deleteRecursively()
        } catch (_: Exception) { }
        iconCache.clear()
    }

    private fun renderIcon(
        drawable: Drawable,
        style: IconStyleMode,
        tintHue: Float,
        tintSaturation: Float,
        sizePx: Int = 160
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        when (style) {
            IconStyleMode.LIGHT, IconStyleMode.AUTO -> {
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(canvas)
                return bitmap
            }

            IconStyleMode.DARK -> {
                drawBaseGradient(canvas, sizePx, Color.rgb(44, 44, 48), Color.rgb(20, 20, 23))
                drawForegroundLayer(canvas, drawable, sizePx, paint = null)
                return bitmap
            }

            IconStyleMode.CLEAR -> {
                drawBaseGradient(canvas, sizePx, Color.argb(122, 255, 255, 255), Color.argb(46, 200, 205, 220))
                val monoMatrix = ColorMatrix().apply { setSaturation(0f) }
                val bright = ColorMatrix(floatArrayOf(
                    1.08f, 0f, 0f, 0f, 22f,
                    0f, 1.08f, 0f, 0f, 22f,
                    0f, 0f, 1.08f, 0f, 22f,
                    0f, 0f, 0f, 0.92f, 0f
                ))
                monoMatrix.postConcat(bright)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(monoMatrix)
                }
                drawForegroundLayer(canvas, drawable, sizePx, paint)
                return bitmap
            }

            IconStyleMode.TINTED -> {
                val targetColor = Color.HSVToColor(floatArrayOf(tintHue, tintSaturation.coerceIn(0.1f, 1f), 1f))
                val tr = Color.red(targetColor) / 255f
                val tg = Color.green(targetColor) / 255f
                val tb = Color.blue(targetColor) / 255f

                val topBg = Color.rgb(
                    (18 + (tr * 30).toInt()).coerceAtMost(72),
                    (18 + (tg * 30).toInt()).coerceAtMost(72),
                    (20 + (tb * 30).toInt()).coerceAtMost(76)
                )
                drawBaseGradient(canvas, sizePx, topBg, Color.rgb(12, 12, 14))

                val tintMatrix = ColorMatrix(floatArrayOf(
                    0.299f * tr * 1.15f, 0.587f * tr * 1.15f, 0.114f * tr * 1.15f, 0f, 10f * tr,
                    0.299f * tg * 1.15f, 0.587f * tg * 1.15f, 0.114f * tg * 1.15f, 0f, 10f * tg,
                    0.299f * tb * 1.15f, 0.587f * tb * 1.15f, 0.114f * tb * 1.15f, 0f, 10f * tb,
                    0f, 0f, 0f, 1f, 0f
                ))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(tintMatrix)
                }
                drawForegroundLayer(canvas, drawable, sizePx, paint)
                return bitmap
            }
        }
    }

    private fun drawBaseGradient(canvas: Canvas, sizePx: Int, topColor: Int, bottomColor: Int) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, sizePx.toFloat(),
                topColor, bottomColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), bgPaint)
    }

    private fun drawForegroundLayer(canvas: Canvas, drawable: Drawable, sizePx: Int, paint: Paint?) {
        val raw = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(raw)
        if (drawable is AdaptiveIconDrawable && drawable.foreground != null) {
            val fg = drawable.foreground
            val inset = -(sizePx * 0.17f).roundToInt()
            fg.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            fg.draw(rawCanvas)
            canvas.drawBitmap(raw, 0f, 0f, paint)
        } else {
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(rawCanvas)
            val pad = sizePx * 0.10f
            canvas.drawBitmap(raw, null, RectF(pad, pad, sizePx - pad, sizePx - pad), paint)
        }
        raw.recycle()
    }

    fun launchApp(app: AppItem, anchorView: View? = null, sourceBounds: Rect? = null) {
        val optionsBundle = if (anchorView != null && sourceBounds != null) {
            try {
                val loc = IntArray(2)
                anchorView.getLocationInWindow(loc)
                val x = (sourceBounds.left - loc[0]).roundToInt().coerceAtLeast(0)
                val y = (sourceBounds.top - loc[1]).roundToInt().coerceAtLeast(0)
                val w = sourceBounds.width.roundToInt().coerceAtLeast(1)
                val h = sourceBounds.height.roundToInt().coerceAtLeast(1)
                ActivityOptions.makeScaleUpAnimation(anchorView, x, y, w, h).toBundle()
            } catch (_: Exception) {
                null
            }
        } else null
        launcherApps.startMainActivity(app.componentName, app.userHandle, null, optionsBundle)
    }

    fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    fun getAppShortcuts(app: AppItem): List<ShortcutInfo> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return emptyList()
        return try {
            val query = LauncherApps.ShortcutQuery().apply {
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
                setPackage(app.packageName)
            }
            launcherApps.getShortcuts(query, app.userHandle)?.take(4) ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    fun launchShortcut(shortcut: ShortcutInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            launcherApps.startShortcut(shortcut, null, null)
        }
    }

    fun openAppInfo(app: AppItem) {
        launcherApps.startAppDetailsActivity(app.componentName, app.userHandle, null, null)
    }

    private fun mapCategory(category: Int): String = when (category) {
        ApplicationInfo.CATEGORY_SOCIAL -> "Social"
        ApplicationInfo.CATEGORY_GAME -> "Games"
        ApplicationInfo.CATEGORY_AUDIO,
        ApplicationInfo.CATEGORY_VIDEO,
        ApplicationInfo.CATEGORY_IMAGE -> "Entertainment"
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
        ApplicationInfo.CATEGORY_MAPS -> "Travel"
        ApplicationInfo.CATEGORY_NEWS -> "Reading"
        else -> "Utilities"
    }
}
