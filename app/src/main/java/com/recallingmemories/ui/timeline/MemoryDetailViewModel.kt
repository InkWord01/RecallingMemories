package com.recallingmemories.ui.timeline

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.repository.AttachmentRepository
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.usecase.MemoryEditPolicy
import com.recallingmemories.domain.usecase.SaveMemoryUseCase
import com.recallingmemories.domain.usecase.VideoAttachmentPolicy
import com.recallingmemories.domain.usecase.VideoValidationError
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.AudioRecorder
import com.recallingmemories.service.VideoSupport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class MemoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val memoryRepository: MemoryRepository,
    private val personRepository: PersonRepository,
    private val attachmentRepository: AttachmentRepository,
    private val saveMemoryUseCase: SaveMemoryUseCase,
    private val audioRecorder: AudioRecorder
) : ViewModel() {

    companion object {
        const val MAX_AUDIO_DURATION_MS = 5 * 60 * 1000L
    }

    private val _memory = MutableStateFlow<Memory?>(null)
    val memory: StateFlow<Memory?> = _memory.asStateFlow()

    /** 编辑时可选的全部人物。 */
    private val _allPeople = MutableStateFlow<List<Person>>(emptyList())
    val allPeople: StateFlow<List<Person>> = _allPeople.asStateFlow()

    /** 编辑期间新选的照片：先复制到应用附件目录，保存时才写库；取消编辑或移除时立即清理文件。 */
    val pendingAttachments = mutableStateListOf<AttachmentEntity>()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isAudioRecording = MutableStateFlow(false)
    val isAudioRecording: StateFlow<Boolean> = _isAudioRecording.asStateFlow()

    private val _audioElapsedMs = MutableStateFlow(0L)
    val audioElapsedMs: StateFlow<Long> = _audioElapsedMs.asStateFlow()

    private var audioTimerJob: Job? = null
    private var ownsRecording = false

    /** 编辑/删除操作完成后的结果事件，供 UI 一次性消费（如删除后返回）。 */
    private val _actionResult = MutableStateFlow<DetailAction?>(null)
    val actionResult: StateFlow<DetailAction?> = _actionResult.asStateFlow()

    init {
        viewModelScope.launch {
            personRepository.getAll().collect { entities ->
                _allPeople.value = entities.map { MemoryMapper.toDomain(it) }
            }
        }
    }

    fun loadMemory(memoryId: String) {
        viewModelScope.launch {
            val entity = memoryRepository.getByIdWithRelations(memoryId)
            entity?.let {
                _memory.value = MemoryMapper.toDomain(it)
            }
        }
    }

    /** 切换收藏：只更新 isFavorite 并刷新内存中的详情状态，失败时保持原值。 */
    fun toggleFavorite() {
        val current = _memory.value ?: return
        val target = !current.isFavorite
        viewModelScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    memoryRepository.setFavorite(current.id.toString(), target)
                }
            }.isSuccess
            if (ok) {
                _memory.value = _memory.value?.takeIf { it.id == current.id }?.copy(isFavorite = target)
            }
        }
    }

    /** 选择新照片/视频：IO 线程复制落盘并校验视频 60 秒/100MB 限制，完成后统一刷新。 */
    fun addPendingAttachments(
        uris: List<Uri>,
        context: Context,
        onError: (String) -> Unit = {}
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = mutableListOf<AttachmentEntity>()
            var failedCount = 0
            var tooLongCount = 0
            var tooLargeCount = 0
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    val isVideo = context.contentResolver.getType(uri)
                        ?.startsWith("video/") == true
                    val maxBytes = if (isVideo) {
                        VideoAttachmentPolicy.MAX_SIZE_BYTES
                    } else {
                        AttachmentStore.MAX_ATTACHMENT_BYTES
                    }
                    val attachment = runCatching {
                        AttachmentStore.saveFromUri(context, uri, maxBytes = maxBytes)
                    }.getOrNull()
                    if (attachment == null) {
                        failedCount++
                        return@forEach
                    }
                    if (attachment.kindRaw == "video") {
                        val file = AttachmentStore.resolveFile(attachment.path)
                        val durationMs = VideoSupport.readDurationMs(file)
                        when (VideoAttachmentPolicy.validate(durationMs, file.length())) {
                            null -> added.add(
                                attachment.copy(duration = durationMs.takeIf { it > 0 }?.div(1000.0))
                            )
                            VideoValidationError.TOO_LONG -> {
                                AttachmentStore.deleteFile(attachment.path)
                                tooLongCount++
                            }
                            VideoValidationError.TOO_LARGE -> {
                                AttachmentStore.deleteFile(attachment.path)
                                tooLargeCount++
                            }
                            VideoValidationError.EMPTY -> {
                                AttachmentStore.deleteFile(attachment.path)
                                failedCount++
                            }
                        }
                    } else {
                        added.add(attachment)
                    }
                }
            }
            pendingAttachments.addAll(added)
            val problems = buildList {
                if (tooLongCount > 0) add("$tooLongCount 段视频超过 60 秒未添加")
                if (tooLargeCount > 0) add("$tooLargeCount 段视频超过 100MB 未添加")
                if (failedCount > 0) add("$failedCount 个附件添加失败，请检查文件是否可读取或体积是否过大")
            }
            if (problems.isNotEmpty()) {
                onError(problems.joinToString("，"))
            }
        }
    }

    /** 编辑态开始录制语音附件；麦克风不可用时返回 false。 */
    fun startAudioRecording(): Boolean {
        if (_isAudioRecording.value) return true
        val started = audioRecorder.start()
        if (!started) return false
        ownsRecording = true
        _isAudioRecording.value = true
        _audioElapsedMs.value = 0L
        audioTimerJob?.cancel()
        audioTimerJob = viewModelScope.launch {
            while (_isAudioRecording.value) {
                _audioElapsedMs.value = audioRecorder.elapsedMs
                delay(200)
            }
        }
        return true
    }

    /** 停止编辑态录音并加入待保存附件；时间过短或编码失败时提示且不新增附件。 */
    fun stopAudioRecording(onError: (String) -> Unit = {}) {
        if (!_isAudioRecording.value) return
        audioTimerJob?.cancel()
        audioTimerJob = null
        _isAudioRecording.value = false
        _audioElapsedMs.value = 0L
        ownsRecording = false
        val recorded = audioRecorder.stop()
        if (recorded == null) {
            onError("录音时间太短或录制失败，请重试")
            return
        }
        pendingAttachments.add(
            AttachmentEntity(
                id = UUID.randomUUID().toString(),
                kindRaw = "audio",
                path = recorded.filename,
                duration = recorded.durationMs / 1000.0,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    /** 取消编辑态录音并删除半成品音频文件。 */
    fun cancelAudioRecording() {
        audioTimerJob?.cancel()
        audioTimerJob = null
        if (ownsRecording) {
            audioRecorder.cancel()
        }
        ownsRecording = false
        _isAudioRecording.value = false
        _audioElapsedMs.value = 0L
    }

    /** 移除本次编辑刚添加的照片立即删除文件，避免取消编辑时残留孤立文件。 */
    fun removePendingAttachment(attachment: AttachmentEntity) {
        val pathToDelete = MemoryEditPolicy.pathToDeleteOnRemove(
            currentPaths = pendingAttachments.map { it.path },
            removePath = attachment.path
        )
        if (pendingAttachments.remove(attachment) && pathToDelete != null) {
            viewModelScope.launch(Dispatchers.IO) {
                AttachmentStore.deleteFile(pathToDelete)
            }
        }
    }

    /** 放弃编辑态新增的照片（取消编辑或页面销毁时调用）。 */
    fun discardPendingAttachments() {
        if (pendingAttachments.isEmpty()) return
        val paths = MemoryEditPolicy.pathsToDeleteOnDiscard(pendingAttachments.map { it.path })
        pendingAttachments.clear()
        viewModelScope.launch(Dispatchers.IO) {
            paths.forEach { AttachmentStore.deleteFile(it) }
        }
    }

    /**
     * 保存完整编辑：文本/标签/心情/时间/地点 + 人物关联 + 新增照片一次性事务落库，
     * 成功后再清理被移除的旧附件文件并重新读取最新记忆。
     */
    fun saveEdits(
        updated: Memory,
        personIds: List<String>,
        removedAttachmentIds: List<String>,
        orderedExistingAttachmentIds: List<String> = emptyList(),
        onSaved: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        val pendingSnapshot = pendingAttachments.toList()
        val memoryId = updated.id.toString()
        viewModelScope.launch {
            try {
                val result = saveMemoryUseCase(
                    memory = updated,
                    attachmentEntities = pendingSnapshot,
                    personIds = personIds,
                    orderedExistingAttachmentIds = orderedExistingAttachmentIds
                )
                if (result.isSuccess) {
                    if (MemoryEditPolicy.shouldClearPendingAfterSave(true)) {
                        pendingAttachments.clear()
                    }
                    removedAttachmentIds.forEach { id ->
                        runCatching { attachmentRepository.deleteById(id) }
                    }
                    _memory.value = memoryRepository.getByIdWithRelations(memoryId)
                        ?.let { MemoryMapper.toDomain(it) }
                        ?: updated
                    _actionResult.value = DetailAction.Updated
                    onSaved()
                } else {
                    val reason = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    onError(if (reason != null) "保存失败：$reason" else "保存失败，请重试")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = e.message?.takeIf { it.isNotBlank() }
                onError(if (reason != null) "保存失败：$reason" else "保存失败，请重试")
            } finally {
                _isSaving.value = false
            }
        }
    }

    /** 删除当前记忆（同时清理附件文件，见 MemoryRepository.deleteById）。 */
    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            discardPendingAttachments()
            memoryRepository.deleteById(memoryId)
            _actionResult.value = DetailAction.Deleted
        }
    }

    fun consumeActionResult() {
        _actionResult.value = null
    }

    override fun onCleared() {
        audioTimerJob?.cancel()
        if (ownsRecording) {
            audioRecorder.cancel()
        }
        ownsRecording = false
        _isAudioRecording.value = false
        super.onCleared()
    }

    sealed class DetailAction {
        data object Updated : DetailAction()
        data object Deleted : DetailAction()
    }
}