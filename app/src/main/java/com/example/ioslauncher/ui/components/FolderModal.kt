package com.example.ioslauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.model.IconStyleMode

@Composable
fun FolderModal(
    folderName: String,
    apps: List<AppItem>,
    glassiness: Float,
    badgeStyle: BadgeStyle,
    effectiveIconStyle: IconStyleMode,
    largeIcons: Boolean,
    lockedAppIds: Set<String>,
    customIconIds: Set<String> = emptySet(),
    onRename: (String) -> Unit,
    onLaunchApp: (AppItem, Rect?) -> Unit,
    onRemoveAppFromFolder: (AppItem) -> Unit,
    onAddAppsClick: () -> Unit,
    onDismiss: () -> Unit
) {
    var editingName by remember(folderName) { mutableStateOf(folderName) }
    var manageMode by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable {
                onRename(editingName.trim().ifEmpty { "Folder" })
                onDismiss()
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clickable(enabled = false) {}
        ) {
            BasicTextField(
                value = editingName,
                onValueChange = { editingName = it.take(20) },
                singleLine = true,
                cursorBrush = SolidColor(Color.White),
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 420.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(32.dp),
                        glassiness = (glassiness + 0.16f).coerceIn(0.32f, 0.80f),
                        baseColor = Color(0xFF1F1C1E),
                        borderWidth = 1.dp,
                        cornerRadius = 32.dp
                    )
                    .padding(14.dp)
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(6.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(apps, key = { it.id }) { app ->
                        AppIconView(
                            app = app,
                            showLabel = true,
                            largeIcon = largeIcons,
                            badgeStyle = badgeStyle,
                            effectiveIconStyle = effectiveIconStyle,
                            isCustomIcon = app.id in customIconIds,
                            isLocked = app.id in lockedAppIds,
                            isJiggleMode = manageMode,
                            onTap = { rect ->
                                onRename(editingName.trim().ifEmpty { "Folder" })
                                onLaunchApp(app, rect)
                            },
                            onLongPress = { manageMode = !manageMode },
                            onRemoveBadgeTap = { onRemoveAppFromFolder(app) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onAddAppsClick,
                    modifier = Modifier
                        .size(44.dp)
                        .liquidGlass(RoundedCornerShape(22.dp), 0.34f, Color.White)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add apps", tint = Color.White)
                }
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .liquidGlass(
                            RoundedCornerShape(22.dp),
                            if (manageMode) 0.55f else 0.30f,
                            Color.White
                        )
                        .clickable { manageMode = !manageMode }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (manageMode) "Done" else "Edit",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = {
                        onRename(editingName.trim().ifEmpty { "Folder" })
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .liquidGlass(RoundedCornerShape(22.dp), 0.34f, Color.White)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}
