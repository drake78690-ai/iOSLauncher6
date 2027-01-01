package com.example.ioslauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.ui.theme.AppLargeSquircleShape
import com.example.ioslauncher.ui.theme.AppSquircleShape
import com.example.ioslauncher.ui.theme.SplitPlasterColors

@Composable
fun FolderMiniGrid(
    apps: List<AppItem>,
    glassiness: Float,
    iconSize: Dp = 58.dp,
    largeIcon: Boolean = false,
    isHighlightedTarget: Boolean = false,
    modifier: Modifier = Modifier
) {
    val squircle = if (largeIcon) AppLargeSquircleShape else AppSquircleShape
    val miniSize = if (largeIcon) 14.5.dp else 13.dp
    Box(
        modifier = modifier
            .size(iconSize)
            .liquidGlass(
                shape = squircle,
                glassiness = (glassiness + 0.08f).coerceAtMost(0.72f),
                baseColor = Color(0xFF282022),
                borderWidth = if (isHighlightedTarget) 2.dp else 0.9.dp,
                highlightBoost = if (isHighlightedTarget) 1.6f else 1f,
                cornerRadius = if (largeIcon) 18.dp else 15.dp
            )
            .padding(if (largeIcon) 7.dp else 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val preview = apps.take(9)
        Column(
            verticalArrangement = Arrangement.spacedBy(2.5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            for (row in 0..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                    for (col in 0..2) {
                        val idx = row * 3 + col
                        val item = preview.getOrNull(idx)
                        if (item != null) {
                            Image(
                                bitmap = item.icon,
                                contentDescription = item.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(miniSize)
                                    .clip(AppSquircleShape)
                            )
                        } else {
                            Spacer(modifier = Modifier.size(miniSize))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FolderIconView(
    name: String,
    apps: List<AppItem>,
    glassiness: Float,
    badgeStyle: BadgeStyle,
    largeIcon: Boolean = false,
    isJiggleMode: Boolean,
    jiggleAngle: Float,
    isHighlightedTarget: Boolean,
    onTap: () -> Unit,
    onDeleteTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalBadges = apps.sumOf { it.badgeCount }
    val iconSize = if (largeIcon) 66.dp else 58.dp

    Column(
        modifier = modifier
            .width(78.dp)
            .graphicsLayer {
                rotationZ = if (isJiggleMode) jiggleAngle else 0f
                val s = if (isHighlightedTarget) 1.12f else 1f
                scaleX = s
                scaleY = s
            }
            .pointerInput(name, isJiggleMode) {
                detectTapGestures(onTap = { if (!isJiggleMode) onTap() })
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            FolderMiniGrid(
                apps = apps,
                glassiness = glassiness,
                iconSize = iconSize,
                largeIcon = largeIcon,
                isHighlightedTarget = isHighlightedTarget
            )

            if (isJiggleMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-6).dp, y = (-6).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xE6D8D8DC))
                        .border(0.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .pointerInput(name) {
                            detectTapGestures(onTap = { onDeleteTap() })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Dissolve folder",
                        tint = Color(0xFF1C1C1E),
                        modifier = Modifier.size(15.dp)
                    )
                }
            } else if (totalBadges > 0 && badgeStyle != BadgeStyle.OFF) {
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
                        val txt = if (totalBadges > 99) "99+" else totalBadges.toString()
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
                                text = txt,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    BadgeStyle.OFF -> Unit
                }
            }
        }

        if (!largeIcon) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = name,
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
