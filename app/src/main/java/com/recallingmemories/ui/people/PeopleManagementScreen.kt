package com.recallingmemories.ui.people

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.data.db.PersonWithMemoryCount
import com.recallingmemories.domain.usecase.BirthdayPolicy
import com.recallingmemories.ui.component.AvatarView
import com.recallingmemories.ui.component.hasPermission
import java.time.LocalDate

private enum class PersonSortOption(val label: String) {
    RECENT("最近同行"),
    MEMORY_COUNT("记忆最多"),
    NAME("按姓名")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PeopleManagementScreen(
    onBackClick: () -> Unit = {},
    onPersonClick: (String) -> Unit = {},
    viewModel: PeopleManagementViewModel = hiltViewModel()
) {
    val peopleWithCount by viewModel.peopleWithCount.collectAsState()
    val people by viewModel.people.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<PersonWithMemoryCount?>(null) }
    var pendingDelete by remember { mutableStateOf<PersonWithMemoryCount?>(null) }
    var sortOption by remember { mutableStateOf(PersonSortOption.RECENT) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showContactsRationale by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // 仅当用户点击「从通讯录导入」时才申请权限，不打扰日常使用。
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showImportDialog = true
        } else {
            Toast.makeText(
                context,
                "未授予通讯录权限，无法读取联系人。可在系统设置中开启。",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    val requestContactImport = {
        if (context.hasPermission(Manifest.permission.READ_CONTACTS)) {
            showImportDialog = true
        } else {
            showContactsRationale = true
        }
    }

    val sortedPeople = remember(peopleWithCount, sortOption) {
        when (sortOption) {
            PersonSortOption.RECENT -> peopleWithCount.sortedWith(
                compareBy<PersonWithMemoryCount> { it.latestMemoryAt == null }
                    .thenByDescending { it.latestMemoryAt ?: 0L }
                    .thenBy { it.name }
            )
            PersonSortOption.MEMORY_COUNT -> peopleWithCount.sortedWith(
                compareByDescending<PersonWithMemoryCount> { it.memoryCount }
                    .thenBy { it.name }
            )
            PersonSortOption.NAME -> peopleWithCount.sortedBy { it.name }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("人物管理") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { requestContactImport() }) {
                        Text("从通讯录导入")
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
                    .padding(innerPadding),
                onImportClick = { requestContactImport() }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item(key = "sort_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "共 ${peopleWithCount.size} 位人物 · 点击查看人物详情与共同记忆",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PersonSortOption.entries.forEach { option ->
                                FilterChip(
                                    selected = sortOption == option,
                                    onClick = { sortOption = option },
                                    label = { Text(option.label) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
                items(sortedPeople, key = { it.id }) { personWithCount ->
                    PersonItem(
                        personWithCount = personWithCount,
                        onClick = { onPersonClick(personWithCount.id) },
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
            onConfirm = { form ->
                viewModel.addPerson(
                    name = form.name,
                    avatarPath = form.avatarPath,
                    relationship = form.relationship,
                    birthday = form.birthday,
                    note = form.note,
                    phone = form.phone
                ) { ok ->
                    if (ok) {
                        Toast.makeText(context, "已添加「${form.name}」", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "添加失败，请重试", Toast.LENGTH_SHORT).show()
                    }
                }
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editingPerson?.let { personWithCount ->
        PersonInputDialog(
            title = "编辑人物",
            initialName = personWithCount.name,
            initialAvatarPath = personWithCount.avatarPath,
            initialRelationship = personWithCount.relationship,
            initialBirthday = personWithCount.birthday,
            initialNote = personWithCount.note,
            initialPhone = personWithCount.phone,
            onConfirm = { form ->
                viewModel.updatePerson(
                    person = personWithCount.toPersonEntity(),
                    newName = form.name,
                    newAvatarPath = form.avatarPath,
                    newRelationship = form.relationship,
                    newBirthday = form.birthday,
                    newNote = form.note,
                    newPhone = form.phone
                ) { ok ->
                    if (ok) {
                        Toast.makeText(context, "已更新为「${form.name}」", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "更新失败，请重试", Toast.LENGTH_SHORT).show()
                    }
                }
                editingPerson = null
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
                    viewModel.deletePerson(personWithCount.toPersonEntity())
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

    if (showContactsRationale) {
        AlertDialog(
            onDismissRequest = { showContactsRationale = false },
            title = { Text("从通讯录导入") },
            text = {
                Text("需要读取本机通讯录，用于把联系人的姓名、头像和手机号添加为人物。联系人只保存在本机，不会上传。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showContactsRationale = false
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }) {
                    Text("继续")
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactsRationale = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showImportDialog) {
        val contactLoadState by viewModel.contactLoadState.collectAsState()
        val importingContacts by viewModel.importingContacts.collectAsState()
        val existingIdentifiers = remember(people) {
            people.mapNotNull { it.contactIdentifier }.toSet()
        }
        LaunchedEffect(Unit) { viewModel.loadContacts() }
        ContactImportDialog(
            loadState = contactLoadState,
            existingIdentifiers = existingIdentifiers,
            importing = importingContacts,
            onImport = { selected ->
                viewModel.importContacts(selected) { summary ->
                    showImportDialog = false
                    viewModel.resetContactLoadState()
                    val message = buildString {
                        append("已导入 ${summary.imported} 位人物")
                        if (summary.skipped > 0) append("，跳过 ${summary.skipped} 位已添加的")
                        if (summary.failed > 0) append("，${summary.failed} 位失败")
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = {
                showImportDialog = false
                viewModel.resetContactLoadState()
            }
        )
    }
}

@Composable
private fun PersonItem(
    personWithCount: PersonWithMemoryCount,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val relationship = personWithCount.relationship?.takeIf { it.isNotBlank() }
    val phone = personWithCount.phone?.takeIf { it.isNotBlank() }
    val upcomingBirthday = remember(personWithCount.birthday) {
        BirthdayPolicy.status(personWithCount.birthday, LocalDate.now())
            ?.takeIf { it.daysUntil <= 30 }
    }
    val subtitle = buildString {
        if (relationship != null) {
            append(relationship)
            append(" · ")
        }
        if (phone != null) {
            append(phone)
            append(" · ")
        }
        append("关联 ${personWithCount.memoryCount} 条记忆")
        if (upcomingBirthday != null) {
            append(" · ")
            append(if (upcomingBirthday.daysUntil == 0) "今天生日" else "还有 ${upcomingBirthday.daysUntil} 天生日")
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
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
                text = subtitle,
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
private fun EmptyPeopleView(
    modifier: Modifier = Modifier,
    onImportClick: () -> Unit = {}
) {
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
            text = "添加经常一起记录的人，或从本机通讯录导入。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onImportClick) {
            Text("从通讯录导入")
        }
    }
}