package com.example.ioslauncher.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.example.ioslauncher.model.WallpaperMode
import com.example.ioslauncher.ui.theme.LocalTiltOffset
import com.example.ioslauncher.ui.theme.SplitPlasterColors
import java.io.File
import kotlin.random.Random

@Composable
fun SplitPlasterBackground(
    mode: WallpaperMode,
    customWallpaperPath: String?,
    dimAlpha: Float,
    parallaxEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val tilt = LocalTiltOffset.current

    if (mode == WallpaperMode.SYSTEM) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.7f)))
        )
        return
    }

    val customBitmap: ImageBitmap? = remember(mode, customWallpaperPath) {
        if (mode == WallpaperMode.CUSTOM_PHOTO && !customWallpaperPath.isNullOrBlank()) {
            try {
                val f = File(customWallpaperPath)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Box(modifier = modifier.fillMaxSize()) {
        val parallaxMod = Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (parallaxEnabled) {
                    scaleX = 1.055f
                    scaleY = 1.055f
                    translationX = -tilt.x * 22f
                    translationY = -tilt.y * 18f
                }
            }

        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = parallaxMod
            )
        } else {
            SplitPlasterCanvas(modifier = parallaxMod)
        }

        if (dimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.7f)))
            )
        }
    }
}

@Composable
private fun SplitPlasterCanvas(modifier: Modifier = Modifier) {
    val speckles = remember {
        val rng = Random(42027)
        List(1100) {
            Triple(
                rng.nextFloat(),
                rng.nextFloat(),
                rng.nextFloat() * 0.055f + 0.015f
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val midX = size.width * 0.5f

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(SplitPlasterColors.CrimsonLeft, SplitPlasterColors.CrimsonDeep)
            ),
            topLeft = Offset.Zero,
            size = Size(midX + 1f, size.height)
        )

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(SplitPlasterColors.OffWhiteRight, SplitPlasterColors.OffWhiteWarm)
            ),
            topLeft = Offset(midX, 0f),
            size = Size(midX + 1f, size.height)
        )

        speckles.forEach { (nx, ny, alpha) ->
            val x = nx * size.width
            val y = ny * size.height
            val color = if (x < midX) {
                Color.Black.copy(alpha = alpha * 1.4f)
            } else {
                Color(0xFF7B7062).copy(alpha = alpha * 1.2f)
            }
            drawCircle(color = color, radius = 1.6f, center = Offset(x, y))
        }

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent),
                startY = 0f,
                endY = size.height * 0.14f
            ),
            size = Size(size.width, size.height * 0.14f)
        )

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f)),
                startY = size.height * 0.78f,
                endY = size.height
            ),
            topLeft = Offset(0f, size.height * 0.78f),
            size = Size(size.width, size.height * 0.22f)
        )
    }
}
