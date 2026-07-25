package com.recallingmemories.ui.record

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.ui.component.AddTagBottomSheet
import com.recallingmemories.ui.component.AttachmentOptionCard
import com.recallingmemories.ui.component.AvatarView
import com.recallingmemories.ui.component.DateTimeCard
import com.recallingmemories.ui.component.EmojiPickerBottomSheet
import com.recallingmemories.ui.component.MoodSlider
import com.recallingmemories.ui.component.PermissionHandler
import com.recallingmemories.ui.component.PermissionType
import com.recallingmemories.ui.component.RecordHeader
import com.recallingmemories.ui.component.ThumbnailGrid
import com.recallingmemories.ui.theme.AppRadius
import com.recallingmemories.ui.theme.AppSpacing
import java.util.Date
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordScreen(
    onNavigateToTimeline: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onShareMemory: (String) -> Unit = {},
    viewModel: RecordViewModel = hiltViewModel()
) {
    val draftText by viewModel.draftText
    val spacetimeAnchor by viewModel.spacetimeAnchor
    val selectedPeople = viewModel.selectedPeople
    val selectedMood by viewModel.selectedMood
    val moodScore by viewModel.moodScore
    val isRecording by viewModel.isRecording.collectAsState()
    val speechTranscript by viewModel.speechTranscript.collectAsState()
    val attachments = viewModel.attachments
    val availablePeople = viewModel.availablePeople
    val tags = viewModel.tags

    val context = LocalContext.current
    var showPeoplePicker by rememberSaveable { mutableStateOf(false) }
    var showAddTagSheet by rememberSaveable { mutableStateOf(false) }
    var showEmojiPicker by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by rememberSaveable { mutableStateOf(false) }
    var pendingPhotoAction by rememberSaveable { mutableStateOf(false) }
    var pendingAudioAction by rememberSaveable { mutableStateOf(false) }
    // 语音聆听弹窗：权限授予后打开，识别完成/取消后关闭。
    var showSpeechDialog by rememberSaveable { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.addAttachmentFromUri(it, context) }
    }

    if (pendingPhotoAction) {
        PermissionHandler(
            permissions = listOf(
                PermissionType.READ_MEDIA_IMAGES,
                PermissionType.READ_MEDIA_VIDEO
            ),
            onAllGranted = {
                pendingPhotoAction = false
                photoPickerLauncher.launch("image/*")
            },
            onDenied = { pendingPhotoAction = false }
        )
    }

    if (pendingAudioAction) {
        PermissionHandler(
            permissions = listOf(PermissionType.RECORD_AUDIO),
            onAllGranted = {
                pendingAudioAction = false
                // 走应用内 SpeechRecognizer（不依赖外部语音 App，国产无 GMS 机器更可用）。
                // 设备若无可用识别服务，start 返回 false，Toast 提示而非闪退。
                val started = viewModel.startListening()
                if (started) {
                    showSpeechDialog = true
                } else {
                    Toast.makeText(
                        context,
                        "当前设备无可用语音识别服务，请安装语音输入法后重试",
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            onDenied = { pendingAudioAction = false }
        )
    }

    val canSave = draftText.isNotBlank() || attachments.isNotEmpty()
    val charCount = draftText.length

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RecordHeader(
            onSearchClick = onNavigateToSearch,
            onMoreClick = { showMoreMenu = true },
            moreContent = {
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("存为草稿") },
                        onClick = {
                            showMoreMenu = false
                            viewModel.saveDraft()
                            Toast.makeText(context, "已存为草稿", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("清空内容") },
                        onClick = {
                            showMoreMenu = false
                            viewModel.clearDraft()
                            Toast.makeText(context, "已清空", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.lg)
        ) {
            DateTimeCard(
                initialTimestamp = spacetimeAnchor?.timestamp?.time ?: System.currentTimeMillis(),
                onTimestampChanged = { timestamp ->
                    viewModel.updateTimestamp(timestamp)
                }
            )

            Spacer(modifier = Modifier.height(22.dp))

            // 此刻 - 文本输入区
            SectionLabel(title = "此刻")

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(AppRadius.largeCard)
                    )
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { viewModel.updateDraft(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp),
                    placeholder = {
                        Text(
                            text = if (isRecording) "聆听中…" else "记录此刻的想法...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                        errorBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$charCount / 500",
                    fontSize = 12.sp,
                    color = if (charCount > 450) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "B" to "**",
                        "I" to "*",
                        "•" to "\n- "
                    ).forEach { (tool, marker) ->
                        Surface(
                            onClick = { viewModel.appendToText(marker) },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent
                        ) {
                            Text(
                                text = tool,
                                modifier = Modifier.padding(8.dp),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                    Surface(
                        onClick = { showEmojiPicker = true },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Transparent
                    ) {
                        Text(
                            text = "😀",
                            modifier = Modifier.padding(8.dp),
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // 标签区
            Spacer(modifier = Modifier.height(22.dp))
            SectionLabel(title = "标签")

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                tags.forEach { tag ->
                    Surface(
                        onClick = { viewModel.removeTag(tag) },
                        shape = RoundedCornerShape(AppRadius.chip),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = tag,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                val defaultTags = listOf("午后", "顿悟", "激动", "平静", "怅然")
                defaultTags.filter { it !in tags }.forEach { tag ->
                    Surface(
                        onClick = { viewModel.addTag(tag) },
                        shape = RoundedCornerShape(AppRadius.chip),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Text(
                            text = tag,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    onClick = { showAddTagSheet = true },
                    shape = RoundedCornerShape(AppRadius.chip),
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "+ 添加标签",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // 心情
            Spacer(modifier = Modifier.height(22.dp))
            SectionLabel(title = "心情")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                viewModel.moodOptions.forEach { mood ->
                    val selected = selectedMood == mood
                    Surface(
                        onClick = { viewModel.toggleMood(mood) },
                        shape = RoundedCornerShape(AppRadius.chip),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        contentColor = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Text(
                            text = mood,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // 心情滑块
            Spacer(modifier = Modifier.height(16.dp))
            MoodSlider(
                moodScore = moodScore,
                onMoodChanged = { viewModel.updateMoodScore(it) }
            )

            // 附件选项
            Spacer(modifier = Modifier.height(22.dp))
            SectionLabel(title = "附件")

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AttachmentOptionCard(
                        icon = Icons.Default.AddPhotoAlternate,
                        title = "照片",
                        hint = "记录画面",
                        iconBackgroundColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        onClick = { pendingPhotoAction = true },
                        modifier = Modifier.weight(1f)
                    )
                    AttachmentOptionCard(
                        icon = Icons.Default.LocationOn,
                        title = "位置",
                        hint = "标记地点",
                        iconBackgroundColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                        iconTint = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            // 点击后给出反馈：正在获取 -> 成功显示地点 / 失败提示。
                            Toast.makeText(context, "正在获取位置...", Toast.LENGTH_SHORT).show()
                            viewModel.captureSpacetimeAnchor { loc ->
                                Toast.makeText(
                                    context,
                                    if (loc != null) "已标记位置：$loc" else "未获取到位置，仅记录当前时间",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AttachmentOptionCard(
                        icon = Icons.Default.Mic,
                        title = "语音",
                        hint = "说出感受",
                        iconBackgroundColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        iconTint = MaterialTheme.colorScheme.error,
                        onClick = { pendingAudioAction = true },
                        modifier = Modifier.weight(1f)
                    )
                    AttachmentOptionCard(
                        icon = Icons.Default.Person,
                        title = "人物",
                        hint = if (selectedPeople.isEmpty()) "和谁一起" else "${selectedPeople.size}人同行",
                        iconBackgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        iconTint = MaterialTheme.colorScheme.primary,
                        onClick = { showPeoplePicker = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 已选人物（点击可移除）
            if (selectedPeople.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    selectedPeople.forEach { person ->
                        Surface(
                            onClick = { viewModel.removePerson(person) },
                            shape = RoundedCornerShape(AppRadius.chip),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarView(name = person.name, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = person.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // 附件预览
            if (attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                SectionLabel(title = "已添加附件")
                ThumbnailGrid(
                    attachments = attachments.map { it.toDomainAttachment() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (attachments.size == 1) 220.dp else 180.dp),
                    onRemoveClick = { domainAttachment ->
                        // 按 id 找回对应的实体并删除（含磁盘文件）。
                        attachments.firstOrNull { it.id.toString() == domainAttachment.id.toString() }
                            ?.let { viewModel.removeAttachment(it) }
                    }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 保存按钮
            Button(
                onClick = {
                    viewModel.save { Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show() }
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(AppRadius.card),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = "保存此刻",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp
                )
            }

            // 次要操作
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    viewModel.saveDraft()
                    Toast.makeText(context, "已存为草稿", Toast.LENGTH_SHORT).show()
                }) {
                    Text("存草稿", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.width(24.dp))
                TextButton(onClick = {
                    viewModel.clearDraft()
                }) {
                    Text("重写", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.width(24.dp))
                TextButton(
                    onClick = {
                        if (!canSave) {
                            Toast.makeText(context, "请先写下内容再分享", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.save { memoryId ->
                                Toast.makeText(context, "已保存，正在生成分享卡片", Toast.LENGTH_SHORT).show()
                                onShareMemory(memoryId)
                            }
                        }
                    }
                ) {
                    Text("分享", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAddTagSheet) {
        AddTagBottomSheet(
            existingTags = tags,
            onDismiss = { showAddTagSheet = false },
            onTagAdded = { viewModel.addTag(it) }
        )
    }

    if (showEmojiPicker) {
        EmojiPickerBottomSheet(
            onDismiss = { showEmojiPicker = false },
            onEmojiSelected = { emoji -> viewModel.appendToText(emoji) }
        )
    }

    if (showPeoplePicker) {
        PeoplePickerDialog(
            availablePeople = availablePeople,
            selectedPeople = selectedPeople,
            onPersonSelected = { person -> viewModel.addPerson(person) },
            onDismiss = { showPeoplePicker = false }
        )
    }

    if (showSpeechDialog) {
        // 识别完成（isRecording 变 false）且无文本时自动关闭；有文本则留在弹窗等用户确认插入。
        if (!isRecording && speechTranscript.isBlank()) {
            showSpeechDialog = false
        }
        SpeechListeningDialog(
            transcript = speechTranscript,
            isRecording = isRecording,
            onInsert = {
                viewModel.appendTranscriptToDraft()
                viewModel.stopListening()
                showSpeechDialog = false
            },
            onCancel = {
                viewModel.stopListening()
                showSpeechDialog = false
            }
        )
    }
}

@Composable
private fun SpeechListeningDialog(
    transcript: String,
    isRecording: Boolean,
    onInsert: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        icon = {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(if (isRecording) "聆听中…" else "识别完成")
        },
        text = {
            Text(
                text = transcript.ifBlank { "请说话…" },
                style = MaterialTheme.typography.bodyLarge,
                color = if (transcript.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        },
        confirmButton = {
            TextButton(
                onClick = onInsert,
                enabled = transcript.isNotBlank()
            ) {
                Text("插入")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 3.sp,
        modifier = Modifier.padding(bottom = 12.dp)
    )
}

@Composable
private fun PeoplePickerDialog(
    availablePeople: List<PersonEntity>,
    selectedPeople: List<PersonEntity>,
    onPersonSelected: (PersonEntity) -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择人物") },
        text = {
            if (availablePeople.isEmpty()) {
                Text(
                    text = "还没有添加人物，请先在「人物管理」中添加。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    availablePeople.forEach { person ->
                        val isSelected = selectedPeople.any { it.id == person.id }
                        Surface(
                            onClick = { onPersonSelected(person) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(AppSpacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarView(
                                    name = person.name,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.width(AppSpacing.md))
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Text(
                                        text = "已选择",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成")
            }
        }
    )
}

private fun AttachmentEntity.toDomainAttachment(): Attachment {
    return Attachment(
        id = runCatching { UUID.fromString(id) }.getOrDefault(UUID.randomUUID()),
        kind = Attachment.Kind.fromRaw(kindRaw),
        path = path,
        thumbnailPath = thumbnailPath,
        duration = duration,
        createdAt = Date(createdAt)
    )
}
