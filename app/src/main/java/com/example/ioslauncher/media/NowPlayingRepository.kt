package com.example.ioslauncher.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

data class NowPlayingState(
    val hasListenerAccess: Boolean = false,
    val hasActiveSession: Boolean = false,
    val packageName: String? = null,
    val title: String = "Nothing Playing",
    val artist: String = "Tap to open music",
    val album: String = "",
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val lastPositionUpdateElapsedMs: Long = 0L
)

/**
 * Single source of truth for active MediaSessions across all widgets & screens.
 * Attached from BadgeNotificationListener so ColorOS only displays one Notification Access toggle.
 */
object NowPlayingRepository {
    private val _state = MutableStateFlow(NowPlayingState())
    val state: StateFlow<NowPlayingState> = _state.asStateFlow()

    @Volatile
    private var activeControllerRef: WeakReference<MediaController>? = null

    private var mediaSessionManager: MediaSessionManager? = null
    private var listenerComponent: ComponentName? = null
    private val registeredControllers = linkedMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        syncControllers(controllers.orEmpty())
        publishBestController()
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun refreshAccessFlag(context: Context) {
        val granted = isNotificationAccessGranted(context)
        if (_state.value.hasListenerAccess != granted) {
            _state.value = _state.value.copy(hasListenerAccess = granted)
        }
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun attach(context: Context, listenerComponent: ComponentName) {
        val appCtx = context.applicationContext
        if (!isNotificationAccessGranted(appCtx)) {
            detach(hasAccess = false)
            return
        }

        val msm = appCtx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        this.mediaSessionManager = msm
        this.listenerComponent = listenerComponent
        refreshAccessFlag(appCtx)

        try {
            runCatching { msm.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
            msm.addOnActiveSessionsChangedListener(sessionsChangedListener, listenerComponent)
            val current = msm.getActiveSessions(listenerComponent).orEmpty()
            syncControllers(current)
            publishBestController()
        } catch (_: SecurityException) {
            detach(hasAccess = false)
        } catch (_: Exception) {
            clearSession(hasAccess = isNotificationAccessGranted(appCtx))
        }
    }

    fun refreshControllers() {
        val msm = mediaSessionManager ?: return
        val cn = listenerComponent ?: return
        try {
            syncControllers(msm.getActiveSessions(cn).orEmpty())
            publishBestController()
        } catch (_: SecurityException) {
            detach(hasAccess = false)
        } catch (_: Exception) {
            // Leave last valid state intact on transient binder glitches
        }
    }

    fun detach(hasAccess: Boolean = false) {
        runCatching {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        registeredControllers.values.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
        registeredControllers.clear()
        clearSession(hasAccess = hasAccess)
    }

    private fun syncControllers(controllers: List<MediaController>) {
        val activeTokens = controllers.map { it.sessionToken }.toSet()
        val iterator = registeredControllers.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in activeTokens) {
                runCatching { entry.value.first.unregisterCallback(entry.value.second) }
                iterator.remove()
            }
        }

        controllers.forEach { controller ->
            if (!registeredControllers.containsKey(controller.sessionToken)) {
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        publishBestController(preferred = controller)
                    }

                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        publishBestController(preferred = controller)
                    }

                    override fun onSessionDestroyed() {
                        registeredControllers.remove(controller.sessionToken)
                        publishBestController()
                    }
                }
                runCatching {
                    controller.registerCallback(cb)
                    registeredControllers[controller.sessionToken] = controller to cb
                }
            }
        }
    }

    private fun publishBestController(preferred: MediaController? = null) {
        val candidates = registeredControllers.values.map { it.first }
        if (candidates.isEmpty()) {
            clearSession(hasAccess = true)
            return
        }

        val ordered = buildList {
            if (preferred != null && candidates.any { it.sessionToken == preferred.sessionToken }) {
                add(preferred)
            }
            candidates.filter { it.sessionToken != preferred?.sessionToken }.forEach { add(it) }
        }

        val chosen = ordered.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: ordered.firstOrNull { !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() }
            ?: ordered.first()

        val meta = chosen.metadata
        val pb = chosen.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Playing Media"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val artwork = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING

        updateController(
            controller = chosen,
            newState = NowPlayingState(
                hasListenerAccess = true,
                hasActiveSession = true,
                packageName = chosen.packageName,
                title = title,
                artist = artist,
                album = album,
                artwork = artwork,
                isPlaying = isPlaying,
                durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L,
                positionMs = pb?.position?.coerceAtLeast(0L) ?: 0L,
                lastPositionUpdateElapsedMs = pb?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime()
            )
        )
    }

    internal fun updateController(controller: MediaController?, newState: NowPlayingState) {
        activeControllerRef = controller?.let { WeakReference(it) }
        _state.value = newState
    }

    internal fun clearSession(hasAccess: Boolean) {
        activeControllerRef = null
        _state.value = NowPlayingState(hasListenerAccess = hasAccess)
    }

    fun togglePlayPause() {
        val controller = activeControllerRef?.get() ?: return
        if (_state.value.isPlaying) controller.transportControls.pause()
        else controller.transportControls.play()
    }

    fun skipNext() {
        activeControllerRef?.get()?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeControllerRef?.get()?.transportControls?.skipToPrevious()
    }

    fun openActivePlayer(context: Context) {
        val pkg = _state.value.packageName
        if (!pkg.isNullOrBlank()) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                runCatching {
                    context.startActivity(launch)
                    return
                }
            }
        }
        val musicIntent = Intent.makeMainSelectorActivity(
            Intent.ACTION_MAIN,
            Intent.CATEGORY_APP_MUSIC
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(musicIntent) }
    }
}
