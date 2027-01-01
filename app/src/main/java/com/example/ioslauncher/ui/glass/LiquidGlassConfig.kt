package com.example.ioslauncher.ui.glass

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import com.example.ioslauncher.model.IconStyleMode as ModelIconStyleMode
import org.json.JSONObject

enum class IconStyleMode(val label: String, val supportsTone: Boolean) {
    DEFAULT("Default", false),
    DARK("Dark", false),
    CLEAR("Clear", true),
    TINTED("Tinted", true)
}

enum class GlassToneVariant(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    AUTO("Auto")
}

@Immutable
data class LiquidGlassPreset(
    val id: String,
    val name: String,
    val colorArgb: Long
)

val LIQUID_GLASS_TINT_PRESETS = listOf(
    LiquidGlassPreset("frost", "Frost", 0xFFDCEBFFL),
    LiquidGlassPreset("cobalt", "Cobalt", 0xFF4DA3FFL),
    LiquidGlassPreset("emerald", "Emerald", 0xFF34D399L),
    LiquidGlassPreset("amber", "Amber", 0xFFFBBF24L),
    LiquidGlassPreset("rose", "Rose", 0xFFFB7185L),
    LiquidGlassPreset("prism", "Prism", 0xFFA78BFAL),
    LiquidGlassPreset("graphite", "Graphite", 0xFF94A3B8L)
)

@Immutable
data class LiquidGlassConfig(
    val iconStyleMode: IconStyleMode = IconStyleMode.DEFAULT,
    val toneVariant: GlassToneVariant = GlassToneVariant.LIGHT,
    val glassIntensity: Float = 0.40f,       // 0.15f..1.0f
    val tintColorArgb: Long = 0xFFDCEBFFL,
    val tintStrength: Float = 0.72f,         // 0.0f..1.0f
    val largeIconsEnabled: Boolean = false,  // hides labels & scales icon tiles
    val gyroGlintEnabled: Boolean = true,
    val glintIntensity: Float = 0.80f,       // 0.0f..1.0f
    val highRefresh120HzMode: Boolean = true
) {
    val tintColor: Color get() = Color(tintColorArgb)

    fun resolveDarkTone(isSystemDark: Boolean): Boolean = when (toneVariant) {
        GlassToneVariant.LIGHT -> false
        GlassToneVariant.DARK -> true
        GlassToneVariant.AUTO -> isSystemDark
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("iconStyleMode", iconStyleMode.name)
        put("toneVariant", toneVariant.name)
        put("glassIntensity", glassIntensity.toDouble())
        put("tintColorArgb", tintColorArgb)
        put("tintStrength", tintStrength.toDouble())
        put("largeIconsEnabled", largeIconsEnabled)
        put("gyroGlintEnabled", gyroGlintEnabled)
        put("glintIntensity", glintIntensity.toDouble())
        put("highRefresh120HzMode", highRefresh120HzMode)
    }

    companion object {
        fun fromJson(obj: JSONObject?): LiquidGlassConfig {
            if (obj == null) return LiquidGlassConfig()
            val mode = runCatching {
                IconStyleMode.valueOf(obj.optString("iconStyleMode", IconStyleMode.DEFAULT.name))
            }.getOrDefault(IconStyleMode.DEFAULT)
            val tone = runCatching {
                GlassToneVariant.valueOf(obj.optString("toneVariant", GlassToneVariant.LIGHT.name))
            }.getOrDefault(GlassToneVariant.LIGHT)
            return LiquidGlassConfig(
                iconStyleMode = mode,
                toneVariant = tone,
                glassIntensity = obj.optDouble("glassIntensity", 0.40).toFloat().coerceIn(0.15f, 1.0f),
                tintColorArgb = obj.optLong("tintColorArgb", 0xFFDCEBFFL),
                tintStrength = obj.optDouble("tintStrength", 0.72).toFloat().coerceIn(0.0f, 1.0f),
                largeIconsEnabled = obj.optBoolean("largeIconsEnabled", false),
                gyroGlintEnabled = obj.optBoolean("gyroGlintEnabled", true),
                glintIntensity = obj.optDouble("glintIntensity", 0.80).toFloat().coerceIn(0.0f, 1.0f),
                highRefresh120HzMode = obj.optBoolean("highRefresh120HzMode", true)
            )
        }
    }
}

fun IconStyleMode.toModelIconStyle(toneVariant: GlassToneVariant): ModelIconStyleMode = when (this) {
    IconStyleMode.DEFAULT -> when (toneVariant) {
        GlassToneVariant.LIGHT -> ModelIconStyleMode.LIGHT
        GlassToneVariant.DARK -> ModelIconStyleMode.DARK
        GlassToneVariant.AUTO -> ModelIconStyleMode.AUTO
    }
    IconStyleMode.DARK -> ModelIconStyleMode.DARK
    IconStyleMode.CLEAR -> ModelIconStyleMode.CLEAR
    IconStyleMode.TINTED -> ModelIconStyleMode.TINTED
}

fun ModelIconStyleMode.toGlassIconStyle(): IconStyleMode = when (this) {
    ModelIconStyleMode.AUTO, ModelIconStyleMode.LIGHT -> IconStyleMode.DEFAULT
    ModelIconStyleMode.DARK -> IconStyleMode.DARK
    ModelIconStyleMode.CLEAR -> IconStyleMode.CLEAR
    ModelIconStyleMode.TINTED -> IconStyleMode.TINTED
}

fun colorArgbToHueSat(argb: Long): Pair<Float, Float> {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb.toInt(), hsv)
    return hsv[0] to hsv[1].coerceIn(0.15f, 1f)
}

fun hueSatToColorArgb(hue: Float, sat: Float): Long {
    val packed = AndroidColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0.15f, 1f), 1f))
    return (packed.toLong() and 0xFFFFFFFFL)
}

fun glassinessToIntensity(glassiness: Float): Float =
    (0.15f + ((glassiness.coerceIn(0.08f, 0.78f) - 0.08f) / 0.70f) * 0.85f).coerceIn(0.15f, 1.0f)

fun intensityToGlassiness(intensity: Float): Float =
    (0.08f + ((intensity.coerceIn(0.15f, 1.0f) - 0.15f) / 0.85f) * 0.70f).coerceIn(0.08f, 0.78f)

class LiquidGlassPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasSavedConfig(): Boolean = prefs.contains(KEY_CONFIG_JSON)

    fun load(): LiquidGlassConfig {
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return LiquidGlassConfig()
        return runCatching { LiquidGlassConfig.fromJson(JSONObject(raw)) }
            .getOrDefault(LiquidGlassConfig())
    }

    fun save(config: LiquidGlassConfig) {
        prefs.edit {
            putString(KEY_CONFIG_JSON, config.toJson().toString())
        }
    }

    companion object {
        private const val PREFS_NAME = "ios_launcher_liquid_glass_v5"
        private const val KEY_CONFIG_JSON = "glass_config_json"
    }
}
