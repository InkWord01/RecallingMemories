package com.recallingmemories.ui.record

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.DailyPromptProvider
import com.recallingmemories.domain.model.RecordTemplate
import com.recallingmemories.domain.usecase.EditHistory
import com.recallingmemories.domain.usecase.MarkdownFormat
import com.recallingmemories.domain.usecase.MentionPolicy
import com.recallingmemories.domain.usecase.RecordTextEditPolicy
import com.recallingmemories.domain.usecase.RecordTextSnapshot
import com.recallingmemories.domain.usecase.TagOperations
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.PrivacyConsentManager
import com.recallingmemories.service.SpeechPhase
import com.recallingmemories.service.VideoSupport
import com.recallingmemories.ui.component.AddTagBottomSheet
import com.recallingmemories.ui.component.AudioRecordingDialog
import com.recallingmemories.ui.component.AttachmentOptionCard
import com.recallingmemories.ui.component.formatAudioDuration
import com.recallingmemories.ui.component.AvatarView
import com.recallingmemories.ui.component.DateTimeCard
import com.recallingmemories.ui.component.EmojiPickerBottomSheet
import com.recallingmemories.ui.component.MarkdownVisualTransformation
import com.recallingmemories.ui.component.MoodSlider
import com.recallingmemories.ui.component.WeatherSelector
import com.recallingmemories.ui.component.PermissionHandler
import com.recallingmemories.ui.component.PermissionType
import com.recallingmemories.ui.component.recappBackground
import com.recallingmemories.ui.component.RecordHeader
import com.recallingmemories.ui.component.ThumbnailGrid
import com.recallingmemories.ui.location.LOCATION_PERMISSIONS
import com.recallingmemories.ui.location.LocationPrivacyDialog
import com.recallingmemories.ui.location.LocationSourceSheet
import com.recallingmemories.ui.location.ManualLocationDialog
import com.recallingmemories.ui.location.MapPickerDialog
import com.recallingmemories.ui.location.formatCoordinates
import com.recallingmemories.ui.location.hasAnyLocationPermission
import com.recallingmemories.ui.location.rememberLocationPermissionLauncher
import com.recallingmemories.ui.music.MusicPickerSheet
import com.recallingmemories.ui.music.formatSpeechDuration
import com.recallingmemories.ui.theme.AppRadius
import com.recallingmemories.ui.theme.AppSpacing
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordScreen(
    onNavigateToSearch: () -> Unit = {},
    onShareMemory: (String) -> Unit = {},
    onContinueEditMemory: (String) -> Unit = {},
    autoLocateSignal: Int = 0,
    onAutoLocateHandled: () -> Unit = {},
    recordPersonIdSignal: String? = null,
    onRecordPersonHandled: () -> Unit = {},
    templateSignal: String? = null,
    onTemplateHandled: () -> Unit = {},
    viewModel: RecordViewModel = hiltViewModel()
) {
    val draftText by viewModel.draftText
    val spacetimeAnchor by viewModel.spacetimeAnchor
    val selectedPeople = viewModel.selectedPeople
    val selectedMood by viewModel.selectedMood
    val moodScore by viewModel.moodScore
    val speechState by viewModel.speechState.collectAsState()
    val selectedMusic = viewModel.selectedMusic.value
    val isSpeechActive = speechState.phase == SpeechPhase.PREPARING || speechState.phase == SpeechPhase.LISTENING
    val attachments = viewModel.attachments
    val availablePeople = viewModel.availablePeople
    val mentionUsages = viewModel.mentionUsages
    val tags = viewModel.tags
    val pinnedTags = viewModel.pinnedTags
    val quickTagCandidates = remember(pinnedTags.toList(), tags.toList()) {
        TagOperations.quickTags(
            pinned = pinnedTags.toList(),
            defaults = listOf("午后", "顿悟", "激动", "平静", "怅然"),
            selected = tags.toList(),
            limit = 3
        )
    }
    val savedDrafts by viewModel.savedDrafts
    val pendingResumeDraft by viewModel.pendingResumeDraft
    val currentDraftId by viewModel.currentDraftId
    val isLocationLoading by viewModel.isLocationLoading
    val isSaving by viewModel.isSaving
    val weatherSource = viewModel.weatherSource.value
    val isWeatherLoading = viewModel.isWeatherLoading.value
    val isAudioRecording by viewModel.isAudioRecording
    val audioElapsedMs by viewModel.audioElapsedMs
    val draftSaveState by viewModel.draftSaveState.collectAsState()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val todayPrompt = remember { DailyPromptProvider.promptForDate(LocalDate.now()) }
    // 今日一问默认收起成单行，把首屏空间留给输入与标签/心情/天气/附件；需要时点「展开」。
    var promptExpanded by rememberSaveable { mutableStateOf(false) }
    var emptySaveHint by remember { mutableStateOf(false) }
    var showPeoplePicker by rememberSaveable { mutableStateOf(false) }
    var showAddTagSheet by rememberSaveable { mutableStateOf(false) }
    var showEmojiPicker by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by rememberSaveable { mutableStateOf(false) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var showDraftBox by rememberSaveable { mutableStateOf(false) }
    var pendingAudioAction by rememberSaveable { mutableStateOf(false) }
    var pendingRecordAction by rememberSaveable { mutableStateOf(false) }
    var showRecordingDialog by rememberSaveable { mutableStateOf(false) }
    var showMusicPicker by rememberSaveable { mutableStateOf(false) }
    var showLocationSheet by rememberSaveable { mutableStateOf(false) }
    var showManualLocationDialog by rememberSaveable { mutableStateOf(false) }
    var showLocationPrivacyDialog by rememberSaveable { mutableStateOf(false) }
    var showMapPicker by rememberSaveable { mutableStateOf(false) }

    // 文本输入使用 TextFieldValue 自行维护选区与组合输入，避免 emoji 等双码元字符插入时光标/内容错位。
    var textFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(draftText))
    }
    val editorFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var isEditorFocused by remember { mutableStateOf(false) }
    val editHistory = remember {
        EditHistory<RecordTextSnapshot>(
            maxSteps = RecordTextEditPolicy.MAX_UNDO_STEPS,
            coalesceWindowMs = 800L
        ).apply {
            reset(
                RecordTextSnapshot(
                    text = textFieldValue.text,
                    selectionStart = textFieldValue.selection.start,
                    selectionEnd = textFieldValue.selection.max
                )
            )
        }
    }

    // 离开记录页或切到后台时立即把当前草稿写入草稿箱，避免防抖窗口内丢内容。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.cancelListening()
                viewModel.flushDraftNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.cancelListening()
            viewModel.flushDraftNow()
        }
    }

    // ViewModel 侧被清空、模板恢复或外部切换草稿时同步到输入框，并重置撤销历史。
    LaunchedEffect(draftText) {
        if (draftText != textFieldValue.text) {
            val synced = syncTextFieldValue(textFieldValue, draftText)
            textFieldValue = synced
            editHistory.reset(
                RecordTextSnapshot(
                    text = synced.text,
                    selectionStart = synced.selection.start,
                    selectionEnd = synced.selection.max
                )
            )
            emptySaveHint = false
        }
    }

    LaunchedEffect(isSaving, draftSaveState.status) {
        if (draftSaveState.status == DraftSaveStatus.SAVED || (draftSaveState.status == DraftSaveStatus.IDLE && !isSaving)) {
            emptySaveHint = false
        }
    }

    fun applyEditorValue(newValue: TextFieldValue, forceIsolated: Boolean = false) {
        val limited = limitTextFieldValue(newValue)
        val oldText = textFieldValue.text
        if (limited.text != oldText) {
            val coalesceKey = if (forceIsolated) {
                null
            } else {
                RecordTextEditPolicy.coalesceKey(oldText, limited.text)
            }
            val start = limited.selection.start.coerceIn(0, limited.text.length)
            val end = limited.selection.max.coerceIn(start, limited.text.length)
            editHistory.commit(
                RecordTextSnapshot(limited.text, start, end),
                coalesceKey = coalesceKey,
                now = System.currentTimeMillis()
            )
            textFieldValue = limited
            viewModel.updateDraft(limited.text)
            emptySaveHint = false
        } else if (limited.selection != textFieldValue.selection || limited.composition != textFieldValue.composition) {
            textFieldValue = limited
        }
    }

    fun handleInputChange(newValue: TextFieldValue) {
        applyEditorValue(newValue)
    }

    fun undoEdit() {
        val snapshot = editHistory.undo() ?: return
        val restored = TextFieldValue(
            text = snapshot.text,
            selection = TextRange(snapshot.selectionStart, snapshot.selectionEnd)
        )
        textFieldValue = restored
        viewModel.updateDraft(snapshot.text)
        emptySaveHint = false
    }

    fun redoEdit() {
        val snapshot = editHistory.redo() ?: return
        val restored = TextFieldValue(
            text = snapshot.text,
            selection = TextRange(snapshot.selectionStart, snapshot.selectionEnd)
        )
        textFieldValue = restored
        viewModel.updateDraft(snapshot.text)
        emptySaveHint = false
    }

    fun insertAtCursor(insert: String) {
        val current = textFieldValue
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(start, current.text.length)
        val replaced = current.text.replaceRange(start, end, insert)
        val cursor = (start + insert.length).coerceAtMost(replaced.length)
        applyEditorValue(TextFieldValue(replaced, TextRange(cursor)), forceIsolated = true)
    }

    /** B / I 按钮：已选文字时成对包裹或取消，光标收起时插入空标记对并高亮按钮，不再裸插星号。 */
    fun applyInlineFormat(style: MarkdownFormat.InlineStyle) {
        val current = textFieldValue
        val result = MarkdownFormat.toggleInline(
            raw = current.text,
            selectionStart = current.selection.min,
            selectionEnd = current.selection.max,
            style = style
        )
        applyEditorValue(
            TextFieldValue(result.text, TextRange(result.selectionStart, result.selectionEnd)),
            forceIsolated = true
        )
    }

    fun setPromptCardExpanded(expanded: Boolean) {
        promptExpanded = expanded
    }

    fun replaceDraftText(rawText: String, cursorPosition: Int) {
        val limitedText = RecordViewModel.limitText(rawText)
        val safeCursor = cursorPosition.coerceIn(0, limitedText.length)
        applyEditorValue(TextFieldValue(limitedText, TextRange(safeCursor)), forceIsolated = true)
    }

    fun applyTemplate(template: RecordTemplate) {
        val current = viewModel.draftText.value
        val signature = template.body.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (current.isNotBlank() && signature.isNotBlank() && current.contains(signature)) {
            setPromptCardExpanded(false)
            Toast.makeText(context, "模板「${template.title}」已在记录中", Toast.LENGTH_SHORT).show()
            return
        }
        val wasBlank = current.isBlank()
        val rawText = if (wasBlank) template.body else current.trimEnd() + "\n\n" + template.body
        val limitedText = RecordViewModel.limitText(rawText)
        val cursor = if (wasBlank) {
            DailyPromptProvider.cursorOffset(template).coerceAtMost(limitedText.length)
        } else {
            limitedText.length
        }
        replaceDraftText(rawText, cursor)
        setPromptCardExpanded(false)
        val truncated = limitedText.length < rawText.length
        Toast.makeText(
            context,
            when {
                wasBlank -> "已套用模板：${template.title}"
                truncated -> "已追加模板：${template.title}（超出 500 字部分已截断）"
                else -> "已在末尾追加模板：${template.title}"
            },
            Toast.LENGTH_SHORT
        ).show()
    }

    fun useDailyPrompt() {
        val current = viewModel.draftText.value
        if (current.codePointCount(0, current.length) >= RecordViewModel.MAX_TEXT_LENGTH) {
            Toast.makeText(context, "已达到 500 字上限，可删减后再插入", Toast.LENGTH_SHORT).show()
            return
        }
        val snippet = "「${todayPrompt.question}」\n"
        val rawText = if (current.isBlank()) snippet else current.trimEnd() + "\n" + snippet
        val limitedText = RecordViewModel.limitText(rawText)
        replaceDraftText(rawText, limitedText.length)
        setPromptCardExpanded(false)
        val message = if (limitedText.length < rawText.length) {
            "已插入今日一问（超出 500 字部分已截断）"
        } else {
            "已插入今日一问，接着写下你的答案"
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    // 离线听写完成：把最终文字一次性插入光标位置（作为单步撤销），然后消费结果避免重复插入。
    LaunchedEffect(speechState.resultId, speechState.phase) {
        if (speechState.phase == SpeechPhase.COMPLETED && speechState.resultId > 0L) {
            val transcript = speechState.finalText
            viewModel.consumeSpeechResult()
            if (transcript.isNotBlank()) {
                insertAtCursor(transcript)
                Toast.makeText(context, "已插入听写内容", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "没听清，再说一次", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 一次多选照片，减少选完一张再次点「照片」的重复操作。
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addAttachmentsFromUris(uris, context) { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 相册选择一个或多个视频（单段限制 60 秒 / 100MB，由 ViewModel 落盘前后校验）。
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addVideosFromUris(uris, context) { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 直接调用系统录像：写入 cache/video 临时文件，EXTRA_DURATION_LIMIT 约束 60 秒，返回后再校验时长与体积。
    var pendingVideoFile by remember { mutableStateOf<File?>(null) }
    val videoRecorderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val capturedFile = pendingVideoFile
        pendingVideoFile = null
        if (result.resultCode == Activity.RESULT_OK && capturedFile != null &&
            capturedFile.exists() && capturedFile.length() > 0L
        ) {
            viewModel.addCapturedVideo(capturedFile, context) { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        } else {
            capturedFile?.let { runCatching { if (it.exists()) it.delete() } }
            if (result.resultCode == Activity.RESULT_OK) {
                Toast.makeText(context, "未获取到录像文件，请检查相机应用是否支持保存到应用", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun launchVideoRecorder() {
        val dir = File(context.cacheDir, "video").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) runCatching { file.delete() }
        }
        val file = File(dir, "video_${System.currentTimeMillis()}.mp4")
        val uri: Uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            Toast.makeText(context, "无法准备录像文件", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 0)
            putExtra(MediaStore.EXTRA_DURATION_LIMIT, 60)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("video", uri)
        }
        pendingVideoFile = file
        runCatching { videoRecorderLauncher.launch(intent) }.onFailure {
            pendingVideoFile = null
            runCatching { if (file.exists()) file.delete() }
            Toast.makeText(context, "无法打开录像机，请检查设备相机应用", Toast.LENGTH_SHORT).show()
        }
    }

    // 直接调用系统相机拍照：写入 cache/camera 临时文件，成功后复制进附件目录并清理临时文件。
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedFile = pendingCameraFile
        pendingCameraFile = null
        if (success && capturedFile != null && capturedFile.exists()) {
            viewModel.addCapturedPhoto(capturedFile) { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        } else {
            capturedFile?.let { runCatching { if (it.exists()) it.delete() } }
        }
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        // 清理一天前异常中断遗留的缓存照片，避免长期占用缓存空间。
        val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) runCatching { file.delete() }
        }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri: Uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            Toast.makeText(context, "无法准备拍照文件", Toast.LENGTH_SHORT).show()
            return
        }
        pendingCameraFile = file
        runCatching { cameraLauncher.launch(uri) }.onFailure {
            pendingCameraFile = null
            runCatching { if (file.exists()) file.delete() }
            Toast.makeText(context, "无法打开相机，请检查设备相机应用", Toast.LENGTH_SHORT).show()
        }
    }

    if (pendingAudioAction) {
        PermissionHandler(
            permissions = listOf(PermissionType.RECORD_AUDIO),
            onAllGranted = {
                pendingAudioAction = false
                // 纯离线 Vosk 听写：不依赖系统语音服务，识别状态由 speechState 驱动。
                viewModel.startListening { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onDenied = { pendingAudioAction = false }
        )
    }

    if (pendingRecordAction) {
        PermissionHandler(
            permissions = listOf(PermissionType.RECORD_AUDIO),
            onAllGranted = {
                pendingRecordAction = false
                if (viewModel.startAudioRecording()) {
                    showRecordingDialog = true
                } else {
                    Toast.makeText(context, "无法开始录音：正在听写，或麦克风被其他应用占用", Toast.LENGTH_SHORT).show()
                }
            },
            onDenied = { pendingRecordAction = false }
        )
    }

    // 达到 5 分钟上限时自动停止并保存，避免录音文件无限增长。
    LaunchedEffect(showRecordingDialog, audioElapsedMs) {
        if (showRecordingDialog && audioElapsedMs >= RecordViewModel.MAX_AUDIO_DURATION_MS) {
            viewModel.stopAudioRecording { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
            showRecordingDialog = false
            Toast.makeText(context, "录音已达 5 分钟上限，已保存为语音附件", Toast.LENGTH_LONG).show()
        }
    }

    val canSave = draftText.isNotBlank() || attachments.isNotEmpty()
    val charCount = draftText.codePointCount(0, draftText.length)
    val parsedDraftText = remember(textFieldValue.text) { MarkdownFormat.parse(textFieldValue.text) }
    val isBoldActive = MarkdownFormat.isStyleActive(
        parsedDraftText,
        textFieldValue.selection.start,
        textFieldValue.selection.end,
        MarkdownFormat.InlineStyle.BOLD
    )
    val isItalicActive = MarkdownFormat.isStyleActive(
        parsedDraftText,
        textFieldValue.selection.start,
        textFieldValue.selection.end,
        MarkdownFormat.InlineStyle.ITALIC
    )
    val anchorName = spacetimeAnchor?.locationName
    val anchorCoordinate = spacetimeAnchor?.coordinate
    val locationHint = when {
        isLocationLoading -> "定位中…"
        !anchorName.isNullOrBlank() -> anchorName
        anchorCoordinate != null -> formatCoordinates(anchorCoordinate.first, anchorCoordinate.second)
        else -> "选择地点"
    }

    fun locateCurrentLocation() {
        viewModel.captureSpacetimeAnchor { loc ->
            val existingName = viewModel.spacetimeAnchor.value?.locationName
            val message = when {
                loc != null -> "已标记位置：$loc"
                !existingName.isNullOrBlank() -> "未获取到新位置，已保留原地点"
                else -> "未获取到位置，请检查定位权限或定位开关"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val locationPermissionLauncher = rememberLocationPermissionLauncher(
        onGranted = { locateCurrentLocation() },
        onDenied = {
            Toast.makeText(context, "未获得定位权限，可改用地图选点或输入地点名称", Toast.LENGTH_SHORT).show()
        }
    )

    fun runAutoWeather() {
        viewModel.requestAutoWeather { ok ->
            if (!ok) {
                Toast.makeText(context, "未能获取本机天气，可稍后重试或手动选择", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val weatherPermissionLauncher = rememberLocationPermissionLauncher(
        onGranted = { runAutoWeather() },
        onDenied = {
            Toast.makeText(context, "未获得定位权限，可手动选择天气", Toast.LENGTH_SHORT).show()
        }
    )

    fun requestAutoWeather() {
        if (!PrivacyConsentManager.isAccepted(context)) {
            Toast.makeText(context, "请先同意隐私说明并开启定位，或直接手动选择天气", Toast.LENGTH_SHORT).show()
            return
        }
        if (context.hasAnyLocationPermission()) {
            runAutoWeather()
        } else {
            weatherPermissionLauncher.launch(LOCATION_PERMISSIONS)
        }
    }

    fun requestCurrentLocationFromSheet() {
        if (!PrivacyConsentManager.isAccepted(context)) {
            showLocationPrivacyDialog = true
            return
        }
        if (context.hasAnyLocationPermission()) {
            locateCurrentLocation()
        } else {
            locationPermissionLauncher.launch(LOCATION_PERMISSIONS)
        }
    }

    // 从人物详情“记录与 TA 的此刻”进入时，自动预选该人物并继续记录。
    LaunchedEffect(recordPersonIdSignal) {
        val personId = recordPersonIdSignal
        if (!personId.isNullOrBlank()) {
            viewModel.addPersonById(personId) { ok ->
                if (!ok) {
                    Toast.makeText(context, "人物不存在或已被删除", Toast.LENGTH_SHORT).show()
                }
            }
            onRecordPersonHandled()
        }
    }

    // 从地图空状态“去记录第一条足迹/自动定位”进入时，自动触发一次定位。
    LaunchedEffect(autoLocateSignal) {
        if (autoLocateSignal > 0) {
            if (!viewModel.isLocationLoading.value) {
                viewModel.captureSpacetimeAnchor { loc ->
                    val message = if (loc != null) "已自动定位：$loc" else "未获取到位置，可稍后手动重试"
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
            onAutoLocateHandled()
        }
    }

    // 从每日提醒通知进入时自动带入模板；若仍在询问是否继续旧草稿，则等用户决策后再应用。
    LaunchedEffect(templateSignal, pendingResumeDraft) {
        val templateId = templateSignal ?: return@LaunchedEffect
        if (pendingResumeDraft != null) return@LaunchedEffect
        DailyPromptProvider.templateById(templateId)?.let { template ->
            applyTemplate(template)
        }
        onTemplateHandled()
    }

    // 输入 `@` 时的可联想状态：仅在编辑器聚焦且光标收起时生效。
    val activeMention = remember(textFieldValue.text, textFieldValue.selection, isEditorFocused) {
        if (!isEditorFocused || !textFieldValue.selection.collapsed) {
            null
        } else {
            MentionPolicy.findActiveMention(textFieldValue.text, textFieldValue.selection.start)
        }
    }
    val availablePeopleSnapshot = availablePeople.toList()
    val mentionUsagesSnapshot = mentionUsages.toList()
    val mentionUsageById = remember(mentionUsagesSnapshot) {
        mentionUsagesSnapshot.associateBy { it.personId }
    }
    val mentionSuggestions = remember(activeMention, availablePeopleSnapshot, mentionUsagesSnapshot) {
        val mention = activeMention ?: return@remember emptyList()
        MentionPolicy.suggest(
            people = availablePeopleSnapshot,
            idOf = { it.id },
            nameOf = { it.name },
            usages = mentionUsagesSnapshot,
            query = mention.query,
            now = System.currentTimeMillis()
        )
    }

    fun selectMention(person: PersonEntity) {
        val trigger = activeMention ?: return
        val current = textFieldValue
        val completion = MentionPolicy.complete(current.text, trigger, person.name)
        applyEditorValue(
            TextFieldValue(completion.text, TextRange(completion.cursor)),
            forceIsolated = true
        )
        viewModel.recordMention(person)
        runCatching { editorFocusRequester.requestFocus() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .recappBackground()
                .imePadding()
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
                            text = {
                                Text(
                                    if (savedDrafts.isNotEmpty()) "草稿箱（${savedDrafts.size}）" else "草稿箱"
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                viewModel.flushDraftNow()
                                showDraftBox = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("保存并分享") },
                            onClick = {
                                showMoreMenu = false
                                if (!canSave) {
                                    Toast.makeText(context, "请先写下内容再分享", Toast.LENGTH_SHORT).show()
                                } else if (!isSaving) {
                                    viewModel.save(
                                        onSaved = { memoryId -> onShareMemory(memoryId) },
                                        onError = { message ->
                                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("粘贴剪贴板") },
                            onClick = {
                                showMoreMenu = false
                                val text = runCatching {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.primaryClip
                                        ?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)
                                        ?.coerceToText(context)
                                        ?.toString()
                                        ?.trim()
                                }.getOrNull().orEmpty()
                                if (text.isBlank()) {
                                    Toast.makeText(context, "剪贴板为空", Toast.LENGTH_SHORT).show()
                                } else {
                                    insertAtCursor(text)
                                    Toast.makeText(context, "已粘贴剪贴板内容", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("清空内容") },
                            onClick = {
                                showMoreMenu = false
                                showClearConfirm = true
                            }
                        )
                    }
                }
            )

// 单屏创作台：日期/位置与今日一问收成短条，输入框 + 紧凑补充信息面板在同一屏内完成；
        // 外层保留滚动兜底（小屏/大字体/已添加附件变多时），默认首屏无需滚动即可填报并提交。
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.lg)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DateTimeCard(
                    initialTimestamp = spacetimeAnchor?.timestamp?.time ?: System.currentTimeMillis(),
                    onTimestampChanged = { timestamp -> viewModel.updateTimestamp(timestamp) },
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = { showLocationSheet = true },
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(AppRadius.chip),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val hasLocation = !spacetimeAnchor?.locationName.isNullOrBlank()
                        Text(
                            text = when {
                                isLocationLoading -> "定位中"
                                hasLocation -> spacetimeAnchor?.locationName.orEmpty()
                                else -> "位置"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasLocation) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 96.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TodayPromptCard(
                prompt = todayPrompt,
                expanded = promptExpanded,
                onToggleExpanded = { setPromptCardExpanded(!promptExpanded) },
                onUsePrompt = { useDailyPrompt() },
                onTemplateSelected = { template -> applyTemplate(template) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 此刻 - 输入框与格式工具放在同一张纸面卡片里，减少独立分区占用。
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(AppRadius.card),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = textFieldValue,
                        onValueChange = { newValue -> handleInputChange(newValue) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 128.dp)
                            .focusRequester(editorFocusRequester)
                            .onFocusChanged { isEditorFocused = it.isFocused },
                        placeholder = {
                            Text(
                                text = if (isSpeechActive) "正在听写…" else "此刻在想什么",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                        visualTransformation = MarkdownVisualTransformation,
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
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$charCount / 500",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (charCount > 450) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        // 背景音乐入口：不新增纵向行，已选歌名在工具条内单行省略；听写中暂不可切换。
                        Surface(
                            onClick = {
                                if (!isSpeechActive) showMusicPicker = true
                            },
                            enabled = !isSpeechActive,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .semantics {
                                    contentDescription = if (selectedMusic != null) {
                                        "背景音乐：${selectedMusic.title}"
                                    } else {
                                        "选择背景音乐"
                                    }
                                },
                            shape = RoundedCornerShape(AppRadius.chip),
                            color = if (selectedMusic != null) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                Color.Transparent
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = if (selectedMusic != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = selectedMusic?.title ?: "音乐",
                                    fontSize = 11.sp,
                                    color = if (selectedMusic != null) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (isSpeechActive) {
                                    viewModel.finishListening()
                                } else {
                                    pendingAudioAction = true
                                }
                            },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = if (isSpeechActive) "完成听写" else "语音转文字",
                                tint = if (isSpeechActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat(MarkdownFormat.InlineStyle.BOLD) },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatBold,
                                contentDescription = if (isBoldActive) "取消加粗" else "加粗",
                                tint = if (isBoldActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat(MarkdownFormat.InlineStyle.ITALIC) },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatItalic,
                                contentDescription = if (isItalicActive) "取消斜体" else "斜体",
                                tint = if (isItalicActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { insertAtCursor("\n- ") },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatListBulleted,
                                contentDescription = "插入列表",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { showEmojiPicker = true },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEmotions,
                                contentDescription = "插入表情",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            RecordMetaPanel(
                selectedPeople = selectedPeople.toList(),
                onRemovePerson = { person -> viewModel.removePerson(person) },
                onOpenPeoplePicker = { showPeoplePicker = true },
                tags = tags.toList(),
                pinnedTags = pinnedTags.toSet(),
                quickTagCandidates = quickTagCandidates,
                onRemoveTag = { tag -> viewModel.removeTag(tag) },
                onAddTag = { tag -> viewModel.addTag(tag) },
                onOpenAddTagSheet = { showAddTagSheet = true },
                moodOptions = viewModel.moodOptions,
                selectedMood = selectedMood,
                moodScore = moodScore,
                onToggleMood = { mood -> viewModel.toggleMood(mood) },
                onMoodScoreChanged = { score -> viewModel.updateMoodScore(score) },
                weatherCode = spacetimeAnchor?.weatherIcon,
                weatherSource = weatherSource,
                isWeatherLoading = isWeatherLoading,
                onToggleWeather = { code -> viewModel.toggleWeather(code) },
                onRequestAutoWeather = { requestAutoWeather() },
                attachments = attachments.map { it.toDomainAttachment() },
                onAttachmentClick = { domainAttachment ->
                    if (domainAttachment.kind == Attachment.Kind.VIDEO) {
                        val file = AttachmentStore.resolveFile(domainAttachment.path)
                        if (!VideoSupport.openWithSystemPlayer(context, file)) {
                            Toast.makeText(context, "无法打开视频，文件可能已被移除", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onRemoveAttachment = { domainAttachment ->
                    attachments.firstOrNull { it.id == domainAttachment.id.toString() }
                        ?.let { viewModel.removeAttachment(it) }
                },
                onCameraClick = { launchCamera() },
                onPhotoClick = { photoPickerLauncher.launch("image/*") },
                onAudioRecordClick = { pendingRecordAction = true },
                onSpeechClick = { pendingAudioAction = true },
                onVideoRecordClick = { launchVideoRecorder() },
                onVideoPickClick = { videoPickerLauncher.launch("video/*") }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        // 常驻底部操作栏：单手拇指可达；键盘弹出时随内容区一起上移，输入框与保存始终可见。
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 听写出错时保留持久错误条（不靠 Toast 自动消失），可重试或关闭。
                if (!isSpeechActive && speechState.phase == SpeechPhase.ERROR && !speechState.errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = speechState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    viewModel.dismissSpeechError()
                                    pendingAudioAction = true
                                },
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Text("重试", fontSize = 12.sp)
                            }
                            IconButton(
                                onClick = { viewModel.dismissSpeechError() },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "关闭听写错误提示",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                if (isSpeechActive) {
                    SpeechDictationBar(
                        phase = speechState.phase,
                        elapsedMs = speechState.elapsedMs,
                        partialText = speechState.partialText,
                        onCancel = { viewModel.cancelListening() },
                        onFinish = { viewModel.finishListening() }
                    )
                } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { undoEdit() },
                        enabled = editHistory.canUndo,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Undo,
                            contentDescription = "撤销",
                            tint = if (editHistory.canUndo) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { redoEdit() },
                        enabled = editHistory.canRedo,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Redo,
                            contentDescription = "重做",
                            tint = if (editHistory.canRedo) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    val savedTimeText = remember(draftSaveState.savedAtMillis) {
                        draftSaveState.savedAtMillis?.let { millis ->
                            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
                        }
                    }
                    val statusText = when {
                        emptySaveHint -> "先写文字，或添加照片/语音"
                        draftSaveState.status == DraftSaveStatus.SAVING -> "正在保存…"
                        draftSaveState.status == DraftSaveStatus.SAVED -> "已自动保存 ${savedTimeText.orEmpty()}"
                        draftSaveState.status == DraftSaveStatus.FAILED -> "保存失败 · 点此重试"
                        else -> "草稿自动保存"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .then(
                                if (draftSaveState.status == DraftSaveStatus.FAILED && !emptySaveHint) {
                                    Modifier
                                        .clip(RoundedCornerShape(AppRadius.chip))
                                        .clickable { viewModel.retryDraftSave() }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (draftSaveState.status == DraftSaveStatus.SAVING && !emptySaveHint) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.5.dp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = statusText,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = when {
                                    emptySaveHint -> MaterialTheme.colorScheme.error
                                    draftSaveState.status == DraftSaveStatus.FAILED -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (!canSave) {
                                emptySaveHint = true
                                runCatching { editorFocusRequester.requestFocus() }
                                keyboardController?.show()
                                return@Button
                            }
                            viewModel.save(
                                onSaved = { memoryId ->
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = "已保存到时光，可继续补充同一条记忆",
                                            actionLabel = "继续补充",
                                            withDismissAction = true,
                                            duration = SnackbarDuration.Long
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            onContinueEditMemory(memoryId)
                                        }
                                    }
                                },
                                onError = { message ->
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                }
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(AppRadius.chip),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "保存中…", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        } else {
                            Text(text = "保存此刻", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                }
            }
        }
    }

        if (activeMention != null) {
            MentionSuggestionPanel(
                suggestions = mentionSuggestions,
                query = activeMention.query,
                totalPeople = availablePeopleSnapshot.size,
                usages = mentionUsageById,
                onSelect = { person -> selectMention(person) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .padding(start = AppSpacing.lg, end = AppSpacing.lg, top = 10.dp, bottom = 72.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 70.dp)
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空当前内容？") },
            text = { Text("已输入的文本、标签、心情、天气、背景音乐和未保存的附件都会被清除，且无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        viewModel.clearDraft()
                        Toast.makeText(context, "已清空", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("清空")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showDraftBox) {
        DraftBoxSheet(
            drafts = savedDrafts,
            currentDraftId = currentDraftId,
            hasCurrentContent = viewModel.hasDraftContent,
            isBusy = isSaving,
            onDismiss = { showDraftBox = false },
            onOpenDraft = { draftId ->
                if (viewModel.openDraft(draftId)) {
                    showDraftBox = false
                    Toast.makeText(context, "已继续编辑草稿", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "草稿不存在或已为空", Toast.LENGTH_SHORT).show()
                }
            },
            onDeleteDraft = { draftId ->
                val deletingCurrent = draftId == currentDraftId
                viewModel.deleteDraft(draftId) { ok ->
                    if (ok) {
                        Toast.makeText(
                            context,
                            if (deletingCurrent) "当前草稿已删除" else "草稿已删除",
                            Toast.LENGTH_SHORT
                        ).show()
                        if (deletingCurrent) showDraftBox = false
                    } else {
                        Toast.makeText(context, "删除失败，请重试", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onSaveAsNewDraft = {
                if (!isSaving) {
                    viewModel.saveCurrentAsNewDraft { stashed ->
                        Toast.makeText(
                            context,
                            if (stashed) "已保存为草稿并开始新记录" else "已开始新的空白记录",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    showDraftBox = false
                }
            }
        )
    }

    pendingResumeDraft?.let { draft ->
        AlertDialog(
            onDismissRequest = { viewModel.startNewDraftAfterPrompt() },
            title = { Text("继续上次草稿？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = draftPreviewText(draft),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatDraftTime(draft.updatedAt)} · 附件 ${draft.state.attachments.size}" +
                            (draft.state.music?.let { " · 背景音乐：${it.title}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "上次未完成的内容已自动保存，可以继续编辑，或新建一条空白记录（旧草稿会保留在草稿箱）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.resumePendingDraft() }) {
                    Text("继续编辑")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.startNewDraftAfterPrompt() }) {
                    Text("新建记录")
                }
            }
        )
    }

    if (showAddTagSheet) {
        AddTagBottomSheet(
            existingTags = tags,
            onDismiss = { showAddTagSheet = false },
            onTagAdded = { viewModel.addTag(it) },
            recentTags = viewModel.recentTags.toList(),
            pinnedTags = pinnedTags.toList()
        )
    }

    if (showLocationSheet) {
        LocationSourceSheet(
            currentLocationText = spacetimeAnchor?.let { anchor ->
                anchor.locationName?.takeIf { it.isNotBlank() }
                    ?: anchor.coordinate?.let { formatCoordinates(it.first, it.second) }
            },
            onDismiss = { showLocationSheet = false },
            onUseCurrentLocation = {
                showLocationSheet = false
                requestCurrentLocationFromSheet()
            },
            onPickOnMap = {
                showLocationSheet = false
                showMapPicker = true
            },
            onInputManually = {
                showLocationSheet = false
                showManualLocationDialog = true
            },
            onClearLocation = if (!anchorName.isNullOrBlank() || anchorCoordinate != null) {
                {
                    showLocationSheet = false
                    viewModel.setManualLocation(null)
                    Toast.makeText(context, "已清除地点", Toast.LENGTH_SHORT).show()
                }
            } else {
                null
            }
        )
    }

    if (showManualLocationDialog) {
        ManualLocationDialog(
            initialName = spacetimeAnchor?.locationName.orEmpty(),
            onDismiss = { showManualLocationDialog = false },
            onConfirm = { name ->
                showManualLocationDialog = false
                viewModel.setManualLocation(name)
                Toast.makeText(context, "已设置地点：$name", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showLocationPrivacyDialog) {
        LocationPrivacyDialog(
            onDismiss = { showLocationPrivacyDialog = false },
            onAccept = {
                showLocationPrivacyDialog = false
                if (PrivacyConsentManager.accept(context)) {
                    if (context.hasAnyLocationPermission()) {
                        locateCurrentLocation()
                    } else {
                        locationPermissionLauncher.launch(LOCATION_PERMISSIONS)
                    }
                } else {
                    Toast.makeText(context, "启用失败，请稍后重试", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showMapPicker) {
        MapPickerDialog(
            initialLatitude = spacetimeAnchor?.coordinate?.first,
            initialLongitude = spacetimeAnchor?.coordinate?.second,
            initialName = spacetimeAnchor?.locationName,
            onDismiss = { showMapPicker = false },
            onPicked = { picked ->
                showMapPicker = false
                viewModel.applyPickedLocation(picked.name, picked.latitude, picked.longitude)
                Toast.makeText(context, "已选择地点：${picked.name}", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showEmojiPicker) {
        EmojiPickerBottomSheet(
            onDismiss = { showEmojiPicker = false },
            onEmojiSelected = { emoji -> insertAtCursor(emoji) }
        )
    }

    if (showPeoplePicker) {
        PeoplePickerDialog(
            availablePeople = availablePeople,
            selectedPeople = selectedPeople,
            onPersonSelected = { person -> viewModel.addPerson(person) },
            onCreatePerson = { name, onResult ->
                viewModel.createPersonAndSelect(name, onResult)
            },
            onDismiss = { showPeoplePicker = false }
        )
    }

    if (showRecordingDialog) {
        AudioRecordingDialog(
            elapsedMs = audioElapsedMs,
            maxDurationMs = RecordViewModel.MAX_AUDIO_DURATION_MS,
            onStop = {
                viewModel.stopAudioRecording { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
                showRecordingDialog = false
            },
            onCancel = {
                viewModel.cancelAudioRecording()
                showRecordingDialog = false
            }
        )
    }

    if (showMusicPicker) {
        val musicHourOfDay = remember(spacetimeAnchor?.timestamp) {
            val timestamp = spacetimeAnchor?.timestamp?.time ?: System.currentTimeMillis()
            java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
                .get(java.util.Calendar.HOUR_OF_DAY)
        }
        MusicPickerSheet(
            selectedMusic = selectedMusic,
            draftText = draftText,
            tags = tags.toList(),
            moodPreset = selectedMood,
            moodScore = moodScore,
            weatherCode = spacetimeAnchor?.weatherIcon,
            hourOfDay = musicHourOfDay,
            onSelectMusic = { music ->
                viewModel.setMusic(music)
                Toast.makeText(context, "已设为背景音乐：${music.title}", Toast.LENGTH_SHORT).show()
            },
            onRemoveMusic = {
                viewModel.removeMusic()
                Toast.makeText(context, "已移除背景音乐", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showMusicPicker = false }
        )
    }
}

@Composable
private fun SpeechDictationBar(
    phase: SpeechPhase,
    elapsedMs: Long,
    partialText: String,
    onCancel: () -> Unit,
    onFinish: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onCancel,
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Text("取消", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (phase == SpeechPhase.PREPARING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = when (phase) {
                        SpeechPhase.PREPARING -> "正在准备离线语音模型…"
                        SpeechPhase.LISTENING -> "正在听写 ${formatSpeechDuration(elapsedMs)}"
                        else -> ""
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (phase == SpeechPhase.PREPARING) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = partialText.ifBlank {
                    if (phase == SpeechPhase.PREPARING) "首次使用需要几秒准备模型" else "请开始说话，内容会实时显示"
                },
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = if (partialText.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Button(
            onClick = onFinish,
            enabled = phase == SpeechPhase.LISTENING,
            modifier = Modifier.heightIn(min = 44.dp),
            shape = RoundedCornerShape(AppRadius.chip),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
        ) {
            Text(
                text = if (phase == SpeechPhase.PREPARING) "准备中" else "完成",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun PeoplePickerDialog(
    availablePeople: List<PersonEntity>,
    selectedPeople: List<PersonEntity>,
    onPersonSelected: (PersonEntity) -> Unit,
    onCreatePerson: (String, (PersonEntity?) -> Unit) -> Unit = { _, onResult -> onResult(null) },
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val keyword = searchQuery.trim()
    val filteredPeople = remember(availablePeople, keyword) {
        if (keyword.isBlank()) availablePeople
        else availablePeople.filter { it.name.contains(keyword, ignoreCase = true) }
    }
    val exactMatch = remember(availablePeople, keyword) {
        keyword.isNotBlank() && availablePeople.any { it.name.trim().equals(keyword, ignoreCase = true) }
    }
    val canCreate = keyword.isNotBlank() && !exactMatch && !isCreating

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        title = { Text("选择人物") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        createError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索人物，或输入姓名新建") },
                    singleLine = true,
                    enabled = !isCreating,
                    shape = RoundedCornerShape(12.dp)
                )

                if (canCreate) {
                    Surface(
                        onClick = {
                            if (isCreating) return@Surface
                            isCreating = true
                            createError = null
                            onCreatePerson(keyword) { created ->
                                isCreating = false
                                if (created != null) {
                                    onPersonSelected(created)
                                    Toast.makeText(
                                        context,
                                        "已新建并选中「${created.name}」",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onDismiss()
                                } else {
                                    createError = "创建失败，请重试"
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(AppSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(AppSpacing.sm))
                            Text(
                                text = "新建人物「$keyword」并选中",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (isCreating) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(AppSpacing.sm))
                        Text(
                            text = "正在新建人物…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                createError?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (availablePeople.isEmpty()) {
                    if (keyword.isBlank()) {
                        Text(
                            text = "还没有人物，输入姓名即可新建。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (filteredPeople.isEmpty()) {
                    if (!canCreate && keyword.isNotBlank()) {
                        Text(
                            text = "没有找到匹配的人物，可直接新建。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        filteredPeople.forEach { person ->
                            val isSelected = selectedPeople.any { it.id == person.id }
                            Surface(
                                onClick = { if (!isCreating) onPersonSelected(person) },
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
                                        imagePath = person.avatarPath,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.width(AppSpacing.md))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = person.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        person.relationship?.takeIf { it.isNotBlank() }?.let { relation ->
                                            Text(
                                                text = relation,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isCreating) {
                Text("完成")
            }
        }
    )
}

/** 按码点限制输入长度，并把超出范围的选区收回到文本末尾。 */
private fun limitTextFieldValue(value: TextFieldValue): TextFieldValue {
    val text = value.text
    if (text.codePointCount(0, text.length) <= RecordViewModel.MAX_TEXT_LENGTH) return value
    val end = text.offsetByCodePoints(0, RecordViewModel.MAX_TEXT_LENGTH)
    val limitedText = text.substring(0, end)
    return value.copy(
        text = limitedText,
        selection = TextRange(
            value.selection.start.coerceAtMost(end),
            value.selection.end.coerceAtMost(end)
        ),
        composition = null
    )
}

/**
 * ViewModel 侧文本变化（清空/外部追加/恢复草稿）时，计算新旧文本的公共前后缀，
 * 把光标放到实际变更内容之后，避免每次外部更新都跳回开头或末尾。
 */
private fun syncTextFieldValue(current: TextFieldValue, newText: String): TextFieldValue {
    if (newText == current.text) return current
    if (newText.isEmpty()) return TextFieldValue("")
    val old = current.text
    val minLength = minOf(old.length, newText.length)
    var prefix = 0
    while (prefix < minLength && old[prefix] == newText[prefix]) prefix++
    var suffix = 0
    while (
        suffix < old.length - prefix &&
        suffix < newText.length - prefix &&
        old[old.length - 1 - suffix] == newText[newText.length - 1 - suffix]
    ) {
        suffix++
    }
    val cursor = (newText.length - suffix).coerceIn(prefix, newText.length)
    return current.copy(text = newText, selection = TextRange(cursor), composition = null)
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
