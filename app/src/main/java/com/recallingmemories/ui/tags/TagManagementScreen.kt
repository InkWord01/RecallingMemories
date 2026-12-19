package com.recallingmemories.ui.tags

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.domain.usecase.TagOperations
import com.recallingmemories.ui.theme.AppRadius

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagManagementScreen(
    onBackClick: () -> Unit = {},
    onRecordClick: () -> Unit = {},
    viewModel: TagManagementViewModel = hiltViewModel()
) {
    val tags by viewModel.tags.collectAsState()
    val isWorking by viewModel.isWorking.collectAsState()
    val context = LocalContext.current

    var renameTarget by remember { mutableStateOf<TagListItem?>(null) }
    var mergeSource by remember { mutableStateOf<TagListItem?>(null) }
    var pendingMergeConfirm by remember { mutableStateOf<Pair<TagListItem, TagListItem>?>(null) }
    var deleteTarget by remember { mutableStateOf<TagListItem?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("标签管理") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (tags.isEmpty()) {
            EmptyTagsView(
                onRecordClick = onRecordClick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item(key = "summary") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val pinnedCount = tags.count { it.isPinned }
                        Text(
                            text = "共 ${tags.size} 个标签" + if (pinnedCount > 0) " · 已置顶 $pinnedCount 个" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "点击星标置顶常用标签，置顶后会优先显示在记录页；合并与删除都会先确认。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
                items(tags, key = { it.name }) { item ->
                    TagRow(
                        item = item,
                        isWorking = isWorking,
                        canMerge = tags.size > 1,
                        onTogglePin = {
                            val nowPinned = viewModel.togglePinned(item.name)
                            Toast.makeText(
                                context,
                                if (nowPinned) "已置顶「${item.name}」，记录页将优先展示" else "已取消置顶「${item.name}」",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onRename = { renameTarget = item },
                        onMerge = { mergeSource = item },
                        onDelete = { deleteTarget = item }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        TagRenameDialog(
            target = target,
            allTagNames = tags.map { it.name },
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                val willMerge = newName != target.name && newName in tags.map { it.name }
                viewModel.renameTag(target.name, newName) { ok, count ->
                    Toast.makeText(
                        context,
                        when {
                            !ok -> "重命名失败，请重试"
                            willMerge -> "已合并到「$newName」" + updatedSuffix(count)
                            else -> "已重命名为「$newName」" + updatedSuffix(count)
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    mergeSource?.let { source ->
        TagMergePickerDialog(
            source = source,
            candidates = tags.filter { it.name != source.name },
            onDismiss = { mergeSource = null },
            onPick = { target ->
                mergeSource = null
                pendingMergeConfirm = source to target
            }
        )
    }

    pendingMergeConfirm?.let { (source, target) ->
        AlertDialog(
            onDismissRequest = { pendingMergeConfirm = null },
            title = { Text("确认合并标签") },
            text = {
                Text(
                    "将「${source.name}」合并到「${target.name}」。\n\n" +
                        "合并后「${source.name}」会从所有记忆中移除，只保留一份「${target.name}」，其他标签不会受影响。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingMergeConfirm = null
                    viewModel.mergeTag(source.name, target.name) { ok, count ->
                        Toast.makeText(
                            context,
                            if (ok) {
                                "已将「${source.name}」合并到「${target.name}」" + updatedSuffix(count)
                            } else {
                                "合并失败，请重试"
                            },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) {
                    Text("合并")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMergeConfirm = null }) {
                    Text("取消")
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除标签") },
            text = {
                Text(
                    "将解除「${target.name}」与 ${target.count} 条记忆的关联，不会删除记忆本身，其他标签会保留。确定删除吗？"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    viewModel.deleteTag(target.name) { ok, count ->
                        Toast.makeText(
                            context,
                            if (ok) {
                                "已删除标签「${target.name}」" + updatedSuffix(count)
                            } else {
                                "删除失败，请重试"
                            },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("取消")
                }
            }
        )
    }
}

private fun updatedSuffix(updatedCount: Int): String =
    if (updatedCount > 0) "，已更新 $updatedCount 条记忆" else ""

@Composable
private fun TagRow(
    item: TagListItem,
    isWorking: Boolean,
    canMerge: Boolean,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onMerge: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onTogglePin, enabled = !isWorking) {
            Icon(
                imageVector = if (item.isPinned) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = if (item.isPinned) "取消置顶" else "置顶标签",
                tint = if (item.isPinned) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                }
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.isPinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(AppRadius.chip),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "置顶",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${item.count} 条记忆",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                enabled = !isWorking
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "更多操作",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("重命名") },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("合并到其他标签") },
                    enabled = canMerge,
                    onClick = {
                        menuExpanded = false
                        onMerge()
                    }
                )
                DropdownMenuItem(
                    text = { Text("删除标签", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyTagsView(
    onRecordClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LocalOffer,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "还没有标签",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "记录时添加标签，之后可以在这里统一重命名、合并、删除，还能把常用标签置顶。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onRecordClick) {
            Text("去记录")
        }
    }
}

@Composable
private fun TagRenameDialog(
    target: TagListItem,
    allTagNames: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember(target.name) { mutableStateOf(target.name) }
    val normalized = TagOperations.normalizeTag(input).orEmpty()
    val tooLong = normalized.length > TagOperations.MAX_TAG_LENGTH
    val sameName = normalized == target.name
    val willMerge = normalized.isNotEmpty() && !sameName && normalized in allTagNames
    val canConfirm = normalized.isNotEmpty() && !tooLong && !sameName

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名标签") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    label = { Text("新名称") },
                    placeholder = { Text("输入新的标签名") },
                    isError = tooLong,
                    supportingText = {
                        Text(if (tooLong) "最多 ${TagOperations.MAX_TAG_LENGTH} 个字符" else "${normalized.length}/${TagOperations.MAX_TAG_LENGTH}")
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (willMerge) {
                        "「$normalized」已存在，保存后会合并为一个标签，所有关联记忆只保留一份。"
                    } else {
                        "会更新所有包含「${target.name}」的记忆，其他标签保持不变。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (willMerge) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = { onConfirm(normalized) }
            ) {
                Text(if (willMerge) "重命名并合并" else "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun TagMergePickerDialog(
    source: TagListItem,
    candidates: List<TagListItem>,
    onDismiss: () -> Unit,
    onPick: (TagListItem) -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    val query = keyword.trim()
    val filtered = if (query.isBlank()) {
        candidates
    } else {
        candidates.filter { it.name.contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("合并到其他标签") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "选择要把「${source.name}」合并到的目标标签，${source.count} 条关联记忆会一起更新。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    singleLine = true,
                    placeholder = { Text("搜索目标标签") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "没有匹配的标签",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.name }) { candidate ->
                            Surface(
                                onClick = { onPick(candidate) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = candidate.name,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${candidate.count} 条",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}