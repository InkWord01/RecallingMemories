package com.recallingmemories.ui.people

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.data.db.PersonWithMemoryCount
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.ui.component.AvatarView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleManagementScreen(
    onBackClick: () -> Unit = {},
    viewModel: PeopleManagementViewModel = hiltViewModel()
) {
    val peopleWithCount by viewModel.peopleWithCount.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<PersonWithMemoryCount?>(null) }
    var pendingDelete by remember { mutableStateOf<PersonWithMemoryCount?>(null) }
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("人物管理") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "添加人物")
            }
        }
    ) { innerPadding ->
        if (peopleWithCount.isEmpty()) {
            EmptyPeopleView(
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
                items(peopleWithCount) { personWithCount ->
                    PersonItem(
                        personWithCount = personWithCount,
                        onEdit = { editingPerson = personWithCount },
                        onDelete = { pendingDelete = personWithCount }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        PersonInputDialog(
            title = "添加人物",
            initialName = "",
            initialAvatarPath = null,
            onConfirm = { name, avatarPath ->
                viewModel.addPerson(name, avatarPath)
                showAddDialog = false
                Toast.makeText(context, "已添加「$name」", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editingPerson?.let { personWithCount ->
        PersonInputDialog(
            title = "编辑人物",
            initialName = personWithCount.name,
            initialAvatarPath = personWithCount.avatarPath,
            onConfirm = { name, avatarPath ->
                viewModel.updatePerson(PersonEntity(
                    id = personWithCount.id,
                    name = personWithCount.name,
                    contactIdentifier = personWithCount.contactIdentifier,
                    avatarPath = personWithCount.avatarPath
                ), name, avatarPath)
                editingPerson = null
                Toast.makeText(context, "已更新为「$name」", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { editingPerson = null }
        )
    }

    pendingDelete?.let { personWithCount ->
        // 删除是破坏性操作且会级联移除记忆中的人物关联，需二次确认。
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除人物") },
            text = {
                val count = personWithCount.memoryCount
                Text(
                    if (count > 0) {
                        "「${personWithCount.name}」关联了 $count 条记忆，删除后这些记忆中的人物标记将一并移除。确定删除吗？"
                    } else {
                        "确定删除「${personWithCount.name}」吗？"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePerson(PersonEntity(
                        id = personWithCount.id,
                        name = personWithCount.name,
                        contactIdentifier = personWithCount.contactIdentifier,
                        avatarPath = personWithCount.avatarPath
                    ))
                    Toast.makeText(context, "已删除 ${personWithCount.name}", Toast.LENGTH_SHORT).show()
                    pendingDelete = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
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
private fun PersonItem(
    personWithCount: PersonWithMemoryCount,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarView(
            name = personWithCount.name,
            imagePath = personWithCount.avatarPath,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = personWithCount.name,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "关联 ${personWithCount.memoryCount} 条记忆",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onEdit) {
            Text(
                text = "编辑",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Default.Clear,
                contentDescription = "删除",
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    )
}

@Composable
private fun PersonInputDialog(
    title: String,
    initialName: String,
    initialAvatarPath: String?,
    onConfirm: (name: String, avatarPath: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    // null=未选新图（保留 initialAvatarPath）；选中后存为新文件路径。
    var avatarPath by remember { mutableStateOf<String?>(initialAvatarPath) }
    val context = LocalContext.current

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            // 把选中图片复制到 Attachments 目录，取文件名作为头像路径。
            val saved = com.recallingmemories.service.AttachmentStore.saveFromUri(context, uri)
            saved?.let { avatarPath = it.path }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                // 头像：点击选图
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .clickable { photoPicker.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    AvatarView(name = name.ifBlank { "?" }, imagePath = avatarPath, modifier = Modifier.size(72.dp))
                }
                Text(
                    text = "点击头像更换",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("姓名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, avatarPath) },
                enabled = name.isNotBlank()
            ) {
                Text("确认")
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
private fun EmptyPeopleView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            modifier = Modifier.height(80.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "还没有人物",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "添加经常一起记录的人，方便管理。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
