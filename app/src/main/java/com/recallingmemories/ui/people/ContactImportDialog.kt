package com.recallingmemories.ui.people

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.recallingmemories.service.ContactCandidate
import com.recallingmemories.service.filterContactCandidates

/**
 * 从本机通讯录导入人物弹窗：搜索、多选联系人后批量导入姓名、头像和手机号。
 * 已导入过的联系人（contactIdentifier 已存在）标记为「已添加」且不可再选。
 */
@Composable
fun ContactImportDialog(
    loadState: ContactLoadState,
    existingIdentifiers: Set<String>,
    importing: Boolean,
    onImport: (List<ContactCandidate>) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<List<ContactCandidate>>(emptyList()) }

    Dialog(
        onDismissRequest = { if (!importing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "从通讯录导入",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "读取姓名、头像和手机号，仅保存在本机",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !importing) {
                        Icon(Icons.Default.Close, contentDescription = "关闭")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜索姓名或手机号") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "清空搜索")
                            }
                        }
                    },
                    singleLine = true,
                    enabled = !importing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                when (loadState) {
                    ContactLoadState.Idle, ContactLoadState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "正在读取通讯录…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is ContactLoadState.Loaded -> {
                        val contacts = loadState.contacts
                        if (contacts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "通讯录里没有带手机号的联系人",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val filtered = remember(contacts, query) {
                                filterContactCandidates(contacts, query)
                            }
                            val selectableInFilter = filtered.filter { it.identifier !in existingIdentifiers }
                            val allFilteredSelected = selectableInFilter.isNotEmpty() &&
                                selectableInFilter.all { candidate ->
                                    selected.any { it.identifier == candidate.identifier }
                                }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 8.dp, top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "本机共 ${contacts.size} 位联系人",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        selected = if (allFilteredSelected) {
                                            val ids = selectableInFilter.map { it.identifier }.toSet()
                                            selected.filterNot { it.identifier in ids }
                                        } else {
                                            val existingIds = selected.map { it.identifier }.toSet()
                                            selected + selectableInFilter.filterNot { it.identifier in existingIds }
                                        }
                                    },
                                    enabled = selectableInFilter.isNotEmpty() && !importing
                                ) {
                                    Text(if (allFilteredSelected) "取消全选" else "全选")
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                            if (filtered.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "没有找到匹配的联系人",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                ) {
                                    items(filtered, key = { it.identifier }) { candidate ->
                                        val alreadyAdded = candidate.identifier in existingIdentifiers
                                        val checked = selected.any { it.identifier == candidate.identifier }
                                        ContactCandidateRow(
                                            candidate = candidate,
                                            checked = checked,
                                            alreadyAdded = alreadyAdded,
                                            enabled = !importing,
                                            onToggle = {
                                                selected = if (checked) {
                                                    selected.filterNot { it.identifier == candidate.identifier }
                                                } else {
                                                    selected + candidate
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selected.isEmpty()) "未选择联系人" else "已选 ${selected.size} 位",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss, enabled = !importing) {
                        Text("取消")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onImport(selected) },
                        enabled = selected.isNotEmpty() && !importing
                    ) {
                        if (importing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("导入中…")
                        } else {
                            Text(if (selected.isEmpty()) "导入" else "导入 ${selected.size} 位")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactCandidateRow(
    candidate: ContactCandidate,
    checked: Boolean,
    alreadyAdded: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val clickable = enabled && !alreadyAdded
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = clickable, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = clickable
        )
        Spacer(modifier = Modifier.width(4.dp))
        ContactAvatar(name = candidate.name, photoUri = candidate.photoUri)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = candidate.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (alreadyAdded) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Text(
                text = candidate.phones.joinToString(" · ").ifEmpty { "无手机号" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (alreadyAdded) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "已添加",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** 通讯录预览头像：优先展示联系人照片，无照片或加载失败时显示姓名首字色块。 */
@Composable
private fun ContactAvatar(name: String, photoUri: String?) {
    val initial = name.firstOrNull()?.toString() ?: "?"
    val hue = (name.hashCode() % 360).toFloat().let { if (it < 0) it + 360f else it } / 360f
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.hsv(hue, 0.32f, 0.62f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        if (!photoUri.isNullOrBlank()) {
            AsyncImage(
                model = photoUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}