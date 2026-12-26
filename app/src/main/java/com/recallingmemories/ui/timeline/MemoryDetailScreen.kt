package com.recallingmemories.ui.timeline

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.MusicPlatform
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.domain.usecase.AttachmentOrderPolicy
import com.recallingmemories.domain.usecase.EditHistory
import com.recallingmemories.domain.usecase.MemoryPlainTextPolicy
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.MusicPlatformRegistry
import com.recallingmemories.service.VideoSupport
import com.recallingmemories.ui.component.AudioAttachmentItem
import com.recallingmemories.ui.component.AudioRecordingDialog
import com.recallingmemories.ui.component.AvatarView
import com.recallingmemories.ui.component.DateTimeCard
import com.recallingmemories.ui.component.PermissionHandler
import com.recallingmemories.ui.component.PermissionType
import com.recallingmemories.ui.component.ThumbnailGrid
import com.recallingmemories.ui.component.VideoThumbnail
import com.recallingmemories.ui.component.MarkdownVisualTransformation
import com.recallingmemories.ui.component.rememberMarkdownText
import com.recallingmemories.ui.component.WeatherSelector
import com.recallingmemories.ui.location.MapPickerDialog
import com.recallingmemories.ui.location.formatCoordinates
import com.recallingmemories.ui.music.MusicSummaryCard
import com.recallingmemories.ui.theme.AppRadius
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MOOD_OPTIONS = listOf("平静", "愉悦", "舒畅", "忧郁", "低落", "顿悟", "激动", "怅然", "温柔")

/** 编辑态的可撤销字段快照；新增/移除新附件文件不可撤销，本快照只覆盖文本与元数据。 */
private data class MemoryEditDraft(
    val text: String = "",
    val tags: List<String> = emptyList(),
    val mood: String? = null,
    val weather: String? = null,
    val timestamp: Long = 0L,
    val locationName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val personIds: Set<String> = emptySet(),
    val removedAttachmentIds: Set<String> = emptySet(),
    /** 已有附件的展示顺序（含被移除但尚未保存的 id，恢复时保持原顺序）。 */
    val attachmentOrder: List<String> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MemoryDetailScreen(
    memoryId: String,
    onBackClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    startInEditMode: Boolean = false,
    viewModel: MemoryDetailViewModel = hiltViewModel()
) {
    val memory by viewModel.memory.collectAsState()
    val actionResult by viewModel.actionResult.collectAsState()
    val allPeople by viewModel.allPeople.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val isEditAudioRecording by viewModel.isAudioRecording.collectAsState()
    val editAudioElapsedMs by viewModel.audioElapsedMs.collectAsState()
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
    var editDraft by remember { mutableStateOf(MemoryEditDraft()) }
    val editHistory = remember { EditHistory<MemoryEditDraft>(maxSteps = 30) }
    var newTag by remember { mutableStateOf("") }
    var showMapPicker by rememberSaveable { mutableStateOf(false) }
    var pendingEditRecordPermission by remember { mutableStateOf(false) }
    var showEditRecordingDialog by remember { mutableStateOf(false) }

    val editPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addPendingAttachments(uris, context) { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val editVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addPendingAttachments(uris, context) { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun commitEdit(next: MemoryEditDraft, coalesceKey: String? = null) {
        if (editHistory.commit(next, coalesceKey)) {
            editDraft = next
        }
    }

    fun undoEdit() {
        editHistory.undo()?.let { editDraft = it }
    }

    fun redoEdit() {
        editHistory.redo()?.let { editDraft = it }
    }

    fun cancelEditing() {
        viewModel.cancelAudioRecording()
        showEditRecordingDialog = false
        pendingEditRecordPermission = false
        viewModel.discardPendingAttachments()
        editHistory.reset(MemoryEditDraft())
        editDraft = MemoryEditDraft()
        newTag = ""
        isEditing = false
    }

    fun enterEditMode(mem: Memory) {
        viewModel.discardPendingAttachments()
        val initial = MemoryEditDraft(
            text = mem.text,
            tags = mem.tags,
            mood = mem.moodTag,
            weather = WeatherOptions.fromCode(mem.weatherIcon)?.code,
            timestamp = mem.createdAt.time,
            locationName = mem.locationName.orEmpty(),
            latitude = mem.latitude,
            longitude = mem.longitude,
            personIds = mem.people.map { it.id.toString() }.toSet(),
            removedAttachmentIds = emptySet(),
            attachmentOrder = mem.attachments.map { it.id.toString() }
        )
        editHistory.reset(initial)
        editDraft = initial
        newTag = ""
        isEditing = true
    }

    // 从分享卡片页“编辑记忆”进入时，等记忆加载完成后直接进入编辑态并回填字段。
    var didAutoEdit by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(memory?.id, startInEditMode) {
        val mem = memory
        if (startInEditMode && !didAutoEdit && mem != null) {
            didAutoEdit = true
            enterEditMode(mem)
        }
    }

    LaunchedEffect(showEditRecordingDialog, editAudioElapsedMs) {
        if (showEditRecordingDialog && editAudioElapsedMs >= MemoryDetailViewModel.MAX_AUDIO_DURATION_MS) {
            viewModel.stopAudioRecording { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
            showEditRecordingDialog = false
            Toast.makeText(context, "录音已达 5 分钟上限，已保存为语音附件", Toast.LENGTH_LONG).show()
        }
    }

    BackHandler(enabled = isEditing) { if (!isSaving) cancelEditing() }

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
                    IconButton(onClick = {
                        if (isEditing) {
                            if (!isSaving) cancelEditing()
                        } else {
                            onBackClick()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(
                            enabled = !isSaving,
                            onClick = {
                                memory?.let { mem ->
                                    val draft = editDraft
                                    val trimmedLocation = draft.locationName.trim().takeIf { it.isNotBlank() }
                                    val locationNameChanged = trimmedLocation != mem.locationName
                                    val pickedLatitude = draft.latitude
                                    val pickedLongitude = draft.longitude
                                    val hasPickedCoordinates = pickedLatitude != null && pickedLongitude != null
                                    val finalLatitude = when {
                                        hasPickedCoordinates -> pickedLatitude
                                        trimmedLocation == null && !locationNameChanged -> mem.latitude
                                        else -> null
                                    }
                                    val finalLongitude = when {
                                        hasPickedCoordinates -> pickedLongitude
                                        trimmedLocation == null && !locationNameChanged -> mem.longitude
                                        else -> null
                                    }
                                    val selectedPeople = allPeople.filter { it.id.toString() in draft.personIds }
                                    val updated = mem.copy(
                                        text = draft.text,
                                        tags = draft.tags,
                                        moodTag = draft.mood,
                                        weatherIcon = draft.weather,
                                        createdAt = Date(draft.timestamp.takeIf { it > 0L } ?: mem.createdAt.time),
                                        locationName = trimmedLocation,
                                        latitude = finalLatitude,
                                        longitude = finalLongitude,
                                        people = selectedPeople
                                    )
                                    val removedIds = mem.attachments
                                        .filter { it.id.toString() in draft.removedAttachmentIds }
                                        .map { it.id.toString() }
                                    viewModel.saveEdits(
                                        updated = updated,
                                        personIds = selectedPeople.map { it.id.toString() },
                                        removedAttachmentIds = removedIds,
                                        orderedExistingAttachmentIds = draft.attachmentOrder.filter { id ->
                                            id !in draft.removedAttachmentIds &&
                                                mem.attachments.any { it.id.toString() == id }
                                        },
                                        onSaved = { isEditing = false },
                                        onError = { message ->
                                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Save, contentDescription = "保存")
                            }
                        }
                        IconButton(onClick = { cancelEditing() }, enabled = !isSaving) {
                            Text("取消", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        val isFavorite = memory?.isFavorite == true
                        IconButton(onClick = { viewModel.toggleFavorite() }) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (isFavorite) "取消收藏" else "收藏",
                                tint = if (isFavorite) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(onClick = onShareClick) {
                            Icon(Icons.Default.Share, contentDescription = "分享")
                        }
                        IconButton(onClick = {
                            memory?.let { mem -> enterEditMode(mem) }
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
                    DateTimeCard(
                        initialTimestamp = editDraft.timestamp.takeIf { it > 0L } ?: mem.createdAt.time,
                        onTimestampChanged = { commitEdit(editDraft.copy(timestamp = it)) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { undoEdit() },
                            enabled = editHistory.canUndo && !isSaving,
                            modifier = Modifier.height(40.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(AppRadius.chip)
                        ) {
                            Text("撤销", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { redoEdit() },
                            enabled = editHistory.canRedo && !isSaving,
                            modifier = Modifier.height(40.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(AppRadius.chip)
                        ) {
                            Text("重做", fontSize = 13.sp)
                        }
                        Text(
                            text = if (editHistory.canUndo) "可撤销 ${editHistory.undoDepth} 步" else "编辑可撤销/重做",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    EditContent(
                        text = editDraft.text,
                        onTextChange = { commitEdit(editDraft.copy(text = it), coalesceKey = "text") },
                        tags = editDraft.tags,
                        onRemoveTag = { tag ->
                            commitEdit(editDraft.copy(tags = editDraft.tags - tag))
                        },
                        newTag = newTag,
                        onNewTagChange = { newTag = it },
                        onAddTag = {
                            val t = newTag.trim()
                            if (t.isNotBlank() && t !in editDraft.tags) {
                                commitEdit(editDraft.copy(tags = editDraft.tags + t))
                                newTag = ""
                            }
                        },
                        mood = editDraft.mood,
                        onMoodChange = { mood ->
                            commitEdit(editDraft.copy(mood = if (editDraft.mood == mood) null else mood))
                        },
                        weather = editDraft.weather,
                        onWeatherChange = { weather -> commitEdit(editDraft.copy(weather = weather)) }
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                    EditLocationSection(
                        locationName = editDraft.locationName,
                        latitude = editDraft.latitude,
                        longitude = editDraft.longitude,
                        onLocationNameChange = { newName ->
                            // 手动改文字后旧坐标不再可信，清空等待重新地图选点或保存为纯文字地点。
                            commitEdit(
                                editDraft.copy(locationName = newName, latitude = null, longitude = null),
                                coalesceKey = "location"
                            )
                        },
                        onClearLocation = {
                            commitEdit(editDraft.copy(locationName = "", latitude = null, longitude = null))
                        },
                        onMapPickClick = { showMapPicker = true }
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                    EditPeopleSection(
                        allPeople = allPeople,
                        selectedIds = editDraft.personIds,
                        onToggle = { id ->
                            val nextIds = if (id in editDraft.personIds) {
                                editDraft.personIds - id
                            } else {
                                editDraft.personIds + id
                            }
                            commitEdit(editDraft.copy(personIds = nextIds))
                        }
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                    val existingById = mem.attachments.associateBy { it.id.toString() }
                    val visibleExistingIds = editDraft.attachmentOrder.filter { id ->
                        id !in editDraft.removedAttachmentIds && existingById.containsKey(id)
                    }
                    EditAttachmentsSection(
                        attachments = visibleExistingIds.mapNotNull { existingById[it] } +
                            viewModel.pendingAttachments.map { MemoryMapper.toDomain(it) },
                        onAddClick = { editPhotoPicker.launch("image/*") },
                        onAddVideoClick = { editVideoPicker.launch("video/*") },
                        onRecordClick = { pendingEditRecordPermission = true },
                        onRemoveClick = { attachment ->
                            val id = attachment.id.toString()
                            val pending = viewModel.pendingAttachments.firstOrNull { it.id == id }
                            if (pending != null) {
                                viewModel.removePendingAttachment(pending)
                            } else {
                                commitEdit(
                                    editDraft.copy(
                                        removedAttachmentIds = editDraft.removedAttachmentIds + id
                                    )
                                )
                            }
                        },
                        onMoveClick = { attachment, delta ->
                            val id = attachment.id.toString()
                            val currentVisible = editDraft.attachmentOrder.filter { itemId ->
                                itemId !in editDraft.removedAttachmentIds &&
                                    existingById.containsKey(itemId)
                            }
                            val currentIndex = currentVisible.indexOf(id)
                            val neighborIndex = currentIndex + delta
                            if (currentIndex >= 0 && neighborIndex in currentVisible.indices) {
                                val neighborId = currentVisible[neighborIndex]
                                val fromFull = editDraft.attachmentOrder.indexOf(id)
                                val toFull = editDraft.attachmentOrder.indexOf(neighborId)
                                if (fromFull >= 0 && toFull >= 0) {
                                    commitEdit(
                                        editDraft.copy(
                                            attachmentOrder = AttachmentOrderPolicy.move(
                                                editDraft.attachmentOrder,
                                                fromFull,
                                                toFull
                                            )
                                        )
                                    )
                                }
                            }
                        },
                        reorderableIds = visibleExistingIds.toSet()
                    )

                    Spacer(modifier = Modifier.height(32.dp))
                } else {
                    ReadContent(
                        mem,
                        onImageClick = { fullscreenImage = it },
                        onVideoClick = { file ->
                            if (!VideoSupport.openWithSystemPlayer(context, file)) {
                                Toast.makeText(context, "无法打开视频，文件可能已被移除", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCopyClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val copied = clipboard?.let {
                                it.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "记忆文字",
                                        MemoryPlainTextPolicy.format(mem)
                                    )
                                )
                                true
                            } ?: false
                            Toast.makeText(
                                context,
                                if (copied) "已复制记忆文字" else "复制失败，请重试",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            }
        }
    }

    if (showMapPicker) {
        MapPickerDialog(
            initialLatitude = editDraft.latitude,
            initialLongitude = editDraft.longitude,
            initialName = editDraft.locationName.takeIf { it.isNotBlank() },
            onDismiss = { showMapPicker = false },
            onPicked = { picked ->
                showMapPicker = false
                commitEdit(
                    editDraft.copy(
                        locationName = picked.name,
                        latitude = picked.latitude,
                        longitude = picked.longitude
                    )
                )
                Toast.makeText(context, "已选择地点：${picked.name}", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (pendingEditRecordPermission) {
        PermissionHandler(
            permissions = listOf(PermissionType.RECORD_AUDIO),
            onAllGranted = {
                pendingEditRecordPermission = false
                if (viewModel.startAudioRecording()) {
                    showEditRecordingDialog = true
                } else {
                    Toast.makeText(context, "无法开始录音，请检查麦克风是否被其他应用占用", Toast.LENGTH_SHORT).show()
                }
            },
            onDenied = { pendingEditRecordPermission = false }
        )
    }

    if (showEditRecordingDialog && isEditAudioRecording) {
        AudioRecordingDialog(
            elapsedMs = editAudioElapsedMs,
            maxDurationMs = MemoryDetailViewModel.MAX_AUDIO_DURATION_MS,
            onStop = {
                viewModel.stopAudioRecording { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
                showEditRecordingDialog = false
            },
            onCancel = {
                viewModel.cancelAudioRecording()
                showEditRecordingDialog = false
            }
        )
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
    onMoodChange: (String) -> Unit,
    weather: String?,
    onWeatherChange: (String?) -> Unit
) {
    Text("记录内容", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp),
        placeholder = { Text("记录此刻的想法...") },
        visualTransformation = MarkdownVisualTransformation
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

    Spacer(modifier = Modifier.height(20.dp))
    Text("天气", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
    WeatherSelector(
        selectedCode = weather,
        onToggle = onWeatherChange
    )
}

@Composable
private fun EditLocationSection(
    locationName: String,
    latitude: Double?,
    longitude: Double?,
    onLocationNameChange: (String) -> Unit,
    onClearLocation: () -> Unit,
    onMapPickClick: () -> Unit
) {
    Text("地点", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = locationName,
        onValueChange = onLocationNameChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("添加地点，例如：南京市 · 玄武湖") },
        trailingIcon = if (locationName.isNotBlank()) {
            {
                IconButton(onClick = onClearLocation) {
                    Icon(Icons.Default.Close, contentDescription = "清除地点")
                }
            }
        } else {
            null
        }
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onMapPickClick,
            modifier = Modifier.height(40.dp),
            shape = RoundedCornerShape(AppRadius.chip),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("在地图上选点", fontSize = 13.sp)
        }
        if (latitude != null && longitude != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "已记录坐标 ${formatCoordinates(latitude, longitude)}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditPeopleSection(
    allPeople: List<Person>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit
) {
    Text("和谁在一起", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(8.dp))
    if (allPeople.isEmpty()) {
        Text(
            text = "还没有添加人物，可在「我的 - 人物管理」中添加后再回来选择",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            allPeople.forEach { person ->
                val id = person.id.toString()
                val selected = id in selectedIds
                FilterChip(
                    selected = selected,
                    onClick = { onToggle(id) },
                    label = { Text(person.name) },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize)
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }
}

@Composable
private fun EditAttachmentsSection(
    attachments: List<Attachment>,
    onAddClick: () -> Unit,
    onAddVideoClick: () -> Unit,
    onRecordClick: () -> Unit,
    onRemoveClick: (Attachment) -> Unit,
    onMoveClick: ((Attachment, Int) -> Unit)? = null,
    reorderableIds: Set<String>? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("附件", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (attachments.isNotEmpty()) {
            Text(
                text = "${attachments.size} 个",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    if (attachments.isNotEmpty()) {
        ThumbnailGrid(
            attachments = attachments,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (attachments.size == 1) 200.dp else 170.dp),
            onRemoveClick = onRemoveClick,
            onMove = onMoveClick,
            reorderableIds = reorderableIds
        )
        if (onMoveClick != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "点击缩略图左下/右下箭头调整已有照片或视频的展示顺序（支持撤销）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onAddClick,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AddPhotoAlternate,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("添加照片")
        }
        OutlinedButton(
            onClick = onAddVideoClick,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.VideoLibrary,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("添加视频")
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedButton(
        onClick = onRecordClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("录制语音附件（最长 5 分钟）")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadContent(
    mem: Memory,
    onImageClick: (File) -> Unit = {},
    onVideoClick: (File) -> Unit = {},
    onCopyClick: () -> Unit = {}
) {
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dateFormat.format(mem.createdAt),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onCopyClick,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Text("复制文字", style = MaterialTheme.typography.labelMedium)
        }
    }

    WeatherOptions.displayText(mem.weatherIcon)?.let { weatherText ->
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "天气：$weatherText",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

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

    // 背景音乐：展示歌名/歌手/平台或来源，点击联动对应音乐 App 或复制歌名兜底。
    mem.music?.let { music ->
        Spacer(modifier = Modifier.height(12.dp))
        val detailContext = LocalContext.current
        val musicRegistry = remember(detailContext) { MusicPlatformRegistry(detailContext) }
        MusicSummaryCard(
            music = music,
            actionLabel = if (music.platform == MusicPlatform.MANUAL) "复制歌名" else "去听",
            onAction = {
                val message = musicRegistry.openSavedMusic(music)
                if (message.isNotBlank()) {
                    Toast.makeText(detailContext, message, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // Text content
    if (mem.text.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = rememberMarkdownText(mem.text),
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
                    val videoFile = remember(attachment.path) { AttachmentStore.resolveFile(attachment.path) }
                    if (videoFile.exists() && videoFile.length() > 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onVideoClick(videoFile) }
                        ) {
                            VideoThumbnail(
                                attachment = attachment,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = "点击视频用系统播放器打开",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "视频文件不存在或已被清理",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Attachment.Kind.AUDIO -> {
                    AudioAttachmentItem(
                        attachment = attachment,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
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
