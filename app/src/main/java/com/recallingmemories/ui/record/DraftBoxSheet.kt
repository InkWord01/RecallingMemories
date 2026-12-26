package com.recallingmemories.ui.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.domain.usecase.MarkdownFormat
import com.recallingmemories.service.DraftService
import com.recallingmemories.ui.theme.AppRadius
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun draftPreviewText(draft: DraftService.DraftRecord): String {
    val state = draft.state
    val compactText = MarkdownFormat.plainText(state.text).trim().replace(Regex("\\s+"), " ")
    if (compactText.isNotEmpty()) return compactText
    return when {
        state.attachments.isNotEmpty() -> "（仅附件草稿）"
        state.music != null -> "背景音乐：${state.music.title}"
        state.tags.isNotEmpty() -> "标签：${state.tags.joinToString("、")}"
        state.mood != null -> "心情：${state.mood}"
        state.personIds.isNotEmpty() -> "记录了人物"
        state.anchorEdited -> "已调整记录时间"
        else -> "（空白草稿）"
    }
}

internal fun formatDraftTime(timestamp: Long): String =
    SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(timestamp))

/**
 * 草稿箱底部弹层：展示所有未保存草稿，支持保存当前为新草稿并新建、继续编辑与删除。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftBoxSheet(
    drafts: List<DraftService.DraftRecord>,
    currentDraftId: String?,
    hasCurrentContent: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onOpenDraft: (String) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onSaveAsNewDraft: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingDelete by remember { mutableStateOf<DraftService.DraftRecord?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "草稿箱",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${drafts.size} 份",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "草稿自动保存在本机，可随时切换继续写；删除草稿时只清理其独占的附件文件。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onSaveAsNewDraft,
                enabled = !isBusy,
                shape = RoundedCornerShape(AppRadius.card),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (hasCurrentContent) "保存当前为新草稿并新建" else "新建空白草稿",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (drafts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "还没有草稿",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "写下文字或添加附件后会自动出现在这里，也可以点「存草稿」立即保存。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(drafts, key = { it.id }) { draft ->
                        val isCurrent = draft.id == currentDraftId
                        DraftCard(
                            draft = draft,
                            isCurrent = isCurrent,
                            isBusy = isBusy,
                            onOpen = { onOpenDraft(draft.id) },
                            onDelete = { pendingDelete = draft }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { draft ->
        val isCurrent = draft.id == currentDraftId
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingDelete = null },
            title = { Text("删除草稿") },
            text = {
                Text(
                    if (isCurrent) {
                        "确定删除这份草稿吗？当前编辑内容会被清空，草稿独占的附件文件也会一并清理（其他草稿不受影响）。"
                    } else {
                        "确定删除这份草稿吗？删除后无法恢复，草稿独占的附件文件也会一并清理。"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        val id = draft.id
                        pendingDelete = null
                        onDeleteDraft(id)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun DraftCard(
    draft: DraftService.DraftRecord,
    isCurrent: Boolean,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val attachmentCount = draft.state.attachments.size
    val extras = buildList {
        if (draft.state.tags.isNotEmpty()) add("${draft.state.tags.size} 个标签")
        if (draft.state.personIds.isNotEmpty()) add("${draft.state.personIds.size} 人")
        draft.state.mood?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    Surface(
        onClick = { if (!isCurrent && !isBusy) onOpen() },
        enabled = !isBusy,
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "当前编辑",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = formatDraftTime(draft.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = draftPreviewText(draft),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = buildString {
                    append("附件 $attachmentCount")
                    if (extras.isNotEmpty()) {
                        append(" · ")
                        append(extras.joinToString(" · "))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCurrent) {
                    Text(
                        text = "当前编辑中",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                } else {
                    TextButton(
                        onClick = onOpen,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Text("继续编辑")
                    }
                }
                TextButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}