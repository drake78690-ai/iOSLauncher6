package com.example.ioslauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.ui.glass.liquidGlassIconRim
import com.example.ioslauncher.ui.glass.rememberLiquidGlassIconFilter
import com.example.ioslauncher.ui.theme.AppLargeSquircleShape
import com.example.ioslauncher.ui.theme.AppSquircleShape
import com.example.ioslauncher.ui.theme.LocalLiquidGlassConfig
import com.example.ioslauncher.ui.theme.LocalTiltOffset
import com.example.ioslauncher.ui.theme.SplitPlasterColors

@Composable
fun AppIconView(
    app: AppItem,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    largeIcon: Boolean = false,
    iconSize: Dp = if (largeIcon) 66.dp else 58.dp,
    badgeStyle: BadgeStyle = BadgeStyle.NUMBERS,
    effectiveIconStyle: IconStyleMode = IconStyleMode.DARK,
    isCustomIcon: Boolean = false,
    isLocked: Boolean = false,
    isJiggleMode: Boolean = false,
    jiggleAngle: Float = 0f,
    isHighlightedTarget: Boolean = false,
    onTap: (Rect?) -> Unit = {},
    onLongPress: (Rect?) -> Unit = {},
    onRemoveBadgeTap: () -> Unit = {}
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val tilt = LocalTiltOffset.current
    val glassConfig = LocalLiquidGlassConfig.current
    val isSystemDark = isSystemInDarkTheme()
    val cornerRadius = if (largeIcon) 18.dp else 15.dp
    val squircle = if (largeIcon) AppLargeSquircleShape else AppSquircleShape

    // Only apply runtime ColorFilter to raw user-picked custom icons so pre-rendered
    // adaptive icons from AppRepository are never double-tinted/double-darkened.
    val customIconFilter = if (isCustomIcon) {
        rememberLiquidGlassIconFilter(glassConfig, isSystemDark)
    } else null

    Column(
        modifier = modifier
            .width(if (showLabel) 78.dp else iconSize + 10.dp)
            .graphicsLayer {
                rotationZ = if (isJiggleMode) jiggleAngle else 0f
                val s = if (isHighlightedTarget) 1.12f else 1f
                scaleX = s
                scaleY = s
            }
            .onGloballyPositioned { coords -> bounds = coords.boundsInWindow() }
            .pointerInput(app.id, isJiggleMode) {
                detectTapGestures(
                    onTap = { if (!isJiggleMode) onTap(bounds) },
                    onLongPress = { if (!isJiggleMode) onLongPress(bounds) }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .then(
                        if (effectiveIconStyle != IconStyleMode.CLEAR) {
                            Modifier.shadow(
                                elevation = if (effectiveIconStyle == IconStyleMode.DARK) 6.dp else 4.dp,
                                shape = squircle,
                                clip = false
                            )
                        } else Modifier
                    )
                    .clip(squircle)
                    .then(
                        if (isHighlightedTarget) {
                            Modifier.border(2.dp, Color.White, squircle)
                        } else {
                            Modifier.liquidGlassIconRim(
                                config = glassConfig,
                                tiltOffset = tilt,
                                cornerRadius = cornerRadius
                            )
                        }
                    )
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    colorFilter = customIconFilter,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isLocked && !isJiggleMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 3.dp, y = 3.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xDD1C1C1E))
                        .border(0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            if (isJiggleMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-6).dp, y = (-6).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xE6D8D8DC))
                        .border(0.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .pointerInput(app.id) {
                            detectTapGestures(onTap = { onRemoveBadgeTap() })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Remove",
                        tint = Color(0xFF1C1C1E),
                        modifier = Modifier.size(15.dp)
                    )
                }
            } else if (app.badgeCount > 0 && badgeStyle != BadgeStyle.OFF) {
                when (badgeStyle) {
                    BadgeStyle.DOTS -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-3).dp)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(SplitPlasterColors.BadgeRed)
                                .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                        )
                    }
                    BadgeStyle.NUMBERS -> {
                        val badgeText = if (app.badgeCount > 99) "99+" else app.badgeCount.toString()
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-5).dp)
                                .clip(CircleShape)
                                .background(SplitPlasterColors.BadgeRed)
                                .padding(horizontal = 5.5.dp, vertical = 1.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = badgeText,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    BadgeStyle.OFF -> Unit
                }
            }
        }

        if (showLabel && !largeIcon) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = app.label,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { shadowElevation = 4f }
            )
        }
    }
}
