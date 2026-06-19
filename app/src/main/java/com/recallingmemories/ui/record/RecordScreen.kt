package com.recallingmemories.ui.record

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.ui.component.MoodChip
import com.recallingmemories.ui.component.PermissionHandler
import com.recallingmemories.ui.component.PermissionType
import com.recallingmemories.ui.component.TagInput

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(
    onNavigateToTimeline: () -> Unit = {},
    viewModel: RecordViewModel = hiltViewModel()
) {
    val draftText by viewModel.draftText
    val spacetimeAnchor by viewModel.spacetimeAnchor
    val selectedPeople = viewModel.selectedPeople
    val selectedMood by viewModel.selectedMood
    val isRecording by viewModel.isRecording
    val attachments = viewModel.attachments
    val availablePeople = viewModel.availablePeople

    val context = LocalContext.current
    var showPeoplePicker by remember { mutableStateOf(false) }
    var pendingPhotoAction by remember { mutableStateOf(false) }
    var pendingAudioAction by remember { mutableStateOf(false) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                viewModel.appendToDraft(matches[0])
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            viewModel.addAttachmentFromUri(it, context)
        }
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
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                speechLauncher.launch(intent)
            },
            onDenied = { pendingAudioAction = false }
        )
    }

    LaunchedEffect(Unit) {
        viewModel.captureSpacetimeAnchor()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("此刻") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Input area
            OutlinedTextField(
                value = draftText,
                onValueChange = { viewModel.updateDraft(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .verticalScroll(rememberScrollState()),
                placeholder = {
                    Text(
                        text = if (isRecording) "聆听中…" else "记录此刻的想法…",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent
                )
            )

            // Spacetime anchor display
            spacetimeAnchor?.let { anchor ->
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "🕐 ${anchor.timeDescription}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    anchor.locationName?.let { location ->
                        Text(
                            text = "📍 $location",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Selected people strip
            if (selectedPeople.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedPeople.forEach { person ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "移除",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { viewModel.removePerson(person) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Mood picker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                viewModel.moodOptions.forEach { mood ->
                    MoodChip(
                        mood = mood,
                        selected = selectedMood == mood,
                        onClick = { viewModel.toggleMood(mood) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tag input
            val tags = viewModel.tags
            TagInput(
                tags = tags,
                onTagAdded = { viewModel.addTag(it) },
                onTagRemoved = { viewModel.removeTag(it) }
            )

            Spacer(modifier = Modifier.weight(1f))

            // Selected people strip
            if (selectedPeople.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedPeople.forEach { person ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "移除",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { viewModel.removePerson(person) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Bottom toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconButton(onClick = { pendingPhotoAction = true }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "添加照片或视频",
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(onClick = { pendingAudioAction = true }) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Clear else Icons.Default.PlayArrow,
                            contentDescription = if (isRecording) "停止录音" else "开始语音转文字",
                            tint = if (isRecording) Color.Red else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(onClick = { showPeoplePicker = true }) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "和谁在一起",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        viewModel.save()
                        onNavigateToTimeline()
                    },
                    enabled = draftText.isNotBlank() || attachments.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (draftText.isNotBlank() || attachments.isNotEmpty()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Text("保存")
                }
            }

            // People picker dialog
            if (showPeoplePicker) {
                PeoplePickerDialog(
                    availablePeople = availablePeople,
                    selectedPeople = selectedPeople,
                    onPersonSelected = { person ->
                        viewModel.addPerson(person)
                    },
                    onDismiss = { showPeoplePicker = false }
                )
            }
        }
    }
}

@Composable
private fun PeoplePickerDialog(
    availablePeople: List<com.recallingmemories.data.model.PersonEntity>,
    selectedPeople: List<com.recallingmemories.data.model.PersonEntity>,
    onPersonSelected: (com.recallingmemories.data.model.PersonEntity) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择人物") },
        text = {
            if (availablePeople.isEmpty()) {
                Text(
                    text = "还没有添加人物，请先在「人物管理」中添加。",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Column {
                    availablePeople.forEach { person ->
                        val isSelected = selectedPeople.any { it.id == person.id }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPersonSelected(person) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.weight(1f))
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成")
            }
        }
    )
}
