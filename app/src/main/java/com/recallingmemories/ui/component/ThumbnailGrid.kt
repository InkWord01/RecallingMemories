package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.service.AttachmentStore
import java.io.File

@Composable
fun ThumbnailGrid(
    attachments: List<Attachment>,
    modifier: Modifier = Modifier,
    onThumbnailClick: ((Attachment) -> Unit)? = null,
    onRemoveClick: ((Attachment) -> Unit)? = null,
    /** 非空时在可排序附件上显示前移/后移按钮，delta 为 -1 或 +1。 */
    onMove: ((Attachment, Int) -> Unit)? = null,
    /** 可参与排序的附件 id；为空表示全部可排序。 */
    reorderableIds: Set<String>? = null
) {
    val columns = when {
        attachments.isEmpty() -> 1
        attachments.size == 1 -> 1
        attachments.size <= 4 -> 2
        else -> 3
    }
    val displayed = attachments.take(9)
    val reorderableInGrid = remember(displayed, reorderableIds) {
        displayed.map { it.id.toString() }
            .filter { reorderableIds == null || it in reorderableIds }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        // 让网格自行滚动，避免被外层 verticalScroll 嵌套时高度坍缩。
        userScrollEnabled = false
    ) {
        itemsIndexed(displayed, key = { index, attachment -> "${attachment.id}_$index" }) { _, attachment ->
            val attachmentId = attachment.id.toString()
            val canReorder = onMove != null &&
                (reorderableIds == null || attachmentId in reorderableIds)
            val reorderIndex = if (canReorder) reorderableInGrid.indexOf(attachmentId) else -1
            ThumbnailItem(
                attachment = attachment,
                onClick = { onThumbnailClick?.invoke(attachment) },
                onRemoveClick = onRemoveClick?.let { { it(attachment) } },
                showMoveControls = canReorder,
                canMoveEarlier = reorderIndex > 0,
                canMoveLater = reorderIndex >= 0 && reorderIndex < reorderableInGrid.lastIndex,
                onMoveClick = onMove?.let { move -> { delta: Int -> move(attachment, delta) } }
            )
        }
    }
}

@Composable
private fun ThumbnailItem(
    attachment: Attachment,
    onClick: () -> Unit,
    onRemoveClick: (() -> Unit)? = null,
    showMoveControls: Boolean = false,
    canMoveEarlier: Boolean = false,
    canMoveLater: Boolean = false,
    onMoveClick: ((Int) -> Unit)? = null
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
                    PhotoThumbnail(
                        path = attachment.path,
                        thumbnailPath = attachment.thumbnailPath,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Attachment.Kind.VIDEO -> {
                VideoThumbnail(
                    attachment = attachment,
                    modifier = Modifier.matchParentSize()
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

        // 编辑态附件排序：左下前移 / 右下后移，避免拖拽误触并兼容 TalkBack。
        if (showMoveControls && onMoveClick != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MoveAttachmentButton(
                    symbol = "←",
                    description = "附件前移",
                    enabled = canMoveEarlier,
                    onClick = { onMoveClick(-1) }
                )
                MoveAttachmentButton(
                    symbol = "→",
                    description = "附件后移",
                    enabled = canMoveLater,
                    onClick = { onMoveClick(1) }
                )
            }
        }
    }
}

@Composable
private fun MoveAttachmentButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = Color(0xCC000000),
        modifier = Modifier
            .size(24.dp)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                color = if (enabled) Color.White else Color(0x55FFFFFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}