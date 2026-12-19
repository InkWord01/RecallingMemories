package com.recallingmemories.ui.component

import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.service.AttachmentStore
import java.util.Locale

/** 语音附件播放卡片：本地 MediaPlayer 播放/暂停，组件销毁时自动释放。 */
@Composable
fun AudioAttachmentItem(
    attachment: Attachment,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val file = remember(attachment.path) { AttachmentStore.resolveFile(attachment.path) }
    var player by remember(file) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(file) { mutableStateOf(false) }

    DisposableEffect(file) {
        onDispose {
            runCatching { player?.release() }
        }
    }

    fun togglePlayback() {
        if (!file.exists()) {
            Toast.makeText(context, "语音文件不存在，可能已被清理", Toast.LENGTH_SHORT).show()
            return
        }
        val current = player
        if (current != null) {
            if (current.isPlaying) {
                runCatching { current.pause() }
                isPlaying = false
            } else {
                // 播放结束后再次点击从头开始。
                val duration = runCatching { current.duration }.getOrDefault(0)
                if (duration > 0 && current.currentPosition >= duration - 300) {
                    runCatching { current.seekTo(0) }
                }
                runCatching { current.start() }
                    .onSuccess { isPlaying = true }
                    .onFailure { Toast.makeText(context, "无法播放该语音附件", Toast.LENGTH_SHORT).show() }
            }
            return
        }
        val created = runCatching { MediaPlayer.create(context, Uri.fromFile(file)) }.getOrNull()
        if (created == null) {
            Toast.makeText(context, "无法播放该语音附件", Toast.LENGTH_SHORT).show()
            return
        }
        created.setOnCompletionListener { completed ->
            isPlaying = false
            runCatching { completed.seekTo(0) }
        }
        player = created
        runCatching { created.start() }
            .onSuccess { isPlaying = true }
            .onFailure {
                Toast.makeText(context, "无法播放该语音附件", Toast.LENGTH_SHORT).show()
                runCatching { created.release() }
                player = null
            }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { togglePlayback() },
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "暂停语音" else "播放语音",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "语音附件",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (isPlaying) "正在播放…" else "点击播放",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            attachment.duration?.let { durationSeconds ->
                if (durationSeconds > 0.0) {
                    Text(
                        text = formatDuration((durationSeconds * 1000).toLong()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

fun formatAudioDuration(durationMs: Long): String = formatDuration(durationMs)

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.CHINA, "%02d:%02d", minutes, seconds)
}