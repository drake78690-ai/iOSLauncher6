package com.example.ioslauncher.ui.components

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.data.AgendaEvent
import com.example.ioslauncher.data.BatteryState
import com.example.ioslauncher.data.WidgetDataProvider
import com.example.ioslauncher.media.NowPlayingRepository
import com.example.ioslauncher.ui.glass.lerpColor
import com.example.ioslauncher.ui.theme.WidgetCardShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeWidgetsRow(
    provider: WidgetDataProvider,
    glassiness: Float,
    useGpsWeather: Boolean,
    onToggleGpsWeather: (Boolean) -> Unit,
    quickNote: String,
    onSaveNote: (String) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    calendarRefreshKey: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val battery by provider.observeBattery().collectAsState(initial = BatteryState())
    val media by NowPlayingRepository.state.collectAsState()
    var weather by remember { mutableStateOf(provider.getCachedWeather()) }
    var events by remember { mutableStateOf<List<AgendaEvent>>(emptyList()) }
    var stats by remember { mutableStateOf(provider.loadDeviceStats()) }
    var hasCalendarPerm by remember { mutableStateOf(provider.hasCalendarPermission()) }

    var showWeatherDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(useGpsWeather) {
        weather = provider.fetchLiveWeather(useGps = useGpsWeather)
    }

    LaunchedEffect(calendarRefreshKey) {
        hasCalendarPerm = provider.hasCalendarPermission()
        events = provider.loadTodayEvents()
        stats = provider.loadDeviceStats()
        NowPlayingRepository.refreshAccessFlag(context)
    }

    var livePositionMs by remember(media.positionMs, media.lastPositionUpdateElapsedMs, media.isPlaying) {
        mutableLongStateOf(media.positionMs)
    }
    LaunchedEffect(media.isPlaying, media.positionMs, media.durationMs, media.lastPositionUpdateElapsedMs) {
        if (!media.isPlaying || media.durationMs <= 0L) {
            livePositionMs = media.positionMs
            return@LaunchedEffect
        }
        while (true) {
            val delta = (SystemClock.elapsedRealtime() - media.lastPositionUpdateElapsedMs).coerceAtLeast(0L)
            livePositionMs = (media.positionMs + delta).coerceAtMost(media.durationMs)
            delay(500L)
        }
    }

    val dominantArtColor = remember(media.artwork) {
        media.artwork?.let { computeDominantColor(it) }
    }

    val dayFormat = remember { SimpleDateFormat("EEEE", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("d", Locale.getDefault()) }
    val now = remember { Date() }

    val leftPager = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val rightPager = rememberPagerState(initialPage = 0, pageCount = { 2 })

    val leftBaseColor = if (leftPager.currentPage == 1 && dominantArtColor != null) {
        lerpColor(Color(0xFF1A1618), dominantArtColor, 0.34f)
    } else {
        Color(0xFF1F1215)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Smart Stack 1: Weather ↕ Live Now Playing (album-art tint + live progress) ↕ Quick Note
        Box(
            modifier = Modifier
                .weight(1f)
                .height(152.dp)
                .liquidGlass(
                    shape = WidgetCardShape,
                    glassiness = (glassiness + 0.14f).coerceIn(0.18f, 0.80f),
                    baseColor = leftBaseColor,
                    cornerRadius = 24.dp
                )
        ) {
            VerticalPager(state = leftPager, modifier = Modifier.fillMaxSize()) { page ->
                when (page) {
                    0 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { showWeatherDialog = true }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = weather.city,
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = weatherIconFor(weather.condition),
                                    contentDescription = weather.condition,
                                    tint = Color(0xFFFFD60A),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "${weather.temp}°",
                                color = Color.White,
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Light,
                                lineHeight = 46.sp
                            )
                            Text(
                                text = weather.condition,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                    1 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable {
                                    if (!media.hasListenerAccess) {
                                        NowPlayingRepository.openNotificationAccessSettings(context)
                                    } else {
                                        NowPlayingRepository.openActivePlayer(context)
                                    }
                                }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val artBitmap = remember(media.artwork) {
                                    media.artwork?.asImageBitmap()
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(0.6.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (artBitmap != null) {
                                        Image(
                                            bitmap = artBitmap,
                                            contentDescription = media.album.ifBlank { "Album Art" },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = media.title,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (!media.hasListenerAccess) {
                                            "Tap to allow access"
                                        } else {
                                            media.artist.ifBlank { media.album.ifBlank { "Now Playing" } }
                                        },
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (media.durationMs > 0L) {
                                LinearProgressIndicator(
                                    progress = { (livePositionMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape),
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = 0.22f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        NowPlayingRepository.skipPrevious()
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SkipPrevious,
                                        contentDescription = "Previous",
                                        tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (media.hasActiveSession) {
                                            NowPlayingRepository.togglePlayPause()
                                        } else if (!media.hasListenerAccess) {
                                            NowPlayingRepository.openNotificationAccessSettings(context)
                                        } else {
                                            NowPlayingRepository.openActivePlayer(context)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f))
                                ) {
                                    Icon(
                                        if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (media.isPlaying) "Pause" else "Play",
                                        tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        NowPlayingRepository.skipNext()
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SkipNext,
                                        contentDescription = "Next",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { showNoteDialog = true }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = Color(0xFFFFD60A),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Quick Note",
                                    color = Color(0xFFFFD60A),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = quickNote.ifBlank { "Tap to jot a quick note..." },
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 13.5.sp,
                                lineHeight = 18.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                            )
                            Text(
                                text = "Tap to edit",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }
            StackDots(
                count = 3,
                selected = leftPager.currentPage,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp)
            )
        }

        // Smart Stack 2: Calendar ↕ Battery & Stats
        Box(
            modifier = Modifier
                .weight(1f)
                .height(152.dp)
                .liquidGlass(
                    shape = WidgetCardShape,
                    glassiness = (glassiness + 0.14f).coerceIn(0.18f, 0.80f),
                    baseColor = Color(0xFF1F1C1E),
                    cornerRadius = 24.dp
                )
        ) {
            VerticalPager(state = rightPager, modifier = Modifier.fillMaxSize()) { page ->
                if (page == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                if (!hasCalendarPerm) onRequestCalendarPermission()
                                else showCalendarDialog = true
                            }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = dayFormat.format(now).uppercase(),
                                    color = Color(0xFFFF6961),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = dateFormat.format(now),
                                    color = Color.White,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Light,
                                    lineHeight = 38.sp
                                )
                            }
                            Icon(
                                Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        if (!hasCalendarPerm) {
                            Text(
                                text = "Tap to allow Calendar",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        } else if (events.isEmpty()) {
                            Text(
                                text = "No events today",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                events.take(2).forEach { ev ->
                                    Text(
                                        text = "${ev.timeLabel} · ${ev.title}",
                                        color = Color.White.copy(alpha = 0.90f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val storageRatio = (stats.storageUsedGb / stats.storageTotalGb.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val ramRatio = (stats.ramUsedGb / stats.ramTotalGb.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                stats = provider.loadDeviceStats()
                                showStatsDialog = true
                            }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = if (battery.isCharging) Color(0xFF30D158) else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${battery.level}%",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = if (battery.isCharging) "Charging" else "Battery",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.sp
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Storage", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                                Text(
                                    "${stats.storageUsedGb.toInt()}/${stats.storageTotalGb.toInt()} GB",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                            }
                            LinearProgressIndicator(
                                progress = { storageRatio },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = Color(0xFF0A84FF),
                                trackColor = Color.White.copy(alpha = 0.16f)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("RAM", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                                Text(
                                    String.format(Locale.US, "%.1f/%.0f GB", stats.ramUsedGb, stats.ramTotalGb),
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ramRatio },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = Color(0xFF30D158),
                                trackColor = Color.White.copy(alpha = 0.16f)
                            )
                        }
                    }
                }
            }
            StackDots(
                count = 2,
                selected = rightPager.currentPage,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp)
            )
        }
    }

    if (showWeatherDialog) {
        AlertDialog(
            onDismissRequest = { showWeatherDialog = false },
            containerColor = Color(0xFF1F1C1E),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${weather.city} · ${weather.temp}°C")
                    IconButton(onClick = {
                        scope.launch { weather = provider.fetchLiveWeather(useGps = useGpsWeather) }
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${weather.condition}  ·  Feels ${weather.feelsLike}°  ·  Humidity ${weather.humidity}%  ·  Wind ${weather.windKmh} km/h",
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF0A84FF),
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Use Device Location", fontSize = 13.sp)
                        }
                        Switch(
                            checked = useGpsWeather,
                            onCheckedChange = { onToggleGpsWeather(it) }
                        )
                    }
                    if (weather.forecast.isNotEmpty()) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                        weather.forecast.forEach { day ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(day.dayLabel, modifier = Modifier.width(64.dp), fontWeight = FontWeight.Medium)
                                Icon(
                                    imageVector = weatherIconFor(day.condition),
                                    contentDescription = day.condition,
                                    tint = Color(0xFFFFD60A),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "${day.minTemp}° / ${day.maxTemp}°",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWeatherDialog = false }) { Text("Close") }
            }
        )
    }

    if (showNoteDialog) {
        var draft by remember(quickNote) { mutableStateOf(quickNote) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            containerColor = Color(0xFF1F1C1E),
            titleContentColor = Color.White,
            title = { Text("Quick Note") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    placeholder = { Text("Write a note...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFFD60A),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        cursorColor = Color(0xFFFFD60A)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveNote(draft)
                    showNoteDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCalendarDialog) {
        AlertDialog(
            onDismissRequest = { showCalendarDialog = false },
            containerColor = Color(0xFF1F1C1E),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Today's Schedule") },
            text = {
                if (events.isEmpty()) {
                    Text("No events scheduled for today.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        events.forEach { ev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ev.title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(ev.timeLabel, color = Color(0xFFFF6961), fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCalendarDialog = false }) { Text("Done") }
            }
        )
    }

    if (showStatsDialog) {
        AlertDialog(
            onDismissRequest = { showStatsDialog = false },
            containerColor = Color(0xFF1F1C1E),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = Color(0xFF30D158))
                    Text("Device Status")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Battery: ${battery.level}% (${if (battery.isCharging) "Charging" else "Discharging"})")
                    Text("Storage used: ${String.format(Locale.US, "%.1f", stats.storageUsedGb)} GB of ${stats.storageTotalGb.toInt()} GB")
                    Text("RAM in use: ${String.format(Locale.US, "%.1f", stats.ramUsedGb)} GB of ${String.format(Locale.US, "%.1f", stats.ramTotalGb)} GB")
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatsDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun StackDots(count: Int, selected: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { idx ->
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = if (idx == selected) 10.dp else 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (idx == selected) 0.92f else 0.30f))
            )
        }
    }
}

private fun computeDominantColor(bitmap: Bitmap): Color {
    val scaled = Bitmap.createScaledBitmap(bitmap, 8, 8, false)
    var r = 0L; var g = 0L; var b = 0L; var count = 0L
    for (y in 0 until scaled.height) {
        for (x in 0 until scaled.width) {
            val px = scaled.getPixel(x, y)
            r += (px shr 16) and 0xFF
            g += (px shr 8) and 0xFF
            b += px and 0xFF
            count++
        }
    }
    if (scaled != bitmap) scaled.recycle()
    if (count == 0L) return Color(0xFF4DA3FF)
    return Color((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
}

private fun weatherIconFor(cond: String): ImageVector = when {
    cond.contains("Thunder", true) -> Icons.Rounded.Thunderstorm
    cond.contains("Rain", true) || cond.contains("Shower", true) -> Icons.Rounded.WaterDrop
    cond.contains("Cloud", true) || cond.contains("Fog", true) -> Icons.Rounded.Cloud
    else -> Icons.Rounded.WbSunny
}
