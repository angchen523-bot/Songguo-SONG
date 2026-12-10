package com.songguomusic.app.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.songguomusic.app.MainActivity
import com.songguomusic.app.R

/** A standard Live Update request. SystemUI decides whether to show its status chip or island. */
internal class StatusLyricNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var visible = false

    fun show(line: String) {
        if (Build.VERSION.SDK_INT < 36 || line.isBlank()) { hide(); return }
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL_ID, "状态栏歌词", NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { setSound(null, null); enableVibration(false) })
        val openApp = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("松果 SONG · 正在播放")
            .setContentText(line)
            .setStyle(Notification.BigTextStyle().bigText(line))
            // Keep a six-cell chip so short Chinese lines do not resize the island.
            .setShortCriticalText(line.take(6).padEnd(6, '\u3000'))
            .setContentIntent(openApp)
            .setShowWhen(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setRequestPromotedOngoing(true)
            .build()
        if (!visible) {
            Log.i("SongStatusLyric", "promotionAllowed=${manager.canPostPromotedNotifications()} " +
                "promotable=${notification.hasPromotableCharacteristics()}")
        }
        manager.notify(NOTIFICATION_ID, notification)
        visible = true
    }

    fun hide() {
        if (visible) manager.cancel(NOTIFICATION_ID)
        visible = false
    }

    private companion object {
        const val CHANNEL_ID = "song_status_lyrics_v1"
        const val NOTIFICATION_ID = 19_029
    }
}
