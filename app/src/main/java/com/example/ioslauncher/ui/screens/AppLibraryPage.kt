package com.example.ioslauncher.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.model.AppItem
import com.example.ioslauncher.model.BadgeStyle
import com.example.ioslauncher.model.IconStyleMode
import com.example.ioslauncher.ui.components.AppIconView
import com.example.ioslauncher.ui.components.liquidGlass
import com.example.ioslauncher.ui.theme.AppSquircleShape

@Composable
fun AppLibraryPage(
    visibleApps: List<AppItem>,
    hiddenApps: List<AppItem>,
    glassiness: Float,
    badgeStyle: BadgeStyle,
    effectiveIconStyle: IconStyleMode,
    largeIcons: Boolean,
    lockedAppIds: Set<String>,
    customIconIds: Set<String> = emptySet(),
    onLaunchApp: (AppItem, Rect?) -> Unit,
    onLongPressApp: (AppItem, Rect?) -> Unit,
    onRequestUnlockHidden: (() -> Unit) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var expandedCategory by remember { mutableStateOf<Pair<String, List<AppItem>>?>(null) }
    var hiddenUnlockedOpen by remember { mutableStateOf(false) }

    val grouped = remember(visibleApps) {
        visibleApps.groupBy { it.categoryName }.entries.sortedByDescending { it.value.size }
    }

    val alphabetical = remember(visibleApps, searchQuery) {
        val list = if (searchQuery.isBlank()) visibleApps
        else visibleApps.filter { it.label.contains(searchQuery.trim(), ignoreCase = true) }
        list.sortedBy { it.label.lowercase() }
            .groupBy { it.label.firstOrNull()?.uppercaseChar()?.toString() ?: "#" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("App Library", color = Color.White.copy(alpha = 0.65f)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Black.copy(alpha = 0.42f),
                    unfocusedContainerColor = Color.Black.copy(alpha = 0.34f),
                    focusedBorderColor = Color.White.copy(alpha = 0.42f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (searchQuery.isNotBlank()) {
                // Alphabetical A-Z list
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    alphabetical.forEach { (letter, appsInLetter) ->
                        item(key = "hdr_$letter") {
                            Text(
                                text = letter,
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(appsInLetter, key = { it.id }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black.copy(alpha = 0.30f))
                                    .clickable { onLaunchApp(app, null) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = app.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(AppSquircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        app.label,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        app.categoryName,
                                        color = Color.White.copy(alpha = 0.56f),
                                        fontSize = 11.5.sp
                                    )
                                }
                                if (app.id in lockedAppIds) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color(0xFFFFD60A), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                // Category Cards grid + Hidden vault footer card
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(grouped, key = { it.key }) { (category, appsInCat) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedCategory = category to appsInCat },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(172.dp)
                                    .liquidGlass(
                                        shape = RoundedCornerShape(28.dp),
                                        glassiness = (glassiness + 0.14f).coerceIn(0.24f, 0.78f),
                                        baseColor = Color(0xFF1F1C1E),
                                        borderWidth = 0.9.dp,
                                        cornerRadius = 28.dp
                                    )
                                    .padding(14.dp)
                            ) {
                                val topThree = appsInCat.take(3)
                                val extraCount = (appsInCat.size - 3).coerceAtLeast(0)
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        topThree.getOrNull(0)?.let {
                                            CategoryTileIcon(it) { r -> onLaunchApp(it, r) }
                                        }
                                        topThree.getOrNull(1)?.let {
                                            CategoryTileIcon(it) { r -> onLaunchApp(it, r) }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        topThree.getOrNull(2)?.let {
                                            CategoryTileIcon(it) { r -> onLaunchApp(it, r) }
                                        }
                                        if (extraCount > 0) {
                                            // Tapping opens full category modal!
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(AppSquircleShape)
                                                    .background(Color.White.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "+$extraCount",
                                                    color = Color.White,
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.size(56.dp))
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$category (${appsInCat.size})",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Locked Hidden Vault folder at the bottom
                    item(span = { GridItemSpan(2) }, key = "__hidden_vault__") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(24.dp),
                                    glassiness = (glassiness + 0.18f).coerceIn(0.28f, 0.80f),
                                    baseColor = Color(0xFF1A161F),
                                    borderWidth = 0.9.dp
                                )
                                .clickable {
                                    onRequestUnlockHidden { hiddenUnlockedOpen = true }
                                }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color(0xFFBF5AF2).copy(alpha = 0.24f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hidden", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (hiddenApps.isEmpty()) "No hidden apps · Long-press any app → Hide & Lock"
                                    else "${hiddenApps.size} app(s) locked behind biometrics",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expanded Category Modal
        expandedCategory?.let { (catName, catApps) ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable { expandedCategory = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .clickable(enabled = false) {},
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        catName,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 480.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(32.dp),
                                glassiness = (glassiness + 0.20f).coerceIn(0.34f, 0.84f),
                                baseColor = Color(0xFF1F1C1E)
                            )
                            .padding(14.dp)
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(catApps, key = { it.id }) { app ->
                                AppIconView(
                                    app = app,
                                    showLabel = true,
                                    largeIcon = largeIcons,
                                    badgeStyle = badgeStyle,
                                    effectiveIconStyle = effectiveIconStyle,
                                    isCustomIcon = app.id in customIconIds,
                                    isLocked = app.id in lockedAppIds,
                                    onTap = { r ->
                                        expandedCategory = null
                                        onLaunchApp(app, r)
                                    },
                                    onLongPress = { r ->
                                        expandedCategory = null
                                        onLongPressApp(app, r)
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    IconButton(
                        onClick = { expandedCategory = null },
                        modifier = Modifier.size(44.dp).liquidGlass(RoundedCornerShape(22.dp), 0.34f, Color.White)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }
        }

        // Unlocked Hidden Vault Modal
        if (hiddenUnlockedOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { hiddenUnlockedOpen = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .clickable(enabled = false) {},
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFBF5AF2))
                        Text("Hidden Vault", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 440.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(32.dp),
                                glassiness = 0.56f,
                                baseColor = Color(0xFF1A161F)
                            )
                            .padding(16.dp),
                        contentAlignment = if (hiddenApps.isEmpty()) Alignment.Center else Alignment.TopStart
                    ) {
                        if (hiddenApps.isEmpty()) {
                            Text(
                                "No hidden apps.\nLong-press any app → Hide & Lock App.",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.5.sp
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(hiddenApps, key = { it.id }) { app ->
                                    AppIconView(
                                        app = app,
                                        showLabel = true,
                                        largeIcon = largeIcons,
                                        badgeStyle = badgeStyle,
                                        effectiveIconStyle = effectiveIconStyle,
                                        onTap = { r -> onLaunchApp(app, r) },
                                        onLongPress = { r ->
                                            hiddenUnlockedOpen = false
                                            onLongPressApp(app, r)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    IconButton(
                        onClick = { hiddenUnlockedOpen = false },
                        modifier = Modifier.size(44.dp).liquidGlass(RoundedCornerShape(22.dp), 0.34f, Color.White)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTileIcon(
    app: AppItem,
    onTap: (Rect?) -> Unit
) {
    Image(
        bitmap = app.icon,
        contentDescription = app.label,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(56.dp)
            .clip(AppSquircleShape)
            .clickable { onTap(null) }
    )
}
