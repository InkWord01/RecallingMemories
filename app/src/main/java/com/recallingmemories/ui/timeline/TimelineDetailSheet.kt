package com.recallingmemories.ui.timeline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.ui.component.PhotoThumbnail
import com.recallingmemories.ui.component.rememberMarkdownText
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineDetailSheet(
    memory: Memory,
    onDismiss: () -> Unit,
    onShareClick: ((String) -> Unit)? = null,
    onEditClick: ((String) -> Unit)? = null,
    onDeleteClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .padding(bottom = 40.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            val timeFormat = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA)
            Text(
                text = timeFormat.format(memory.createdAt),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            val cover = memory.attachments.firstOrNull {
                it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO
            }
            if (cover != null) {
                val coverFile = remember(cover.path) { AttachmentStore.resolveFile(cover.path) }
                if (coverFile.exists()) {
                    PhotoThumbnail(
                        path = cover.path,
                        thumbnailPath = cover.thumbnailPath,
                        contentDescription = "记忆照片",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            if (memory.text.isNotBlank()) {
                Text(
                    text = rememberMarkdownText(memory.text),
                    fontSize = 15.sp,
                    lineHeight = 28.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            if (memory.tags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    memory.tags.forEach { tag ->
                        // 详情里的标签只做展示，不伪装成可点击 Chip。
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            )
                        ) {
                            Text(
                                text = tag,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            val metaItems = buildList {
                memory.locationName?.let { add(("location" to it)) }
                memory.moodTag?.let { add(("mood" to it)) }
                memory.music?.let { music ->
                    val line = listOf(music.title.trim(), music.artist.trim())
                        .filter { it.isNotEmpty() }
                        .joinToString(" - ")
                    if (line.isNotEmpty()) add(("music" to line))
                }
                if (memory.people.isNotEmpty()) {
                    val names = memory.people.take(3).joinToString("、") { it.name }
                    val suffix = if (memory.people.size > 3) " 等${memory.people.size}人" else ""
                    add(("people" to (names + suffix)))
                }
            }
            if (metaItems.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    metaItems.forEach { (type, text) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val icon = when (type) {
                                "location" -> Icons.Default.LocationOn
                                "mood" -> Icons.Default.Favorite
                                "music" -> Icons.Outlined.MusicNote
                                else -> Icons.Default.People
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = text,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (onShareClick != null || onEditClick != null || onDeleteClick != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (onShareClick != null) {
                        TextButton(
                            onClick = { onShareClick(memory.id.toString()) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("分享", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (onEditClick != null) {
                        TextButton(
                            onClick = { onEditClick(memory.id.toString()) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("详情", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (onDeleteClick != null) {
                        TextButton(
                            onClick = { onDeleteClick(memory.id.toString()) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("删除", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}