package com.songguomusic.app.ui.screens.mine

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.songguomusic.app.data.remote.NeteaseAccountRepository
import com.songguomusic.app.data.remote.NeteaseRecentSong
import com.songguomusic.app.data.remote.RemoteMusicRepository
import com.songguomusic.app.data.remote.RemotePlaylist
import com.songguomusic.app.player.PlayerController
import com.songguomusic.app.ui.theme.SongText as Text
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class NeteaseAccountLibraryViewModel @Inject constructor(
    private val account: NeteaseAccountRepository,
    private val remote: RemoteMusicRepository,
    private val player: PlayerController,
) : ViewModel() {
    val playlists = MutableStateFlow<List<RemotePlaylist>>(emptyList())
    val recent = MutableStateFlow<List<NeteaseRecentSong>>(emptyList())
    val loading = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val playingId = MutableStateFlow<Long?>(null)
    private var loadedAccount: Long? = null
    private var refreshedAccount: Long? = null

    init {
        viewModelScope.launch {
            account.session.collect { active ->
                val id = active?.profile?.userId
                if (loadedAccount != id) {
                    loadedAccount = id
                    playlists.value = emptyList()
                    recent.value = emptyList()
                    message.value = null
                    refreshedAccount = null
                }
            }
        }
    }

    fun loadIfNeeded(accountId: Long) {
        if (refreshedAccount != accountId) refresh(force = false)
    }

    fun refresh(force: Boolean = true) {
        if (loading.value) return
        viewModelScope.launch {
            loading.value = true
            message.value = null
            val requestedAccount = account.session.first()?.profile?.userId
            if (requestedAccount == null) {
                message.value = "请先登录网易云音乐"
                loading.value = false
                return@launch
            }
            refreshedAccount = requestedAccount
            val failures = mutableListOf<String>()
            try {
                val all = account.loadPlaylists(forceRefresh = force)
                if (account.session.first()?.profile?.userId == requestedAccount) playlists.value = all
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failures.add(error.message ?: "歌单读取失败")
            }
            try {
                val history = account.loadRecentSongs()
                if (account.session.first()?.profile?.userId == requestedAccount) recent.value = history
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failures.add(error.message ?: "最近播放读取失败")
            } finally {
                if (account.session.first()?.profile?.userId == requestedAccount) {
                    message.value = failures.joinToString("；").ifBlank { null }
                }
                loading.value = false
            }
        }
    }

    fun playRecent(index: Int) {
        if (playingId.value != null) return
        val snapshot = recent.value.map { it.song }
        val selected = snapshot.getOrNull(index) ?: return
        viewModelScope.launch {
            playingId.value = selected.id
            try {
                player.warmTrackForPlayback(selected)
                val resolution = remote.resolvePlayback(selected)
                val playable = resolution.song
                if (playable == null) {
                    message.value = resolution.message ?: "这首歌暂时无法播放"
                } else {
                    player.playOnlineQueue(snapshot, index, playable, "网易云最近播放")
                    message.value = resolution.message
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message.value = error.message ?: "播放失败"
            } finally {
                playingId.value = null
            }
        }
    }
}

@Composable
internal fun NeteaseAccountLibrarySection(
    onOpenPlaylist: (Long) -> Unit,
    isPageActive: Boolean,
    accountId: Long?,
    viewModel: NeteaseAccountLibraryViewModel = hiltViewModel(),
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val playingId by viewModel.playingId.collectAsStateWithLifecycle()
    var showRecent by remember { mutableStateOf(false) }
    LaunchedEffect(isPageActive, accountId) {
        if (isPageActive && accountId != null) viewModel.loadIfNeeded(accountId)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text("网易云音乐库", style = MaterialTheme.typography.titleMedium)
        Text("账号歌单与云端最近播放（包含已同步的手机、电脑记录）",
            style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { showRecent = false }) { Text("全部歌单 · ${playlists.size}") }
        TextButton(onClick = { showRecent = true }) { Text("最近播放 · ${recent.size}") }
        if (showRecent) {
            LazyColumn(Modifier.fillMaxWidth().height(360.dp)) {
                itemsIndexed(recent, key = { index, _ -> index }) { index, item ->
                    TextButton(onClick = { viewModel.playRecent(index) }, enabled = playingId == null) {
                        Text("${index + 1}. ${item.song.title} · ${item.song.artist}")
                    }
                }
            }
        } else {
            playlists.forEach { playlist ->
                TextButton(onClick = { onOpenPlaylist(playlist.id) }) {
                    Text("${playlist.name} · ${playlist.trackCount} 首")
                }
            }
        }
        if (loading) Text("正在同步网易云音乐库…")
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        TextButton(onClick = { viewModel.refresh() }, enabled = !loading) { Text("刷新网易云") }
    }
}
