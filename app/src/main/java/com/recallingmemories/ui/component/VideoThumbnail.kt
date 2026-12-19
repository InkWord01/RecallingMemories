package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.usecase.VideoAttachmentPolicy
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.VideoSupport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 视频附件缩略图：后台生成首帧缓存，叠加播放图标与时长；生成失败时回退深色占位。 */
@Composable
fun VideoThumbnail(
    attachment: Attachment,
    modifier: Modifier = Modifier,
    showDuration: Boolean = true
) {
    val context = LocalContext.current
    val videoFile = remember(attachment.path) { AttachmentStore.resolveFile(attachment.path) }
    val info = remember(attachment.path) { mutableStateOf<Pair<File?, Long>>(null to 0L) }
    LaunchedEffect(attachment.path) {
        info.value = withContext(Dispatchers.IO) {
            if (!videoFile.exists()) return@withContext null to 0L
            val thumb = VideoSupport.ensureThumbnail(context, videoFile, attachment.id.toString())
            val durationMs = attachment.duration?.times(1000.0)?.toLong()?.takeIf { it > 0L }
                ?: VideoSupport.readDurationMs(videoFile)
            thumb to durationMs
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val thumb = info.value.first
        if (thumb != null && thumb.exists()) {
            AsyncImage(
                model = thumb,
                contentDescription = "视频缩略图",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0x88000000)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "播放视频",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        if (showDuration && info.value.second > 0L) {
            Text(
                text = VideoAttachmentPolicy.formatDuration(info.value.second),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(Color(0xAA000000))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
