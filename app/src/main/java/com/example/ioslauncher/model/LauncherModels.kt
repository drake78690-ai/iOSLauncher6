package com.example.ioslauncher.model

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap

enum class BadgeStyle(val label: String) {
    NUMBERS("Numbers"),
    DOTS("Dots"),
    OFF("Off")
}

enum class IconStyleMode(val label: String) {
    AUTO("Auto"),
    LIGHT("Light"),
    DARK("Dark"),
    CLEAR("Clear"),
    TINTED("Tinted")
}

enum class WallpaperMode(val label: String) {
    SPLIT_PLASTER("Split"),
    CUSTOM_PHOTO("Photo"),
    SYSTEM("System")
}

data class LauncherSettings(
    val wallpaperMode: WallpaperMode = WallpaperMode.SPLIT_PLASTER,
    val wallpaperDim: Float = 0.0f,
    val iconStyleMode: IconStyleMode = IconStyleMode.LIGHT,
    val useIosStyleIcons: Boolean = true,
    val tintHue: Float = 4f,
    val tintSaturation: Float = 0.72f,
    val largeIcons: Boolean = false,
    val badgeStyle: BadgeStyle = BadgeStyle.NUMBERS,
    val glassiness: Float = 0.28f,
    val blurIntensity: Float = 18f,
    val parallaxEnabled: Boolean = true,
    val useGpsWeather: Boolean = false
)

data class AppItem(
    val id: String,
    val label: String,
    val packageName: String,
    val componentName: ComponentName,
    val userHandle: UserHandle,
    val icon: ImageBitmap,
    val categoryName: String,
    val badgeCount: Int = 0
)

data class ContactHit(
    val name: String,
    val number: String
)

sealed interface LauncherItem {
    val itemId: String

    data class App(val appId: String) : LauncherItem {
        override val itemId: String get() = "app:$appId"
    }

    data class Folder(
        val id: String,
        val name: String,
        val appIds: List<String>
    ) : LauncherItem {
        override val itemId: String get() = "folder:$id"
    }
}
