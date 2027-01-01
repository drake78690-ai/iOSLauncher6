package com.example.ioslauncher.ui.widgets

import android.graphics.Bitmap
import android.os.BatteryManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ioslauncher.media.NowPlayingRepository
import com.example.ioslauncher.media.NowPlayingState
import com.example.ioslauncher.ui.glass.LiquidGlassConfig
import com.example.ioslauncher.ui.glass.liquidGlassSurface
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NowPlayingSmartStack(
    config: LiquidGlassConfig,
    tiltOffset: Offset,
    nextCalendarEvent: String?,
    hasCalendarPermission: Boolean,
    onRequestCalendarPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isSystemDark = isSystemInDarkTheme()
    val nowPlaying by NowPlayingRepository.state.collectAsState()
    val pagerState = rememberPagerState(pageCount = { 3 })

    LaunchedEffect(Unit) {
        NowPlayingRepository.refreshAccessFlag(context)
    }

    val accentTint = remember(nowPlaying.artwork) {
        nowPlaying.artwork?.let { computeDominantColor(it) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .liquidGlassSurface(
                config = config,
                tiltOffset = tiltOffset,
                isSystemDark = isSystemDark,
                cornerRadius = 28.dp,
                customAccent = if (pagerState.currentPage == 0) accentTint else null
            )
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 18.dp)
        ) { page ->
            when (page) {
                0 -> NowPlayingCard(
                    state = nowPlaying,
                    onEnableAccess = { NowPlayingRepository.openNotificationAccessSettings(context) },
                    onOpenPlayer = { NowPlayingRepository.openActivePlayer(context) }
                )
                1 -> CalendarGlanceCard(
                    nextEvent = nextCalendarEvent,
                    hasPermission = hasCalendarPermission,
                    onRequestPermission = onRequestCalendarPermission
                )
                else -> ClockBatteryCard()
            }
        }

        // Side stack page dots (iOS Smart Stack indicator)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            repeat(3) { index ->
                val active = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .size(if (active) 6.dp else 4.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) Color.White else Color.White.copy(alpha = 0.35f)
                        )
                )
            }
        }
    }
}

@Composable
private fun NowPlayingCard(
    state: NowPlayingState,
    onEnableAccess: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var livePosition by remember(state.positionMs, state.lastPositionUpdateElapsedMs, state.isPlaying) {
        mutableLongStateOf(state.positionMs)
    }

    LaunchedEffect(state.isPlaying, state.positionMs, state.durationMs, state.lastPositionUpdateElapsedMs) {
        if (!state.isPlaying || state.durationMs <= 0L) {
            livePosition = state.positionMs
            return@LaunchedEffect
        }
        while (true) {
            val delta = (SystemClock.elapsedRealtime() - state.lastPositionUpdateElapsedMs).coerceAtLeast(0L)
            livePosition = (state.positionMs + delta).coerceAtMost(state.durationMs)
            delay(500L)
        }
    }

    if (!state.hasListenerAccess) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onEnableAccess)
                .padding(18.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFF93C5FD))
                Spacer(Modifier.width(8.dp))
                Text("Now Playing", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Tap to grant Notification Access for live Spotify, YouTube Music & system playback controls.",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.72f),
                lineHeight = 16.sp
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = state.hasActiveSession, onClick = onOpenPlayer)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (state.artwork != null) {
                    Image(
                        bitmap = state.artwork.asImageBitmap(),
                        contentDescription = state.album,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    state.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    state.artist.ifBlank { if (state.hasActiveSession) state.album else "Tap a music app to start" },
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (state.durationMs > 0L) {
            LinearProgressIndicator(
                progress = { (livePosition.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) },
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
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    NowPlayingRepository.skipPrevious()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
            }
            Spacer(Modifier.width(18.dp))
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    NowPlayingRepository.togglePlayPause()
                },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(18.dp))
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    NowPlayingRepository.skipNext()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
            }
        }
    }
}

@Composable
private fun CalendarGlanceCard(
    nextEvent: String?,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit
) {
    val dateLabel = remember {
        SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date())
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = !hasPermission, onClick = onRequestPermission)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(dateLabel.uppercase(Locale.getDefault()), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFB7185))
        }
        Text(
            text = when {
                !hasPermission -> "Tap to grant Calendar permission & sync live events"
                !nextEvent.isNullOrBlank() -> nextEvent
                else -> "No upcoming events today"
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Swipe up or down for Now Playing & Battery",
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.56f)
        )
    }
}

@Composable
private fun ClockBatteryCard() {
    val context = LocalContext.current
    val timeText = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val batteryPct = remember {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: -1
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(timeText, fontSize = 36.sp, fontWeight = FontWeight.Light, color = Color.White)
            Text("Smart Stack Glance", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
        }
        if (batteryPct >= 0) {
            Column(horizontalAlignment = Alignment.End) {
                Text("$batteryPct%", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF34D399))
                Text("Battery", fontSize = 11.sp, color = Color.White.copy(alpha = 0.62f))
            }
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
