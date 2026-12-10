package com.songguomusic.app.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.songguomusic.app.data.remote.NeteaseExternalQueueReader
import com.songguomusic.app.data.remote.NeteaseExternalQueueState
import com.songguomusic.app.ui.theme.SongText as Text

@Composable
internal fun NeteaseExternalQueueSection() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reader = remember(context) { NeteaseExternalQueueReader(context.applicationContext) }
    var state by remember(reader) { mutableStateOf(reader.read()) }
    DisposableEffect(lifecycleOwner, reader) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state = reader.read()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text("网易云 App 当前播放队列", style = MaterialTheme.typography.titleMedium)
        when (val current = state) {
            NeteaseExternalQueueState.PermissionRequired -> {
                Text("授权“通知使用权”后可读取网易云向系统公开的播放队列。")
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("打开授权设置") }
            }
            NeteaseExternalQueueState.NoActiveSession ->
                Text("没有检测到网易云 App 的活动播放会话。")
            NeteaseExternalQueueState.QueueUnavailable ->
                Text("网易云 App 未向系统公开当前播放队列。")
            is NeteaseExternalQueueState.Available -> {
                if (current.items.isEmpty()) Text("当前播放队列为空。")
                current.items.forEachIndexed { index, item ->
                    val prefix = if (item.id == current.activeQueueId) "▶ " else ""
                    val artist = if (item.artist.isBlank()) "" else " · ${item.artist}"
                    Text(
                        "${prefix}${index + 1}. ${item.title}${artist}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        TextButton(onClick = { state = reader.read() }) { Text("刷新队列") }
    }
}
