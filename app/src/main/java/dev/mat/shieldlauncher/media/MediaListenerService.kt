package dev.mat.shieldlauncher.media

import android.service.notification.NotificationListenerService

/** Exists only so the launcher may read active media sessions; ignores notifications. */
class MediaListenerService : NotificationListenerService()
