package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.service.AttachmentStore
import java.io.File

@Composable
fun ThumbnailGrid(
    attachments: List<Attachment>,
    modifier: Modifier = Modifier,
    onThumbnailClick: ((Attachment) -> Unit)? = null,
    onRemoveClick: ((Attachment) -> Unit)? = null
) {
    val columns = when {
        attachments.isEmpty() -> 1
        attachments.size == 1 -> 1
        attachments.size <= 4 -> 2
        else -> 3
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        // 让网格自行滚动，避免被外层 verticalScroll 嵌套时高度坍缩。
        userScrollEnabled = false
    ) {
        items(attachments.take(9)) { attachment ->
            ThumbnailItem(
                attachment = attachment,
                onClick = { onThumbnailClick?.invoke(attachment) },
                onRemoveClick = onRemoveClick?.let { { it(attachment) } }
            )
        }
    }
}

@Composable
private fun ThumbnailItem(
    attachment: Attachment,
    onClick: () -> Unit,
    onRemoveClick: (() -> Unit)? = null
) {
    val file = remember(attachment.path) { AttachmentStore.resolveFile(attachment.path) }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when (attachment.kind) {
            Attachment.Kind.PHOTO, Attachment.Kind.LIVE_PHOTO -> {
                if (file.exists()) {
                    // 直接给 Coil 传 File：由 Coil 在后台按目标尺寸采样解码并缓存，避免主线程整文件读入内存。
                    AsyncImage(
                        model = file,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            Attachment.Kind.VIDEO -> {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "视频",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            Attachment.Kind.AUDIO -> {
                Text(
                    text = "语音",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                Text(
                    text = "附件",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 删除按钮：onRemoveClick 非空时显示，点 ✕ 移除该附件。
        if (onRemoveClick != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xCC000000),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp)
                    .clickable(onClick = onRemoveClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "删除附件",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}