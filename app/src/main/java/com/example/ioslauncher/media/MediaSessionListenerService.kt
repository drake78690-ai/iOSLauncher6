package com.example.ioslauncher.media

import android.content.ComponentName
import android.service.notification.NotificationListenerService

/**
 * Unregistered compatibility wrapper kept for reference.
 * In the merged build, AndroidManifest.xml registers only BadgeNotificationListener,
 * which delegates live MediaSession tracking to NowPlayingRepository so ColorOS shows
 * a single Notification Access entry.
 */
class MediaSessionListenerService : NotificationListenerService() {

    private val componentName by lazy {
        ComponentName(this, MediaSessionListenerService::class.java)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NowPlayingRepository.attach(this, componentName)
    }

    override fun onListenerDisconnected() {
        NowPlayingRepository.detach(hasAccess = false)
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        NowPlayingRepository.detach(hasAccess = false)
        super.onDestroy()
    }
}
