package com.songguomusic.app.data.remote

import android.service.notification.NotificationListenerService

/**
 * Android requires an enabled notification listener to inspect another app's active media
 * session. This service does not inspect or store notification contents.
 */
class NeteaseQueueAccessService : NotificationListenerService()
