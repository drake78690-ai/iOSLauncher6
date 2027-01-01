package com.example.ioslauncher.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.ui.theme.DockBarShape

@Composable
fun DockBar(
    dockApps: List<AppItem>,
    glassiness: Float,
    badgeStyle: BadgeStyle,
    effectiveIconStyle: IconStyleMode,
    largeIcons: Boolean,
    lockedAppIds: Set<String>,
    customIconIds: Set<String> = emptySet(),
    isJiggleMode: Boolean,
    jiggleAngle: Float,
    draggingDockAppId: String?,
    hoveredTargetKey: String?,
    onRegisterBounds: (String, Rect) -> Unit,
    onDockDragStart: (AppItem, Offset) -> Unit,
    onDockDragDelta: (Offset) -> Unit,
    onDockDragEnd: () -> Unit,
    onLaunchApp: (AppItem, Rect?) -> Unit,
    onLongPressApp: (AppItem, Rect?) -> Unit,
    onRemoveFromDock: (AppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDockDropHovered = hoveredTargetKey == "__DOCK_CONTAINER__"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .onGloballyPositioned { coords ->
                onRegisterBounds("__DOCK_CONTAINER__", coords.boundsInWindow())
            }
            .liquidGlass(
                shape = DockBarShape,
                glassiness = glassiness,
                baseColor = Color(0xFF1A1618),
                borderWidth = if (isDockDropHovered) 2.dp else 1.dp,
                highlightBoost = if (isDockDropHovered) 1.55f else 1.1f,
                cornerRadius = 34.dp
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            dockApps.forEachIndexed { idx, app ->
                val dockKey = "dock:${app.id}"
                val isDraggingThis = draggingDockAppId == app.id
                val isHovered = hoveredTargetKey == dockKey
                Box(
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            onRegisterBounds(dockKey, coords.boundsInWindow())
                        }
                        .graphicsLayer { alpha = if (isDraggingThis) 0.2f else 1f }
                        .pointerInput(app.id, isJiggleMode) {
                            if (isJiggleMode) {
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        onDockDragStart(app, startOffset)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onDockDragDelta(dragAmount)
                                    },
                                    onDragEnd = { onDockDragEnd() },
                                    onDragCancel = { onDockDragEnd() }
                                )
                            }
                        }
                ) {
                    AppIconView(
                        app = app,
                        showLabel = false,
                        largeIcon = largeIcons,
                        iconSize = if (largeIcons) 62.dp else 56.dp,
                        badgeStyle = badgeStyle,
                        effectiveIconStyle = effectiveIconStyle,
                        isCustomIcon = app.id in customIconIds,
                        isLocked = app.id in lockedAppIds,
                        isJiggleMode = isJiggleMode,
                        jiggleAngle = if (idx % 2 == 0) jiggleAngle else -jiggleAngle,
                        isHighlightedTarget = isHovered,
                        onTap = { rect -> onLaunchApp(app, rect) },
                        onLongPress = { rect -> onLongPressApp(app, rect) },
                        onRemoveBadgeTap = { onRemoveFromDock(app) }
                    )
                }
            }
        }
    }
}
