package com.songguomusic.app.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.songguomusic.app.ui.theme.SongText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.songguomusic.app.data.model.MusicSource
import com.songguomusic.app.data.model.PlaybackQuality
import com.songguomusic.app.data.model.defaultPlaybackQuality
import com.songguomusic.app.data.model.playbackQualityOptions
import com.songguomusic.app.ui.components.settingsDetailSurface

@Composable
internal fun DefaultPlaybackQualitySetting(
    qualities: Map<MusicSource, PlaybackQuality>,
    onSelect: (MusicSource, PlaybackQuality) -> Unit,
) {
    val menuInk = Color(0xFF243438)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
            Text("默认播放音质", style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium)
            Text("分别设置各音源；新播放的歌曲生效，当前歌曲保持不变。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        listOf(MusicSource.NETEASE, MusicSource.QQ, MusicSource.KUGOU).forEach { source ->
            val options = remember(source) { playbackQualityOptions(source).filter { it.isAvailable } }
            val selected = qualities[source] ?: defaultPlaybackQuality(source)
            val label = options.firstOrNull { it.quality == selected }?.title ?: selected.name
            var expanded by remember(source) { mutableStateOf(false) }
            Box(Modifier.fillMaxWidth().settingsDetailSurface(RoundedCornerShape(22.dp))) {
                Row(
                    Modifier.fillMaxWidth().testTag("settings_default_quality_${source.name.lowercase()}")
                        .clickable(role = Role.Button) { expanded = true }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(source.displayName, Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.width(10.dp))
                    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.heightIn(max = 360.dp).testTag("settings_default_quality_menu_${source.name.lowercase()}"),
                ) {
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(option.title, color = menuInk)
                                    Text(option.subtitle, style = MaterialTheme.typography.bodySmall,
                                        color = menuInk.copy(alpha = .70f))
                                }
                            },
                            trailingIcon = {
                                if (selected == option.quality) Icon(Icons.Filled.Check,
                                    contentDescription = null, tint = menuInk)
                            },
                            onClick = {
                                expanded = false
                                onSelect(source, option.quality)
                            },
                            modifier = Modifier.testTag("settings_default_quality_${source.name.lowercase()}_${option.quality.name.lowercase()}"),
                        )
                    }
                }
            }
        }
    }
}
