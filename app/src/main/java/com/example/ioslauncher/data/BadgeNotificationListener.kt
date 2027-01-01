package com.example.ioslauncher.data

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.ioslauncher.media.NowPlayingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Unified NotificationListenerService powering BOTH icon notification badges
 * and live Now Playing controls via NowPlayingRepository.
 */
class BadgeNotificationListener : NotificationListenerService() {

    companion object {
        private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()
    }

    private val componentName by lazy {
        ComponentName(this, BadgeNotificationListener::class.java)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshBadges()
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

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshBadges()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshBadges()
    }

    private fun refreshBadges() {
        val active = try {
            activeNotifications ?: return
        } catch (_: Exception) {
            return
        }

        val counts = mutableMapOf<String, Int>()
        for (sbn in active) {
            val isOngoing = (sbn.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
            val isGroupSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isOngoing || isGroupSummary) continue
            val pkg = sbn.packageName
            counts[pkg] = (counts[pkg] ?: 0) + 1
        }
        _badgeCounts.value = counts
    }
}

fun isNotificationAccessEnabled(context: Context): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)
}

fun openNotificationAccessSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(intent) }
}
