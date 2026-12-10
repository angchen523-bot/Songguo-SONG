package com.songguomusic.app.data.remote

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaSessionManager
import androidx.core.app.NotificationManagerCompat

/** The queue is available only when the NetEase app publishes it through its media session. */
internal sealed interface NeteaseExternalQueueState {
    data object PermissionRequired : NeteaseExternalQueueState
    data object NoActiveSession : NeteaseExternalQueueState
    data object QueueUnavailable : NeteaseExternalQueueState
    data class Available(val items: List<NeteaseExternalQueueItem>, val activeQueueId: Long?) :
        NeteaseExternalQueueState
}

internal data class NeteaseExternalQueueItem(
    val id: Long,
    val title: String,
    val artist: String,
)

internal class NeteaseExternalQueueReader(private val context: Context) {
    fun read(): NeteaseExternalQueueState {
        if (context.packageName !in NotificationManagerCompat.getEnabledListenerPackages(context)) {
            return NeteaseExternalQueueState.PermissionRequired
        }
        val sessions = try {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(
                ComponentName(context, NeteaseQueueAccessService::class.java),
            )
        } catch (_: SecurityException) {
            return NeteaseExternalQueueState.PermissionRequired
        }
        val netease = sessions.firstOrNull { it.packageName == "com.netease.cloudmusic" }
            ?: return NeteaseExternalQueueState.NoActiveSession
        val queue = netease.queue ?: return NeteaseExternalQueueState.QueueUnavailable
        return NeteaseExternalQueueState.Available(
            queue.map { item ->
                NeteaseExternalQueueItem(
                    id = item.queueId,
                    title = item.description.title?.toString().orEmpty().ifBlank { "未知歌曲" },
                    artist = item.description.subtitle?.toString().orEmpty(),
                )
            },
            netease.playbackState?.activeQueueItemId,
        )
    }
}
