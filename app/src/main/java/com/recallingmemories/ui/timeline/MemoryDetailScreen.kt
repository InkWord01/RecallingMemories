package com.recallingmemories.ui.timeline

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.ui.component.AvatarView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private val MOOD_OPTIONS = listOf("平静", "愉悦", "舒畅", "忧郁", "低落", "顿悟", "激动", "怅然", "温柔")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MemoryDetailScreen(
    memoryId: String,
    onBackClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    viewModel: MemoryDetailViewModel = hiltViewModel()
) {
    val memory by viewModel.memory.collectAsState()
    val actionResult by viewModel.actionResult.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(memoryId) {
        viewModel.loadMemory(memoryId)
    }

    // 编辑/删除完成后的反馈：保存轻提示，删除后返回上一页。
    LaunchedEffect(actionResult) {
        when (actionResult) {
            is MemoryDetailViewModel.DetailAction.Deleted -> {
                viewModel.consumeActionResult()
                onBackClick()
            }
            is MemoryDetailViewModel.DetailAction.Updated -> {
                viewModel.consumeActionResult()
                Toast.makeText(context, "已保存修改", Toast.LENGTH_SHORT).show()
            }
            null -> Unit
        }
    }

    var isEditing by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    // 图片全屏查看：只保存文件引用，由 Coil 按需加载，避免把整张原图读进内存。
    var fullscreenImage by remember { mutableStateOf<File?>(null) }

    // 编辑态字段
    var editText by remember { mutableStateOf("") }
    var editTags by remember { mutableStateOf(listOf<String>()) }
    var newTag by remember { mutableStateOf("") }
    var editMood by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    memory?.let {
                        val sdf = SimpleDateFormat("M 月 d 日 · HH:mm", Locale.CHINA)
                        Text(sdf.format(it.createdAt))
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = {
                            memory?.let { mem ->
                                viewModel.updateMemory(
                                    mem.copy(text = editText, tags = editTags, moodTag = editMood)
                                )
                                isEditing = false
                            }
                        }) {
                            Icon(Icons.Default.Save, contentDescription = "保存")
                        }
                        IconButton(onClick = { isEditing = false }) {
                            Text("取消", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        IconButton(onClick = onShareClick) {
                            Icon(Icons.Default.Share, contentDescription = "分享")
                        }
                        IconButton(onClick = {
                            memory?.let { mem ->
                                editText = mem.text
                                editTags = mem.tags
                                editMood = mem.moodTag
                                newTag = ""
                                isEditing = true
                            }
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "编辑")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        memory?.let { mem ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (isEditing) {
                    EditContent(
                        text = editText,
                        onTextChange = { editText = it },
                        tags = editTags,
                        onRemoveTag = { editTags = editTags - it },
                        newTag = newTag,
                        onNewTagChange = { newTag = it },
                        onAddTag = {
                            val t = newTag.trim()
                            if (t.isNotBlank() && t !in editTags) {
                                editTags = editTags + t
                                newTag = ""
                            }
                        },
                        mood = editMood,
                        onMoodChange = { editMood = if (editMood == it) null else it }
                    )
                } else {
                    ReadContent(mem, onImageClick = { fullscreenImage = it })
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除记忆") },
            text = { Text("确定删除这条记忆吗？附件与人物关联将一并移除，且无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteMemory(memoryId)
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    fullscreenImage?.let { imageFile ->
        // 全屏图片查看：点击任意位置关闭。
        Dialog(onDismissRequest = { fullscreenImage = null }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { fullscreenImage = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageFile,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Fit
                )
                IconButton(
                    onClick = { fullscreenImage = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "关闭",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditContent(
    text: String,
    onTextChange: (String) -> Unit,
    tags: List<String>,
    onRemoveTag: (String) -> Unit,
    newTag: String,
    onNewTagChange: (String) -> Unit,
    onAddTag: () -> Unit,
    mood: String?,
    onMoodChange: (String) -> Unit
) {
    Text("此刻", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp),
        placeholder = { Text("记录此刻的想法...") }
    )

    Spacer(modifier = Modifier.height(20.dp))
    Text("标签", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tags.forEach { tag ->
            Surface(
                onClick = { onRemoveTag(tag) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "# $tag  ✕",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = newTag,
            onValueChange = onNewTagChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text("添加标签") }
        )
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(onClick = onAddTag, enabled = newTag.isNotBlank()) {
            Text("添加")
        }
    }

    Spacer(modifier = Modifier.height(20.dp))
    Text("心情", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MOOD_OPTIONS.forEach { moodOption ->
            val selected = mood == moodOption
            Surface(
                onClick = { onMoodChange(moodOption) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = moodOption,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadContent(mem: Memory, onImageClick: (File) -> Unit = {}) {
    // Mood + date header
    mem.moodTag?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(100.dp)
                )
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    val dateFormat = SimpleDateFormat("yyyy 年 M 月 d 日 EEEE", Locale.CHINA)
    Text(
        text = dateFormat.format(mem.createdAt),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    mem.locationName?.let { location ->
        Spacer(modifier = Modifier.height(4.dp))
        Row {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = location,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    // Text content
    if (mem.text.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = mem.text,
            style = MaterialTheme.typography.titleLarge,
            lineHeight = MaterialTheme.typography.titleLarge.lineHeight
        )
    }

    // Tags
    if (mem.tags.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            mem.tags.forEach { tag ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "# $tag",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    // Media gallery
    if (mem.attachments.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        mem.attachments.forEach { attachment ->
            when (attachment.kind) {
                Attachment.Kind.PHOTO, Attachment.Kind.LIVE_PHOTO -> {
                    val imageFile = remember(attachment.path) { AttachmentStore.resolveFile(attachment.path) }
                    if (imageFile.exists()) {
                        // 直接传 File 给 Coil：异步采样解码，避免在组合体里同步 readBytes + decode。
                        AsyncImage(
                            model = imageFile,
                            contentDescription = "记忆照片",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onImageClick(imageFile) },
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
                Attachment.Kind.VIDEO -> {
                    Text(
                        text = "视频附件",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Attachment.Kind.AUDIO -> {
                    Text(
                        text = "语音附件",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    // People
    if (mem.people.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        Text(text = "和谁在一起", style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            mem.people.forEach { person ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AvatarView(name = person.name, imagePath = person.avatarPath, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = person.name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(40.dp))
}
