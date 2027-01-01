package com.example.ioslauncher.ui.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.example.ioslauncher.model.IconStyleMode
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

object IosIconPack {

    private enum class IosGlyph {
        PHONE, MESSAGES, CAMERA, PHOTOS, SAFARI, SETTINGS, CLOCK, CALENDAR,
        MAIL, MAPS, WEATHER, CALCULATOR, NOTES, MUSIC, SPOTIFY, APP_STORE,
        CONTACTS, FILES, WHATSAPP, INSTAGRAM, YOUTUBE, TELEGRAM, TWITTER_X,
        SNAPCHAT, FACEBOOK, NETFLIX, DRIVE, RECORDER, REMINDERS, WALLET,
        BOOKS, HEALTH, PODCASTS, FACETIME, GITHUB, FOCUS
    }

    fun currentTimeKey(): String {
        val cal = Calendar.getInstance()
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}-${cal.get(Calendar.DAY_OF_MONTH)}-${cal.get(Calendar.HOUR_OF_DAY)}-${cal.get(Calendar.MINUTE)}"
    }

    fun isDynamicIcon(packageName: String, label: String): Boolean {
        val g = resolveGlyph(packageName, label)
        return g == IosGlyph.CLOCK || g == IosGlyph.CALENDAR
    }

    fun renderAppIcon(
        packageName: String,
        label: String,
        drawable: Drawable,
        style: IconStyleMode,
        tintHue: Float,
        tintSaturation: Float,
        useIosIcons: Boolean = true,
        sizePx: Int = 256
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        val s = sizePx.toFloat()

        if (!useIosIcons) {
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(outCanvas)
            return out
        }

        val content = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(content)
        val glyph = resolveGlyph(packageName, label)

        val isDark = style == IconStyleMode.DARK
        val isLightLike = style == IconStyleMode.LIGHT || style == IconStyleMode.AUTO

        if (glyph != null) {
            if (isLightLike || isDark) {
                drawCuratedIosIcon(c, s, glyph, darkMode = isDark)
                if (isDark) drawDarkRim(c, s) else drawGlossOverlay(c, s, 0.14f)
            } else {
                val raw = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                drawCuratedIosIcon(Canvas(raw), s, glyph, darkMode = false)
                applyGlassOrTintSurface(c, s, raw, style, tintHue, tintSaturation)
                raw.recycle()
            }
        } else {
            renderSmartFallback(c, sizePx, drawable, style, tintHue, tintSaturation)
        }

        // Clip cleanly with anti-aliased continuous iOS superellipse squircle
        val layer = outCanvas.saveLayer(0f, 0f, s, s, null)
        outCanvas.drawBitmap(content, 0f, 0f, null)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            color = Color.BLACK
        }
        outCanvas.drawPath(createSquirclePath(s, 4.6f), maskPaint)
        outCanvas.restoreToCount(layer)
        content.recycle()
        return out
    }

    private fun createSquirclePath(size: Float, exponent: Float = 4.6f): Path {
        val path = Path()
        val rx = size * 0.5f
        val ry = size * 0.5f
        val p = 2f / exponent
        val steps = 96
        for (i in 0..steps) {
            val theta = (2.0 * PI * i) / steps
            val ct = cos(theta).toFloat()
            val st = sin(theta).toFloat()
            val x = rx + rx * sign(ct) * abs(ct).pow(p)
            val y = ry + ry * sign(st) * abs(st).pow(p)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun resolveGlyph(pkgRaw: String, labelRaw: String): IosGlyph? {
        val pkg = pkgRaw.lowercase(Locale.ROOT)
        val lbl = labelRaw.trim().lowercase(Locale.ROOT)

        fun hasPkg(vararg keys: String) = keys.any { pkg.contains(it) }
        fun isLbl(vararg keys: String) = keys.any { lbl == it || lbl.startsWith("$it ") }

        return when {
            hasPkg("idialer", "dialer", "telecom", "incallui") || isLbl("phone", "dialer") -> IosGlyph.PHONE
            hasPkg("whatsapp") || isLbl("whatsapp") -> IosGlyph.WHATSAPP
            hasPkg("instagram") || isLbl("instagram") -> IosGlyph.INSTAGRAM
            hasPkg("youtube.music", "music.youtube", "apple.android.music", "musicplayer", "musicolet", "oplus.music", "coloros.music", "heytap.music", "sec.android.app.music") || isLbl("music", "yt music", "apple music") -> IosGlyph.MUSIC
            hasPkg("spotify") || isLbl("spotify") -> IosGlyph.SPOTIFY
            hasPkg("google.android.youtube") || isLbl("youtube") -> IosGlyph.YOUTUBE
            hasPkg("telegram", "org.thunderdog") || isLbl("telegram") -> IosGlyph.TELEGRAM
            hasPkg("twitter") || isLbl("x", "twitter") -> IosGlyph.TWITTER_X
            hasPkg("snapchat") || isLbl("snapchat") -> IosGlyph.SNAPCHAT
            hasPkg("facebook.katana") || isLbl("facebook") -> IosGlyph.FACEBOOK
            hasPkg("netflix") || isLbl("netflix") -> IosGlyph.NETFLIX
            hasPkg("apps.messaging", "android.mms", "oplus.mms", "messaging", "sms") || isLbl("messages", "messaging", "sms") -> IosGlyph.MESSAGES
            hasPkg("camera", "oplus.camera", "oneplus.camera", "googlecamera") || isLbl("camera") -> IosGlyph.CAMERA
            hasPkg("apps.photos", "gallery", "oplus.gallery", "oneplus.gallery", "coloros.gallery") || isLbl("photos", "gallery") -> IosGlyph.PHOTOS
            hasPkg("android.chrome", "heytap.browser", "coloros.browser", "oplus.browser", "emmx", "brave.browser", "mozilla.firefox", "opera.browser", "safari") || isLbl("chrome", "browser", "safari", "brave", "firefox", "edge") -> IosGlyph.SAFARI
            hasPkg("android.settings") || isLbl("settings") -> IosGlyph.SETTINGS
            hasPkg("deskclock", "alarmclock", "oplus.alarmclock", "coloros.alarmclock", "sec.android.app.clockpackage") || isLbl("clock", "alarms") -> IosGlyph.CLOCK
            hasPkg("android.calendar", "oplus.calendar", "coloros.calendar", "samsung.android.calendar") || isLbl("calendar") -> IosGlyph.CALENDAR
            hasPkg("android.gm", "office.outlook", "yahoo.mobile.client.android.mail", "email", "mail") || isLbl("gmail", "mail", "email", "outlook") -> IosGlyph.MAIL
            hasPkg("apps.maps", "waze", "apple.maps") || isLbl("maps", "google maps") -> IosGlyph.MAPS
            hasPkg("weather", "accuweather", "oplus.weather", "coloros.weather") || isLbl("weather") -> IosGlyph.WEATHER
            hasPkg("calculator", "oplus.calculator", "coloros.calculator") || isLbl("calculator") -> IosGlyph.CALCULATOR
            hasPkg("android.keep", "colornote", "oplus.note", "coloros.note", "notes", "notion.id") || isLbl("notes", "keep", "keep notes", "notion") -> IosGlyph.NOTES
            hasPkg("android.vending", "heytap.market", "oplus.market", "sec.android.app.samsungapps") || isLbl("play store", "app store", "app market", "galaxy store") -> IosGlyph.APP_STORE
            hasPkg("android.contacts", "oplus.contacts") || isLbl("contacts") -> IosGlyph.CONTACTS
            hasPkg("apps.nbu.files", "documentsui", "filemanager", "coloros.filemanager", "oplus.filemanager", "solidexplorer") || isLbl("files", "file manager", "my files") -> IosGlyph.FILES
            hasPkg("apps.docs", "skydrive", "dropbox") || isLbl("drive", "google drive", "onedrive", "icloud") -> IosGlyph.DRIVE
            hasPkg("soundrecorder", "voicerecorder", "oplus.soundrecorder", "coloros.soundrecorder", "apps.recorder") || isLbl("recorder", "voice memos", "sound recorder") -> IosGlyph.RECORDER
            hasPkg("apps.tasks", "todoist", "ticktick", "reminders") || isLbl("reminders", "tasks", "to do") -> IosGlyph.REMINDERS
            hasPkg("apps.walletnfcrel", "paisa.user", "phonepe", "paytm", "bhim", "amazon.mshop.android.shopping.pay", "cred") || isLbl("wallet", "gpay", "google pay", "phonepe", "paytm", "bhim") -> IosGlyph.WALLET
            hasPkg("apps.books", "kindle", "adobe.reader", "folio", "pdf") || isLbl("books", "kindle", "play books", "folio pdf") -> IosGlyph.BOOKS
            hasPkg("apps.fitness", "health", "shealth", "strava") || isLbl("health", "fit", "google fit") -> IosGlyph.HEALTH
            hasPkg("podcasts", "pocketcasts", "antenna") || isLbl("podcasts") -> IosGlyph.PODCASTS
            hasPkg("apps.tachyon", "apps.meetings", "zoom.videomeetings", "facetime") || isLbl("meet", "google meet", "zoom", "facetime") -> IosGlyph.FACETIME
            hasPkg("github.android") || isLbl("github") -> IosGlyph.GITHUB
            hasPkg("focusblock", "wellbeing", "blockit") || isLbl("focusblock", "digital wellbeing") -> IosGlyph.FOCUS
            else -> null
        }
    }

    private fun drawVerticalGradient(c: Canvas, s: Float, top: Int, bottom: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, s, top, bottom, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, s, s, p)
    }

    private fun drawDarkBase(c: Canvas, s: Float) {
        drawVerticalGradient(c, s, Color.rgb(42, 42, 46), Color.rgb(16, 16, 19))
    }

    private fun drawDarkRim(c: Canvas, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.014f
            shader = LinearGradient(
                0f, 0f, 0f, s,
                Color.argb(65, 255, 255, 255),
                Color.argb(18, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(createSquirclePath(s, 4.6f), p)
    }

    private fun drawGlossOverlay(c: Canvas, s: Float, strength: Float) {
        val a = (255 * strength).roundToInt().coerceIn(0, 90)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, s * 0.52f,
                Color.argb(a, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, s, s * 0.52f, p)
    }

    private fun applyGlassOrTintSurface(
        c: Canvas,
        s: Float,
        src: Bitmap,
        style: IconStyleMode,
        tintHue: Float,
        tintSaturation: Float
    ) {
        if (style == IconStyleMode.CLEAR) {
            drawVerticalGradient(c, s, Color.argb(132, 255, 255, 255), Color.argb(46, 202, 212, 228))
            val mono = ColorMatrix().apply { setSaturation(0f) }
            mono.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.10f, 0f, 0f, 0f, 24f,
                        0f, 1.10f, 0f, 0f, 24f,
                        0f, 0f, 1.10f, 0f, 24f,
                        0f, 0f, 0f, 0.90f, 0f
                    )
                )
            )
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(mono)
            }
            c.drawBitmap(src, 0f, 0f, p)
            drawGlossOverlay(c, s, 0.22f)
        } else {
            val target = Color.HSVToColor(floatArrayOf(tintHue, tintSaturation.coerceIn(0.15f, 1f), 1f))
            val tr = Color.red(target) / 255f
            val tg = Color.green(target) / 255f
            val tb = Color.blue(target) / 255f
            drawVerticalGradient(
                c, s,
                Color.rgb(
                    (20 + tr * 34).toInt().coerceAtMost(84),
                    (20 + tg * 34).toInt().coerceAtMost(84),
                    (22 + tb * 34).toInt().coerceAtMost(88)
                ),
                Color.rgb(12, 12, 15)
            )
            val tint = ColorMatrix(
                floatArrayOf(
                    0.299f * tr * 1.25f, 0.587f * tr * 1.25f, 0.114f * tr * 1.25f, 0f, 12f * tr,
                    0.299f * tg * 1.25f, 0.587f * tg * 1.25f, 0.114f * tg * 1.25f, 0f, 12f * tg,
                    0.299f * tb * 1.25f, 0.587f * tb * 1.25f, 0.114f * tb * 1.25f, 0f, 12f * tb,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(tint)
            }
            c.drawBitmap(src, 0f, 0f, p)
            drawDarkRim(c, s)
        }
    }

    private fun drawCuratedIosIcon(c: Canvas, s: Float, glyph: IosGlyph, darkMode: Boolean) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        when (glyph) {
            IosGlyph.PHONE -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(103, 240, 124), Color.rgb(31, 194, 67))
                fill.color = if (darkMode) Color.rgb(48, 219, 91) else Color.WHITE
                val p = Path().apply {
                    moveTo(s * 0.25f, s * 0.36f)
                    cubicTo(s * 0.23f, s * 0.24f, s * 0.36f, s * 0.20f, s * 0.41f, s * 0.27f)
                    lineTo(s * 0.44f, s * 0.35f)
                    cubicTo(s * 0.45f, s * 0.39f, s * 0.39f, s * 0.42f, s * 0.39f, s * 0.45f)
                    cubicTo(s * 0.42f, s * 0.54f, s * 0.49f, s * 0.61f, s * 0.58f, s * 0.63f)
                    cubicTo(s * 0.61f, s * 0.63f, s * 0.64f, s * 0.57f, s * 0.68f, s * 0.58f)
                    lineTo(s * 0.76f, s * 0.61f)
                    cubicTo(s * 0.83f, s * 0.66f, s * 0.79f, s * 0.79f, s * 0.67f, s * 0.78f)
                    cubicTo(s * 0.46f, s * 0.76f, s * 0.27f, s * 0.57f, s * 0.25f, s * 0.36f)
                    close()
                }
                c.drawPath(p, fill)
            }

            IosGlyph.MESSAGES -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(103, 240, 124), Color.rgb(28, 192, 65))
                fill.color = if (darkMode) Color.rgb(48, 219, 91) else Color.WHITE
                c.drawOval(RectF(s * 0.17f, s * 0.22f, s * 0.83f, s * 0.74f), fill)
                val tail = Path().apply {
                    moveTo(s * 0.34f, s * 0.68f)
                    lineTo(s * 0.23f, s * 0.79f)
                    lineTo(s * 0.46f, s * 0.71f)
                    close()
                }
                c.drawPath(tail, fill)
            }

            IosGlyph.CAMERA -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(228, 230, 235), Color.rgb(154, 158, 166))
                fill.color = if (darkMode) Color.rgb(142, 142, 148) else Color.rgb(34, 34, 38)
                val body = Path().apply {
                    addRoundRect(RectF(s * 0.14f, s * 0.31f, s * 0.86f, s * 0.76f), s * 0.08f, s * 0.08f, Path.Direction.CW)
                    moveTo(s * 0.34f, s * 0.31f)
                    lineTo(s * 0.39f, s * 0.23f)
                    lineTo(s * 0.61f, s * 0.23f)
                    lineTo(s * 0.66f, s * 0.31f)
                    close()
                }
                c.drawPath(body, fill)
                fill.color = Color.rgb(255, 214, 10)
                c.drawCircle(s * 0.75f, s * 0.40f, s * 0.025f, fill)
                fill.color = if (darkMode) Color.rgb(28, 28, 32) else Color.rgb(198, 200, 206)
                c.drawCircle(s * 0.50f, s * 0.54f, s * 0.155f, fill)
                fill.shader = RadialGradient(s * 0.46f, s * 0.50f, s * 0.14f, Color.rgb(70, 128, 235), Color.rgb(16, 22, 36), Shader.TileMode.CLAMP)
                c.drawCircle(s * 0.50f, s * 0.54f, s * 0.12f, fill)
                fill.shader = null
                fill.color = Color.argb(170, 255, 255, 255)
                c.drawCircle(s * 0.46f, s * 0.50f, s * 0.03f, fill)
            }

            IosGlyph.PHOTOS -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                val colors = intArrayOf(
                    Color.argb(215, 255, 149, 0),
                    Color.argb(215, 255, 204, 0),
                    Color.argb(215, 120, 215, 58),
                    Color.argb(215, 48, 209, 148),
                    Color.argb(215, 50, 173, 230),
                    Color.argb(215, 88, 86, 214),
                    Color.argb(215, 175, 82, 222),
                    Color.argb(215, 255, 55, 95)
                )
                for (i in 0 until 8) {
                    c.save()
                    c.rotate(i * 45f, s * 0.5f, s * 0.5f)
                    fill.color = colors[i]
                    c.drawRoundRect(RectF(s * 0.415f, s * 0.16f, s * 0.585f, s * 0.46f), s * 0.085f, s * 0.085f, fill)
                    c.restore()
                }
            }

            IosGlyph.SAFARI -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                fill.shader = RadialGradient(s * 0.5f, s * 0.42f, s * 0.42f, Color.rgb(66, 204, 255), Color.rgb(12, 106, 236), Shader.TileMode.CLAMP)
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.39f, fill)
                fill.shader = null
                val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 255, 255, 255); strokeWidth = s * 0.011f; strokeCap = Paint.Cap.ROUND }
                for (i in 0 until 36) {
                    val ang = Math.toRadians(i * 10.0)
                    val r0 = if (i % 3 == 0) s * 0.295f else s * 0.33f
                    val r1 = s * 0.365f
                    c.drawLine(
                        (s * 0.5f + cos(ang) * r0).toFloat(), (s * 0.5f + sin(ang) * r0).toFloat(),
                        (s * 0.5f + cos(ang) * r1).toFloat(), (s * 0.5f + sin(ang) * r1).toFloat(), tick
                    )
                }
                c.save()
                c.rotate(42f, s * 0.5f, s * 0.5f)
                fill.color = Color.rgb(255, 59, 48)
                c.drawPath(Path().apply { moveTo(s * 0.5f, s * 0.19f); lineTo(s * 0.445f, s * 0.5f); lineTo(s * 0.555f, s * 0.5f); close() }, fill)
                fill.color = Color.WHITE
                c.drawPath(Path().apply { moveTo(s * 0.5f, s * 0.81f); lineTo(s * 0.445f, s * 0.5f); lineTo(s * 0.555f, s * 0.5f); close() }, fill)
                c.restore()
            }

            IosGlyph.SETTINGS -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(214, 218, 224), Color.rgb(138, 144, 152))
                val gearColor = if (darkMode) Color.rgb(176, 180, 188) else Color.rgb(52, 54, 60)
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gearColor; style = Paint.Style.STROKE; strokeWidth = s * 0.085f }
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.27f, ringPaint)
                fill.color = gearColor
                for (i in 0 until 12) {
                    c.save()
                    c.rotate(i * 30f, s * 0.5f, s * 0.5f)
                    c.drawRoundRect(RectF(s * 0.46f, s * 0.13f, s * 0.54f, s * 0.24f), s * 0.02f, s * 0.02f, fill)
                    c.restore()
                }
                ringPaint.strokeWidth = s * 0.045f
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.115f, ringPaint)
                val spokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gearColor; strokeWidth = s * 0.042f }
                for (i in 0 until 3) {
                    c.save()
                    c.rotate(i * 120f, s * 0.5f, s * 0.5f)
                    c.drawLine(s * 0.5f, s * 0.5f, s * 0.5f, s * 0.24f, spokePaint)
                    c.restore()
                }
            }

            IosGlyph.CLOCK -> {
                drawDarkBase(c, s)
                fill.color = if (darkMode) Color.rgb(28, 28, 32) else Color.WHITE
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.39f, fill)
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (darkMode) Color.WHITE else Color.rgb(20, 20, 24)
                    textSize = s * 0.095f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                }
                for (h in 1..12) {
                    val ang = Math.toRadians(h * 30.0 - 90.0)
                    val tx = (s * 0.5f + cos(ang) * s * 0.295f).toFloat()
                    val ty = (s * 0.5f + sin(ang) * s * 0.295f).toFloat() + s * 0.033f
                    c.drawText(h.toString(), tx, ty, textPaint)
                }
                val cal = Calendar.getInstance()
                val minVal = cal.get(Calendar.MINUTE)
                val hrVal = cal.get(Calendar.HOUR) + minVal / 60f
                val secVal = cal.get(Calendar.SECOND)
                val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (darkMode) Color.WHITE else Color.rgb(24, 24, 28); strokeCap = Paint.Cap.ROUND }
                val hrAng = Math.toRadians(hrVal * 30.0 - 90.0)
                handPaint.strokeWidth = s * 0.032f
                c.drawLine(s * 0.5f, s * 0.5f, (s * 0.5f + cos(hrAng) * s * 0.19f).toFloat(), (s * 0.5f + sin(hrAng) * s * 0.19f).toFloat(), handPaint)
                val minAng = Math.toRadians(minVal * 6.0 - 90.0)
                handPaint.strokeWidth = s * 0.024f
                c.drawLine(s * 0.5f, s * 0.5f, (s * 0.5f + cos(minAng) * s * 0.28f).toFloat(), (s * 0.5f + sin(minAng) * s * 0.28f).toFloat(), handPaint)
                val secAng = Math.toRadians(secVal * 6.0 - 90.0)
                val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 149, 0); strokeWidth = s * 0.012f; strokeCap = Paint.Cap.ROUND }
                c.drawLine(s * 0.5f, s * 0.5f, (s * 0.5f + cos(secAng) * s * 0.31f).toFloat(), (s * 0.5f + sin(secAng) * s * 0.31f).toFloat(), secPaint)
                fill.color = Color.rgb(255, 149, 0)
                c.drawCircle(s * 0.5f, s * 0.5f, s * 0.026f, fill)
            }

            IosGlyph.CALENDAR -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                val cal = Calendar.getInstance()
                val weekday = cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.ENGLISH)?.uppercase(Locale.ROOT) ?: "FRI"
                val dayNum = cal.get(Calendar.DAY_OF_MONTH).toString()
                val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(255, 59, 48)
                    textSize = s * 0.165f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                }
                c.drawText(weekday, s * 0.5f, s * 0.30f, dayPaint)
                val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (darkMode) Color.WHITE else Color.rgb(28, 28, 30)
                    textSize = s * 0.52f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                }
                c.drawText(dayNum, s * 0.5f, s * 0.77f, numPaint)
            }

            IosGlyph.MAIL -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(54, 181, 255), Color.rgb(13, 110, 255))
                fill.color = if (darkMode) Color.rgb(64, 156, 255) else Color.WHITE
                c.drawRoundRect(RectF(s * 0.16f, s * 0.28f, s * 0.84f, s * 0.72f), s * 0.06f, s * 0.06f, fill)
                val flap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (darkMode) Color.rgb(26, 26, 30) else Color.rgb(18, 128, 255)
                    style = Paint.Style.STROKE
                    strokeWidth = s * 0.028f
                    strokeJoin = Paint.Join.ROUND
                }
                c.drawPath(Path().apply { moveTo(s * 0.18f, s * 0.31f); lineTo(s * 0.50f, s * 0.55f); lineTo(s * 0.82f, s * 0.31f) }, flap)
            }

            IosGlyph.MAPS -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.rgb(235, 233, 224); c.drawRect(0f, 0f, s, s, this) }
                fill.color = if (darkMode) Color.rgb(42, 74, 48) else Color.rgb(160, 224, 158)
                c.drawRect(0f, 0f, s * 0.45f, s * 0.45f, fill)
                fill.color = if (darkMode) Color.rgb(24, 88, 150) else Color.rgb(92, 186, 255)
                c.drawRect(s * 0.55f, s * 0.55f, s, s, fill)
                val road = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (darkMode) Color.rgb(88, 92, 100) else Color.WHITE; strokeWidth = s * 0.09f }
                c.drawLine(0f, s * 0.50f, s, s * 0.50f, road)
                c.drawLine(s * 0.50f, 0f, s * 0.50f, s, road)
                val pin = Path().apply {
                    moveTo(s * 0.50f, s * 0.25f)
                    lineTo(s * 0.68f, s * 0.72f)
                    lineTo(s * 0.50f, s * 0.61f)
                    lineTo(s * 0.32f, s * 0.72f)
                    close()
                }
                fill.color = Color.rgb(10, 132, 255)
                c.drawPath(pin, fill)
            }

            IosGlyph.WEATHER -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(65, 155, 249), Color.rgb(23, 96, 216))
                fill.color = Color.rgb(255, 210, 38)
                c.drawCircle(s * 0.62f, s * 0.37f, s * 0.165f, fill)
                fill.color = Color.argb(242, 255, 255, 255)
                c.drawCircle(s * 0.37f, s * 0.56f, s * 0.16f, fill)
                c.drawCircle(s * 0.54f, s * 0.49f, s * 0.175f, fill)
                c.drawCircle(s * 0.69f, s * 0.57f, s * 0.135f, fill)
                c.drawRect(s * 0.36f, s * 0.56f, s * 0.70f, s * 0.72f, fill)
            }

            IosGlyph.CALCULATOR -> {
                drawVerticalGradient(c, s, Color.rgb(52, 52, 56), Color.rgb(20, 20, 23))
                val sym = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = s * 0.22f; textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
                fill.color = Color.rgb(88, 88, 92)
                c.drawCircle(s * 0.31f, s * 0.31f, s * 0.16f, fill)
                c.drawCircle(s * 0.69f, s * 0.31f, s * 0.16f, fill)
                c.drawCircle(s * 0.31f, s * 0.69f, s * 0.16f, fill)
                fill.color = Color.rgb(255, 149, 0)
                c.drawCircle(s * 0.69f, s * 0.69f, s * 0.16f, fill)
                c.drawText("+", s * 0.31f, s * 0.39f, sym)
                c.drawText("−", s * 0.69f, s * 0.385f, sym)
                c.drawText("×", s * 0.31f, s * 0.765f, sym)
                c.drawText("=", s * 0.69f, s * 0.765f, sym)
            }

            IosGlyph.NOTES -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                fill.color = Color.rgb(255, 214, 10)
                c.drawRect(0f, 0f, s, s * 0.29f, fill)
                val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (darkMode) Color.argb(60, 255, 255, 255) else Color.rgb(218, 218, 222); strokeWidth = s * 0.015f }
                for (y in listOf(0.45f, 0.62f, 0.79f)) {
                    c.drawLine(s * 0.08f, s * y, s * 0.92f, s * y, line)
                }
            }

            IosGlyph.MUSIC -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(250, 88, 106), Color.rgb(251, 35, 59))
                val nc = if (darkMode) Color.rgb(255, 69, 92) else Color.WHITE
                fill.color = nc
                c.drawOval(RectF(s * 0.24f, s * 0.61f, s * 0.43f, s * 0.77f), fill)
                c.drawOval(RectF(s * 0.56f, s * 0.54f, s * 0.75f, s * 0.70f), fill)
                val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = nc; strokeWidth = s * 0.06f; strokeCap = Paint.Cap.ROUND }
                c.drawLine(s * 0.40f, s * 0.66f, s * 0.40f, s * 0.29f, stem)
                c.drawLine(s * 0.72f, s * 0.59f, s * 0.72f, s * 0.22f, stem)
                val beam = Path().apply {
                    moveTo(s * 0.37f, s * 0.26f)
                    lineTo(s * 0.75f, s * 0.19f)
                    lineTo(s * 0.75f, s * 0.30f)
                    lineTo(s * 0.37f, s * 0.37f)
                    close()
                }
                c.drawPath(beam, fill)
            }

            IosGlyph.SPOTIFY -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(34, 218, 102), Color.rgb(20, 168, 72))
                val wave = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (darkMode) Color.rgb(30, 215, 96) else Color.rgb(18, 18, 20); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
                wave.strokeWidth = s * 0.068f
                c.drawArc(RectF(s * 0.18f, s * 0.34f, s * 0.84f, s * 0.86f), -130f, 82f, false, wave)
                wave.strokeWidth = s * 0.056f
                c.drawArc(RectF(s * 0.23f, s * 0.47f, s * 0.78f, s * 0.90f), -130f, 82f, false, wave)
                wave.strokeWidth = s * 0.044f
                c.drawArc(RectF(s * 0.28f, s * 0.59f, s * 0.72f, s * 0.93f), -130f, 82f, false, wave)
            }

            IosGlyph.APP_STORE -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(28, 172, 255), Color.rgb(10, 102, 238))
                val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (darkMode) Color.rgb(64, 156, 255) else Color.WHITE; strokeWidth = s * 0.075f; strokeCap = Paint.Cap.ROUND }
                c.drawLine(s * 0.50f, s * 0.22f, s * 0.25f, s * 0.74f, st)
                c.drawLine(s * 0.50f, s * 0.22f, s * 0.75f, s * 0.74f, st)
                c.drawLine(s * 0.22f, s * 0.59f, s * 0.78f, s * 0.59f, st)
            }

            IosGlyph.CONTACTS -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.rgb(234, 229, 220); c.drawRect(0f, 0f, s, s, this) }
                val tabs = intArrayOf(Color.rgb(255, 149, 0), Color.rgb(52, 199, 89), Color.rgb(0, 122, 255), Color.rgb(175, 82, 222))
                for (i in tabs.indices) {
                    fill.color = tabs[i]
                    c.drawRect(s * 0.84f, s * (i * 0.25f), s, s * ((i + 1) * 0.25f), fill)
                }
                fill.color = if (darkMode) Color.rgb(168, 172, 180) else Color.rgb(112, 108, 104)
                c.drawCircle(s * 0.44f, s * 0.39f, s * 0.145f, fill)
                c.drawArc(RectF(s * 0.18f, s * 0.55f, s * 0.70f, s * 0.96f), 180f, 180f, true, fill)
            }

            IosGlyph.FILES -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                fill.color = Color.rgb(0, 122, 255)
                val tab = Path().apply {
                    addRoundRect(RectF(s * 0.15f, s * 0.25f, s * 0.46f, s * 0.42f), s * 0.04f, s * 0.04f, Path.Direction.CW)
                    addRoundRect(RectF(s * 0.15f, s * 0.31f, s * 0.85f, s * 0.75f), s * 0.07f, s * 0.07f, Path.Direction.CW)
                }
                c.drawPath(tab, fill)
                fill.shader = LinearGradient(0f, s * 0.36f, 0f, s * 0.75f, Color.rgb(90, 200, 250), Color.rgb(10, 132, 255), Shader.TileMode.CLAMP)
                c.drawRoundRect(RectF(s * 0.15f, s * 0.37f, s * 0.85f, s * 0.75f), s * 0.07f, s * 0.07f, fill)
                fill.shader = null
            }

            IosGlyph.WHATSAPP -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(95, 244, 124), Color.rgb(24, 184, 60))
                val ringColor = if (darkMode) Color.rgb(48, 219, 91) else Color.WHITE
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ringColor; style = Paint.Style.STROKE; strokeWidth = s * 0.068f }
                c.drawCircle(s * 0.50f, s * 0.49f, s * 0.27f, ring)
                fill.color = ringColor
                c.drawPath(Path().apply { moveTo(s * 0.32f, s * 0.67f); lineTo(s * 0.24f, s * 0.80f); lineTo(s * 0.41f, s * 0.73f); close() }, fill)
                val hand = Path().apply {
                    moveTo(s * 0.38f, s * 0.40f)
                    cubicTo(s * 0.36f, s * 0.35f, s * 0.43f, s * 0.34f, s * 0.45f, s * 0.39f)
                    cubicTo(s * 0.46f, s * 0.47f, s * 0.52f, s * 0.53f, s * 0.60f, s * 0.54f)
                    cubicTo(s * 0.65f, s * 0.56f, s * 0.64f, s * 0.63f, s * 0.58f, s * 0.61f)
                    cubicTo(s * 0.46f, s * 0.60f, s * 0.39f, s * 0.51f, s * 0.38f, s * 0.40f)
                    close()
                }
                c.drawPath(hand, fill)
            }

            IosGlyph.INSTAGRAM -> {
                if (darkMode) drawDarkBase(c, s) else {
                    fill.shader = LinearGradient(
                        0f, s, s, 0f,
                        intArrayOf(Color.rgb(254, 218, 117), Color.rgb(250, 126, 30), Color.rgb(214, 41, 118), Color.rgb(150, 47, 191), Color.rgb(79, 91, 213)),
                        floatArrayOf(0f, 0.26f, 0.54f, 0.78f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    c.drawRect(0f, 0f, s, s, fill)
                    fill.shader = null
                }
                val st = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = s * 0.056f
                    if (darkMode) {
                        shader = LinearGradient(0f, s, s, 0f, Color.rgb(254, 200, 90), Color.rgb(214, 41, 118), Shader.TileMode.CLAMP)
                    } else color = Color.WHITE
                }
                c.drawRoundRect(RectF(s * 0.21f, s * 0.21f, s * 0.79f, s * 0.79f), s * 0.16f, s * 0.16f, st)
                c.drawCircle(s * 0.50f, s * 0.50f, s * 0.145f, st)
                fill.color = if (darkMode) Color.rgb(250, 126, 30) else Color.WHITE
                c.drawCircle(s * 0.675f, s * 0.325f, s * 0.036f, fill)
            }

            IosGlyph.YOUTUBE -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                fill.color = Color.rgb(255, 0, 51)
                c.drawRoundRect(RectF(s * 0.16f, s * 0.29f, s * 0.84f, s * 0.71f), s * 0.11f, s * 0.11f, fill)
                fill.color = Color.WHITE
                c.drawPath(Path().apply { moveTo(s * 0.43f, s * 0.39f); lineTo(s * 0.64f, s * 0.50f); lineTo(s * 0.43f, s * 0.61f); close() }, fill)
            }

            IosGlyph.TELEGRAM -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(55, 174, 226), Color.rgb(30, 150, 200))
                fill.color = if (darkMode) Color.rgb(56, 189, 248) else Color.WHITE
                c.drawPath(Path().apply {
                    moveTo(s * 0.77f, s * 0.26f)
                    lineTo(s * 0.19f, s * 0.49f)
                    lineTo(s * 0.42f, s * 0.57f)
                    lineTo(s * 0.65f, s * 0.38f)
                    lineTo(s * 0.48f, s * 0.62f)
                    lineTo(s * 0.68f, s * 0.75f)
                    close()
                }, fill)
            }

            IosGlyph.TWITTER_X -> {
                drawDarkBase(c, s)
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = s * 0.085f; strokeCap = Paint.Cap.ROUND }
                c.drawLine(s * 0.27f, s * 0.25f, s * 0.73f, s * 0.75f, tp)
                c.drawLine(s * 0.73f, s * 0.25f, s * 0.27f, s * 0.75f, tp)
            }

            IosGlyph.SNAPCHAT -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.rgb(255, 252, 0); c.drawRect(0f, 0f, s, s, this) }
                val ghost = Path().apply {
                    addCircle(s * 0.50f, s * 0.40f, s * 0.18f, Path.Direction.CW)
                    addRoundRect(RectF(s * 0.28f, s * 0.44f, s * 0.72f, s * 0.74f), s * 0.12f, s * 0.12f, Path.Direction.CW)
                }
                if (!darkMode) {
                    val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(24, 24, 24)
                        style = Paint.Style.STROKE
                        strokeWidth = s * 0.042f
                        strokeJoin = Paint.Join.ROUND
                    }
                    c.drawPath(ghost, outline)
                }
                fill.color = if (darkMode) Color.rgb(255, 240, 20) else Color.WHITE
                c.drawPath(ghost, fill)
            }

            IosGlyph.FACEBOOK -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(24, 119, 242), Color.rgb(12, 93, 199))
                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (darkMode) Color.rgb(59, 130, 246) else Color.WHITE
                    textSize = s * 0.80f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                }
                c.drawText("f", s * 0.54f, s * 0.88f, fp)
            }

            IosGlyph.NETFLIX -> {
                drawDarkBase(c, s)
                fill.color = Color.rgb(178, 7, 16)
                c.drawRect(s * 0.30f, s * 0.20f, s * 0.42f, s * 0.80f, fill)
                c.drawRect(s * 0.58f, s * 0.20f, s * 0.70f, s * 0.80f, fill)
                fill.color = Color.rgb(229, 9, 20)
                c.drawPath(Path().apply { moveTo(s * 0.30f, s * 0.20f); lineTo(s * 0.42f, s * 0.20f); lineTo(s * 0.70f, s * 0.80f); lineTo(s * 0.58f, s * 0.80f); close() }, fill)
            }

            IosGlyph.DRIVE -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                val p1 = Path().apply { moveTo(s * 0.50f, s * 0.22f); lineTo(s * 0.79f, s * 0.67f); lineTo(s * 0.64f, s * 0.67f); lineTo(s * 0.42f, s * 0.34f); close() }
                val p2 = Path().apply { moveTo(s * 0.50f, s * 0.22f); lineTo(s * 0.21f, s * 0.67f); lineTo(s * 0.36f, s * 0.67f); lineTo(s * 0.57f, s * 0.34f); close() }
                fill.color = Color.rgb(251, 188, 5); c.drawPath(p1, fill)
                fill.color = Color.rgb(52, 168, 83); c.drawPath(p2, fill)
                fill.color = Color.rgb(66, 133, 244)
                c.drawRoundRect(RectF(s * 0.23f, s * 0.64f, s * 0.77f, s * 0.76f), s * 0.04f, s * 0.04f, fill)
            }

            IosGlyph.RECORDER -> {
                drawDarkBase(c, s)
                val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = s * 0.032f; strokeCap = Paint.Cap.ROUND }
                val hs = floatArrayOf(0.08f, 0.16f, 0.28f, 0.14f, 0.34f, 0.20f, 0.12f, 0.25f, 0.10f)
                for (i in hs.indices) {
                    val x = s * (0.20f + i * 0.075f)
                    bar.color = if (i == 4) Color.rgb(255, 59, 48) else Color.WHITE
                    c.drawLine(x, s * (0.5f - hs[i] * 0.8f), x, s * (0.5f + hs[i] * 0.8f), bar)
                }
            }

            IosGlyph.REMINDERS -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                val dots = intArrayOf(Color.rgb(0, 122, 255), Color.rgb(255, 59, 48), Color.rgb(255, 149, 0))
                val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (darkMode) Color.argb(80, 255, 255, 255) else Color.rgb(212, 212, 218); strokeWidth = s * 0.025f; strokeCap = Paint.Cap.ROUND }
                for (i in 0..2) {
                    val y = s * (0.29f + i * 0.21f)
                    fill.color = dots[i]
                    c.drawCircle(s * 0.24f, y, s * 0.055f, fill)
                    c.drawLine(s * 0.36f, y, s * 0.80f, y, ln)
                }
            }

            IosGlyph.WALLET -> {
                drawDarkBase(c, s)
                val cols = intArrayOf(Color.rgb(0, 122, 255), Color.rgb(255, 149, 0), Color.rgb(52, 199, 89), Color.rgb(255, 59, 48))
                for (i in cols.indices) {
                    fill.color = cols[i]
                    c.drawRoundRect(RectF(s * 0.17f, s * (0.23f + i * 0.075f), s * 0.83f, s * 0.72f), s * 0.05f, s * 0.05f, fill)
                }
                fill.color = Color.rgb(42, 42, 46)
                c.drawRoundRect(RectF(s * 0.15f, s * 0.48f, s * 0.85f, s * 0.78f), s * 0.07f, s * 0.07f, fill)
            }

            IosGlyph.BOOKS -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(255, 172, 51), Color.rgb(255, 115, 0))
                fill.color = if (darkMode) Color.rgb(255, 159, 10) else Color.WHITE
                c.drawRoundRect(RectF(s * 0.22f, s * 0.28f, s * 0.48f, s * 0.72f), s * 0.04f, s * 0.04f, fill)
                c.drawRoundRect(RectF(s * 0.52f, s * 0.28f, s * 0.78f, s * 0.72f), s * 0.04f, s * 0.04f, fill)
            }

            IosGlyph.HEALTH -> {
                if (darkMode) drawDarkBase(c, s) else fill.apply { color = Color.WHITE; c.drawRect(0f, 0f, s, s, this) }
                fill.color = Color.rgb(255, 45, 85)
                val cx = s * 0.65f
                val cy = s * 0.35f
                val hr = s * 0.17f
                val heart = Path().apply {
                    moveTo(cx, cy + hr * 1.15f)
                    cubicTo(cx - hr * 1.45f, cy + hr * 0.15f, cx - hr * 1.15f, cy - hr * 1.15f, cx, cy - hr * 0.35f)
                    cubicTo(cx + hr * 1.15f, cy - hr * 1.15f, cx + hr * 1.45f, cy + hr * 0.15f, cx, cy + hr * 1.15f)
                    close()
                }
                c.drawPath(heart, fill)
            }

            IosGlyph.PODCASTS -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(184, 92, 246), Color.rgb(124, 42, 232))
                val pc = if (darkMode) Color.rgb(191, 90, 242) else Color.WHITE
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pc; style = Paint.Style.STROKE; strokeWidth = s * 0.048f }
                c.drawCircle(s * 0.50f, s * 0.45f, s * 0.26f, ring)
                c.drawCircle(s * 0.50f, s * 0.45f, s * 0.16f, ring)
                fill.color = pc
                c.drawCircle(s * 0.50f, s * 0.45f, s * 0.075f, fill)
                c.drawRoundRect(RectF(s * 0.44f, s * 0.54f, s * 0.56f, s * 0.79f), s * 0.05f, s * 0.05f, fill)
            }

            IosGlyph.FACETIME -> {
                if (darkMode) drawDarkBase(c, s) else drawVerticalGradient(c, s, Color.rgb(91, 241, 117), Color.rgb(21, 190, 56))
                fill.color = if (darkMode) Color.rgb(48, 219, 91) else Color.WHITE
                c.drawRoundRect(RectF(s * 0.18f, s * 0.34f, s * 0.62f, s * 0.66f), s * 0.07f, s * 0.07f, fill)
                c.drawPath(Path().apply { moveTo(s * 0.63f, s * 0.44f); lineTo(s * 0.82f, s * 0.33f); lineTo(s * 0.82f, s * 0.67f); lineTo(s * 0.63f, s * 0.56f); close() }, fill)
            }

            IosGlyph.GITHUB -> {
                drawVerticalGradient(c, s, Color.rgb(40, 45, 52), Color.rgb(13, 17, 23))
                fill.color = Color.WHITE
                c.drawCircle(s * 0.50f, s * 0.51f, s * 0.32f, fill)
                fill.color = Color.rgb(22, 27, 34)
                c.drawOval(RectF(s * 0.30f, s * 0.33f, s * 0.70f, s * 0.64f), fill)
                c.drawPath(Path().apply { moveTo(s * 0.32f, s * 0.42f); lineTo(s * 0.33f, s * 0.25f); lineTo(s * 0.45f, s * 0.35f); close() }, fill)
                c.drawPath(Path().apply { moveTo(s * 0.68f, s * 0.42f); lineTo(s * 0.67f, s * 0.25f); lineTo(s * 0.55f, s * 0.35f); close() }, fill)
                c.drawRoundRect(RectF(s * 0.42f, s * 0.60f, s * 0.58f, s * 0.84f), s * 0.05f, s * 0.05f, fill)
            }

            IosGlyph.FOCUS -> {
                drawVerticalGradient(c, s, Color.rgb(74, 58, 178), Color.rgb(22, 18, 48))
                fill.color = Color.rgb(255, 196, 61)
                c.drawCircle(s * 0.50f, s * 0.50f, s * 0.24f, fill)
                fill.color = Color.rgb(44, 34, 108)
                c.drawCircle(s * 0.60f, s * 0.43f, s * 0.20f, fill)
            }
        }
    }

    private fun renderSmartFallback(
        c: Canvas,
        sizePx: Int,
        drawable: Drawable,
        style: IconStyleMode,
        tintHue: Float,
        tintSaturation: Float
    ) {
        val s = sizePx.toFloat()
        val isDark = style == IconStyleMode.DARK
        val isLightLike = style == IconStyleMode.LIGHT || style == IconStyleMode.AUTO

        val full = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val fc = Canvas(full)

        if (drawable is AdaptiveIconDrawable) {
            val bleed = (sizePx * 0.25f).roundToInt()
            drawable.background?.let { bg ->
                bg.setBounds(-bleed, -bleed, sizePx + bleed, sizePx + bleed)
                bg.draw(fc)
            }
            val fgBleed = (sizePx * 0.18f).roundToInt()
            drawable.foreground?.let { fg ->
                fg.setBounds(-fgBleed, -fgBleed, sizePx + fgBleed, sizePx + fgBleed)
                fg.draw(fc)
            }
        } else {
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(fc)
        }

        // If corners are transparent (circular/cutout legacy Android icon), seat cleanly on an iOS card
        val sampleCorners = listOf(
            full.getPixel(4, 4), full.getPixel(sizePx - 5, 4),
            full.getPixel(4, sizePx - 5), full.getPixel(sizePx - 5, sizePx - 5)
        )
        val hasTransparentCorners = sampleCorners.count { Color.alpha(it) < 200 } >= 2

        val prepared = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val pc = Canvas(prepared)
        if (hasTransparentCorners) {
            if (isDark) drawDarkBase(pc, s) else drawVerticalGradient(pc, s, Color.rgb(252, 252, 254), Color.rgb(235, 236, 240))
            val trimmed = trimTransparentBounds(full)
            val pad = s * 0.14f
            val dstMax = s - pad * 2f
            val ratio = min(dstMax / max(1, trimmed.width), dstMax / max(1, trimmed.height))
            val dw = trimmed.width * ratio
            val dh = trimmed.height * ratio
            val dx = (s - dw) * 0.5f
            val dy = (s - dh) * 0.5f
            pc.drawBitmap(trimmed, null, RectF(dx, dy, dx + dw, dy + dh), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            if (trimmed !== full) trimmed.recycle()
        } else {
            pc.drawBitmap(full, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        full.recycle()

        when {
            isLightLike -> {
                c.drawBitmap(prepared, 0f, 0f, null)
                drawGlossOverlay(c, s, 0.11f)
            }
            isDark -> {
                val fgDrawable = (drawable as? AdaptiveIconDrawable)?.foreground
                if (fgDrawable != null) {
                    drawDarkBase(c, s)
                    val fgRaw = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                    val fgCanvas = Canvas(fgRaw)
                    val fgBleed = (sizePx * 0.18f).roundToInt()
                    fgDrawable.setBounds(-fgBleed, -fgBleed, sizePx + fgBleed, sizePx + fgBleed)
                    fgDrawable.draw(fgCanvas)
                    c.drawBitmap(fgRaw, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    fgRaw.recycle()
                } else {
                    val darken = ColorMatrix().apply { setScale(0.84f, 0.84f, 0.88f, 1f) }
                    c.drawBitmap(
                        prepared, 0f, 0f,
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            colorFilter = ColorMatrixColorFilter(darken)
                        }
                    )
                }
                drawDarkRim(c, s)
            }
            else -> applyGlassOrTintSurface(c, s, prepared, style, tintHue, tintSaturation)
        }
        prepared.recycle()
    }

    private fun trimTransparentBounds(bmp: Bitmap): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                if (Color.alpha(pixels[rowOffset + x]) > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX <= minX || maxY <= minY) return bmp
        return Bitmap.createBitmap(bmp, minX, minY, maxX - minX + 1, maxY - minY + 1)
    }
}
