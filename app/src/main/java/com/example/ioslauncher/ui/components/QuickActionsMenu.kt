package com.example.ioslauncher.ui.components

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.IconStyleMode

@Composable
fun QuickActionsMenu(
    app: AppItem,
    shortcuts: List<ShortcutInfo>,
    isOnHome: Boolean,
    isLocked: Boolean,
    isHidden: Boolean,
    glassiness: Float,
    effectiveIconStyle: IconStyleMode,
    isCustomIcon: Boolean = false,
    onShortcutClick: (ShortcutInfo) -> Unit,
    onEditHomeScreen: () -> Unit,
    onChangeIcon: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleHide: () -> Unit,
    onAddToFolder: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 36.dp)
                .clickable(enabled = false) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppIconView(
                app = app,
                showLabel = true,
                iconSize = 68.dp,
                effectiveIconStyle = effectiveIconStyle,
                isCustomIcon = isCustomIcon,
                isLocked = isLocked
            )

            Column(
                modifier = Modifier
                    .widthIn(min = 246.dp, max = 296.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(22.dp),
                        glassiness = (glassiness + 0.34f).coerceIn(0.48f, 0.88f),
                        baseColor = Color(0xFF1F1C1E),
                        borderWidth = 0.9.dp,
                        cornerRadius = 22.dp
                    )
            ) {
                shortcuts.forEach { sc ->
                    val label = sc.shortLabel?.toString() ?: sc.longLabel?.toString() ?: "Shortcut"
                    MenuRow(label, Icons.Rounded.ArrowOutward, Color.White) {
                        onDismiss()
                        onShortcutClick(sc)
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                }

                MenuRow(
                    label = if (isLocked) "Remove Launch Lock" else "Lock Launch",
                    icon = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    tint = Color(0xFFFFD60A)
                ) {
                    onDismiss()
                    onToggleLock()
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                MenuRow(
                    label = if (isHidden) "Unhide App" else "Hide & Lock App",
                    icon = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    tint = Color(0xFFBF5AF2)
                ) {
                    onDismiss()
                    onToggleHide()
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                if (!isHidden) {
                    MenuRow("Edit Home Screen", Icons.Rounded.GridView, Color.White) {
                        onDismiss()
                        onEditHomeScreen()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    MenuRow("Add to Folder", Icons.Rounded.CreateNewFolder, Color.White) {
                        onDismiss()
                        onAddToFolder()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                }

                MenuRow("Change Icon", Icons.Rounded.Image, Color.White) {
                    onDismiss()
                    onChangeIcon()
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                if (isOnHome && !isHidden) {
                    MenuRow("Remove from Home", Icons.Rounded.RemoveCircleOutline, Color.White) {
                        onDismiss()
                        onRemoveFromHome()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                }

                MenuRow("App Info", Icons.Rounded.Info, Color.White) {
                    onDismiss()
                    onAppInfo()
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                MenuRow("Uninstall", Icons.Rounded.Delete, Color(0xFFFF453A)) {
                    onDismiss()
                    onUninstall()
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = tint,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}
