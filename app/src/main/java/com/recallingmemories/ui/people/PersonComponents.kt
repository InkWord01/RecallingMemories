package com.recallingmemories.ui.people

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.recallingmemories.data.db.PersonWithMemoryCount
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.ui.component.AvatarView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 人物编辑弹窗的提交结果。 */
data class PersonFormData(
    val name: String,
    val avatarPath: String?,
    val relationship: String?,
    val birthday: String?,
    val note: String?,
    val phone: String? = null
)

private val RELATIONSHIP_PRESETS = listOf("家人", "朋友", "同事", "同学", "恋人")

fun PersonWithMemoryCount.toPersonEntity(): PersonEntity = PersonEntity(
    id = id,
    name = name,
    phone = phone,
    contactIdentifier = contactIdentifier,
    avatarPath = avatarPath,
    relationship = relationship,
    birthday = birthday,
    note = note
)

fun formatBirthdayDisplay(value: String?): String? {
    if (value.isNullOrBlank()) return null
    return runCatching {
        LocalDate.parse(value).format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA))
    }.getOrElse { value }
}

private fun birthdayToUtcMillis(value: String?): Long? = runCatching {
    if (value.isNullOrBlank()) null
    else LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}.getOrNull()

private fun utcMillisToIsoDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()

/**
 * 人物新增/编辑弹窗：头像、姓名、关系（预设或自定义）、生日（可选日期选择器）、备注。
 * 头像与关系/生日/备注均为可选，只有姓名必填；取消不会产生孤立头像文件。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonInputDialog(
    title: String,
    initialName: String,
    initialAvatarPath: String?,
    initialRelationship: String? = null,
    initialBirthday: String? = null,
    initialNote: String? = null,
    initialPhone: String? = null,
    onConfirm: (PersonFormData) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone.orEmpty()) }
    // 未选新图时保留原头像；选中 Uri 后只在点击确认时复制落盘，取消不会产生孤立文件。
    var avatarPath by remember(initialAvatarPath) { mutableStateOf(initialAvatarPath) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var savingAvatar by remember { mutableStateOf(false) }
    var relationship by remember(initialRelationship) { mutableStateOf(initialRelationship.orEmpty()) }
    var birthday by remember(initialBirthday) { mutableStateOf(initialBirthday) }
    var note by remember(initialNote) { mutableStateOf(initialNote.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            // 先只记录 Uri 做预览，不立即落盘。
            selectedUri = uri
        }
    }

    fun submit() {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || savingAvatar) return
        val relationshipValue = relationship.trim().takeIf { it.isNotBlank() }
        val noteValue = note.trim().takeIf { it.isNotBlank() }
        val phoneValue = phone.trim().takeIf { it.isNotBlank() }
        val uriToSave = selectedUri
        if (uriToSave == null) {
            onConfirm(
                PersonFormData(
                    name = trimmedName,
                    // 空串表示「清除头像」，null 表示「保持原头像不变」，由调用方区分处理。
                    avatarPath = avatarPath.orEmpty(),
                    relationship = relationshipValue,
                    birthday = birthday?.takeIf { it.isNotBlank() },
                    note = noteValue,
                    phone = phoneValue
                )
            )
        } else {
            savingAvatar = true
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching { AttachmentStore.saveFromUri(context, uriToSave) }.getOrNull()
                }
                savingAvatar = false
                if (saved != null) {
                    onConfirm(
                        PersonFormData(
                            name = trimmedName,
                            avatarPath = saved.path,
                            relationship = relationshipValue,
                            birthday = birthday?.takeIf { it.isNotBlank() },
                            note = noteValue,
                            phone = phoneValue
                        )
                    )
                } else {
                    Toast.makeText(context, "头像处理失败，请重试", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!savingAvatar) onDismiss() },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !savingAvatar) { photoPicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        val pickedUri = selectedUri
                        if (pickedUri != null) {
                            AsyncImage(
                                model = pickedUri,
                                contentDescription = "头像预览",
                                modifier = Modifier.size(72.dp),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            AvatarView(
                                name = name.ifBlank { "?" },
                                imagePath = avatarPath?.takeIf { it.isNotBlank() },
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }
                    Text(
                        text = "点击头像更换",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (!avatarPath.isNullOrBlank() || selectedUri != null) {
                        TextButton(
                            onClick = {
                                selectedUri = null
                                avatarPath = ""
                            },
                            enabled = !savingAvatar
                        ) {
                            Text("清除头像")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("姓名") },
                    singleLine = true,
                    enabled = !savingAvatar,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("手机号（可选）") },
                    singleLine = true,
                    enabled = !savingAvatar,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "关系",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RELATIONSHIP_PRESETS.forEach { preset ->
                        val selected = relationship.trim() == preset
                        FilterChip(
                            selected = selected,
                            onClick = {
                                relationship = if (selected) "" else preset
                            },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it },
                    label = { Text("关系（可选，可自定义）") },
                    singleLine = true,
                    enabled = !savingAvatar,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        enabled = !savingAvatar,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatBirthdayDisplay(birthday) ?: "选择生日（可选）",
                            maxLines = 1
                        )
                    }
                    if (birthday != null) {
                        IconButton(
                            onClick = { birthday = null },
                            enabled = !savingAvatar
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "清除生日")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（可选）") },
                    enabled = !savingAvatar,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { submit() },
                enabled = name.isNotBlank() && !savingAvatar
            ) {
                Text(if (savingAvatar) "处理中…" else "确认")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !savingAvatar
            ) {
                Text("取消")
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = birthdayToUtcMillis(birthday)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        birthday = utcMillisToIsoDate(millis)
                    }
                    showDatePicker = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}