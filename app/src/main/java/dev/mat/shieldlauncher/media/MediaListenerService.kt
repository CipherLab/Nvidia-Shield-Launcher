package dev.mat.shieldlauncher.media

import android.service.notification.NotificationListenerService
import dev.mat.shieldlauncher.LauncherApp

/**
 * Lets the launcher read active media sessions, and keeps the watch-history recorder
 * running while other apps are in front. Ignores notifications.
 */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        (application as LauncherApp).run { nowPlaying.start(); musicMemory }
    }
}
