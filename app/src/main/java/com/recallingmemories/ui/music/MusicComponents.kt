package com.recallingmemories.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.MusicPlatform
import com.recallingmemories.domain.model.MusicSourceKind
import com.recallingmemories.service.MusicArtworkCache
import com.recallingmemories.ui.theme.AppRadius

/** 背景音乐封面：有缓存缩略图时加载本地文件，否则显示纸面音符占位。 */
@Composable
fun MusicCover(
    artworkPath: String?,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp
) {
    val context = LocalContext.current
    val file = remember(artworkPath) { MusicArtworkCache.resolve(context, artworkPath) }
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = "歌曲封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.5f)
                )
            }
        }
    }
}

/** 记忆详情 / 面板通用歌曲卡（只读展示 + 一个动作）。 */
@Composable
fun MusicSummaryCard(
    music: MemoryMusic,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MusicCover(artworkPath = music.artworkPath, size = 46.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = music.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = listOfNotNull(
                    music.artist.takeIf { it.isNotBlank() },
                    music.platform.takeIf { it != MusicPlatform.MANUAL }?.label,
                    supportingText ?: music.sourceKind.label
                ).distinct().joinToString(" · ")
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp)
            }
        }
    }
}

/** 推荐 / 正在播放歌曲的「去 App 听」选择器：只列出已安装的音乐 App，未安装时可复制歌名。 */
@Composable
fun PlatformChooserDialog(
    music: MemoryMusic,
    installedPlatforms: List<MusicPlatform>,
    onSelect: (MusicPlatform) -> Unit,
    onCopyOnly: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("去音乐 App 听") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "《${music.title}》${if (music.artist.isNotBlank()) " - ${music.artist}" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "拾忆不内嵌播放完整歌曲；打开 App 时会同时复制歌名，可直接粘贴搜索。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (installedPlatforms.isEmpty()) {
                    Text(
                        text = "本机尚未安装网易云音乐、QQ音乐、酷狗音乐或汽水音乐。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    installedPlatforms.forEach { platform ->
                        Surface(
                            onClick = { onSelect(platform) },
                            shape = RoundedCornerShape(AppRadius.chip),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = platform.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "打开并复制",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCopyOnly) {
                Text("仅复制歌名")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

/** 把毫秒格式化为 mm:ss，供听写底栏倒计时/已用时长展示。 */
fun formatSpeechDuration(elapsedMs: Long): String {
    val totalSeconds = (elapsedMs.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

/** 音乐来源短标签：例如「正在播放」「本地推荐」「手动选择」。 */
fun MusicSourceKind.shortDisplayLabel(): String = when (this) {
    MusicSourceKind.NOW_PLAYING -> "正在播放"
    MusicSourceKind.RECOMMENDED -> "本地推荐"
    MusicSourceKind.MANUAL -> "手动选择"
}