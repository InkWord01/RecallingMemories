package com.recallingmemories.ui.record

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.SpacetimeAnchor
import com.recallingmemories.domain.usecase.SaveMemoryUseCase
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.AudioRecorder
import com.recallingmemories.service.DraftService
import com.recallingmemories.service.LocationService
import com.recallingmemories.service.SpeechService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

@HiltViewModel
class RecordViewModel @Inject constructor(
    private val personRepository: PersonRepository,
    private val memoryRepository: MemoryRepository,
    private val locationService: LocationService,
    private val saveMemoryUseCase: SaveMemoryUseCase,
    private val draftService: DraftService,
    private val speechService: SpeechService,
    private val audioRecorder: AudioRecorder
) : ViewModel() {

    val draftText = mutableStateOf("")
    val spacetimeAnchor = mutableStateOf<SpacetimeAnchor?>(null)
    val selectedPeople = mutableStateListOf<PersonEntity>()
    val selectedMood = mutableStateOf<String?>(null)
    val moodScore = mutableFloatStateOf(50f)
    val attachments = mutableStateListOf<AttachmentEntity>()
    val availablePeople = mutableStateListOf<PersonEntity>()
    /** 历史记忆中出现过的标签（按最近使用排序），用于添加标签时一键补全。 */
    val recentTags = mutableStateListOf<String>()
    val tags = mutableStateListOf<String>()
    val isSaving = mutableStateOf(false)
    val isLocationLoading = mutableStateOf(false)

    /** 音频附件录制状态与已录制时长。 */
    val isAudioRecording = mutableStateOf(false)
    val audioElapsedMs = mutableStateOf(0L)
    private var audioTimerJob: Job? = null

    // 语音聆听状态来自 SpeechService（StateFlow），UI 用 collectAsState 读取。
    val isRecording: StateFlow<Boolean> get() = speechService.isRecording
    val speechTranscript: StateFlow<String> get() = speechService.transcript

    /** 用户是否主动修改过时间；自动捕获的当前时间不视为有效草稿内容。 */
    private var anchorEdited = false

    /** 草稿落盘防抖任务，避免每次输入都同步写 SharedPreferences。 */
    private var draftSaveJob: Job? = null

    val moodOptions = listOf("💡顿悟", "🔥激动", "😌平静", "🌙怅然", "🌿温柔")

    /** 预设心情与指数映射：点选预设一次同时更新标签与滑杆，避免两套状态割裂。 */
    private val moodPresetScores = mapOf(
        "💡顿悟" to 85f,
        "🔥激动" to 92f,
        "😌平静" to 50f,
        "🌙怅然" to 28f,
        "🌿温柔" to 72f
    )

    companion object {
        /** 记录文本上限（与 RecordScreen 计数器 500 一致）。 */
        const val MAX_TEXT_LENGTH = 500
        const val MAX_AUDIO_DURATION_MS = 5 * 60 * 1000L
        private const val DRAFT_DEBOUNCE_MS = 300L

        /** 按 Unicode 码点截断，避免把 emoji 的代理对从中间截断导致乱码或光标异常。 */
        fun limitText(text: String): String {
            if (text.codePointCount(0, text.length) <= MAX_TEXT_LENGTH) return text
            return text.substring(0, text.offsetByCodePoints(0, MAX_TEXT_LENGTH))
        }
    }

    init {
        // 先恢复草稿（含文本/附件/标签/人物id/心情/锚点），人物id 需等人员列表加载后解析。
        restoreDraft()
        loadPeople()
        loadRecentTags()
        // 仅当草稿未带时空锚点时，才在首次创建 VM 时捕获一次当前时间/位置。
        if (spacetimeAnchor.value == null) {
            captureSpacetimeAnchor()
        }
    }

    private fun restoreDraft() {
        val state = draftService.load()
        draftText.value = state.text

        // 附件：仅保留文件仍存在的，避免恢复出指向已删除文件的脏引用。
        attachments.clear()
        attachments.addAll(
            state.attachments.filter { attachment ->
                runCatching {
                    val path = attachment.path
                    val file = if (File(path).isAbsolute) File(path) else File(AttachmentStore.getRootDir(), path)
                    file.exists()
                }.getOrDefault(false)
            }
        )

        tags.clear()
        tags.addAll(state.tags)

        selectedMood.value = state.mood
        moodScore.floatValue = state.moodScore
        anchorEdited = state.anchorEdited

        spacetimeAnchor.value = state.anchorTimestamp?.let { ts ->
            SpacetimeAnchor(
                timestamp = Date(ts),
                locationName = state.anchorLocationName,
                coordinate = state.anchorLatitude?.let { lat -> state.anchorLongitude?.let { lng -> Pair(lat, lng) } }
            )
        }

        // 人物需要按 id 从仓库查回完整实体，延迟到人员列表加载完成后解析。
        pendingPersonIds = state.personIds
    }

    /** 恢复草稿时记录的待解析人物id，在人员列表就绪后匹配。 */
    private var pendingPersonIds: List<String> = emptyList()

    private fun loadPeople() {
        viewModelScope.launch {
            personRepository.getAll().collect { people ->
                availablePeople.clear()
                availablePeople.addAll(people)

                // 用当前可用人员解析草稿中记录的人物id（仅匹配仍存在的人物）。
                if (pendingPersonIds.isNotEmpty()) {
                    val resolved = people.filter { it.id in pendingPersonIds }
                    selectedPeople.clear()
                    selectedPeople.addAll(resolved)
                    pendingPersonIds = emptyList()
                }
            }
        }
    }

    private fun loadRecentTags() {
        viewModelScope.launch {
            memoryRepository.getAll().collect { memories ->
                val tags = withContext(Dispatchers.Default) {
                    memories.asSequence()
                        .flatMap { MemoryMapper.toDomain(it).tags.asSequence() }
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(16)
                        .toList()
                }
                recentTags.clear()
                recentTags.addAll(tags)
            }
        }
    }

    /** 相机拍照完成后把缓存文件复制到附件目录并加入草稿；无论成功与否都清理缓存临时文件。 */
    fun addCapturedPhoto(file: File, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            val attachment = withContext(Dispatchers.IO) {
                val result = AttachmentStore.saveFromFile(file)
                runCatching { if (file.exists()) file.delete() }
                result
            }
            if (attachment != null) {
                attachments.add(attachment)
                persistDraft()
            } else {
                onError("照片保存失败，请重试")
            }
        }
    }

    fun addPerson(person: PersonEntity) {
        if (selectedPeople.none { it.id == person.id }) {
            selectedPeople.add(person)
            persistDraft()
        }
    }

    /**
     * 人物详情页「记录与 TA 的此刻」进入时按 id 预选人物。
     * 优先使用已加载列表，列表尚未就绪时回退查询仓库。
     */
    fun addPersonById(personId: String, onResult: (Boolean) -> Unit = {}) {
        if (personId.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val person = availablePeople.firstOrNull { it.id == personId }
                ?: personRepository.getById(personId)
            if (person != null) {
                addPerson(person)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    /**
     * 记录页人物选择器内直接新建人物并选中。
     * 若已存在同名人物则直接复用，避免重复建档；插入成功立即选中并持久化草稿。
     */
    fun createPersonAndSelect(name: String, onResult: (PersonEntity?) -> Unit = {}) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            val existing = availablePeople.firstOrNull { it.name.trim() == trimmed }
            if (existing != null) {
                addPerson(existing)
                onResult(existing)
                return@launch
            }
            val entity = PersonEntity(name = trimmed)
            val ok = runCatching { personRepository.insert(entity) }.isSuccess
            if (!ok) {
                onResult(null)
                return@launch
            }
            // 数据库 Flow 可能稍后才刷新，这里先同步更新本地列表，保证弹窗和快捷选择立即看到新人物。
            if (availablePeople.none { it.id == entity.id }) {
                availablePeople.add(entity)
            }
            addPerson(entity)
            onResult(entity)
        }
    }

    fun addAttachmentFromUri(
        uri: Uri,
        context: Context,
        onError: (String) -> Unit = {}
    ) {
        addAttachmentsFromUris(listOf(uri), context, onError)
    }

    /** 一次处理多张选中图片：按顺序落盘，全部完成后统一刷新列表，减少多次选图与重复点击。 */
    fun addAttachmentsFromUris(
        uris: List<Uri>,
        context: Context,
        onError: (String) -> Unit = {}
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = mutableListOf<AttachmentEntity>()
            var failedCount = 0
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    val attachment = runCatching { AttachmentStore.saveFromUri(context, uri) }.getOrNull()
                    if (attachment != null) added.add(attachment) else failedCount++
                }
            }
            if (added.isNotEmpty()) {
                attachments.addAll(added)
                persistDraft()
            }
            if (failedCount > 0) {
                onError("有 $failedCount 个附件添加失败，请检查文件是否可读取或体积是否过大")
            }
        }
    }

    fun removeAttachment(attachment: AttachmentEntity) {
        if (attachments.remove(attachment)) {
            // 未保存草稿的附件文件同步清理，避免移除后残留孤立文件。
            viewModelScope.launch {
                withContext(Dispatchers.IO) { AttachmentStore.deleteFile(attachment.path) }
            }
            persistDraft()
        }
    }

    fun addTag(tag: String) {
        if (tag.isNotBlank() && !tags.contains(tag)) {
            tags.add(tag)
            persistDraft()
        }
    }

    fun removeTag(tag: String) {
        tags.remove(tag)
        persistDraft()
    }

    fun updateDraft(text: String) {
        // 500 字上限生效：超出截断（UI 计数器在 >450 时变红，但原实现并未真正限制）。
        draftText.value = limitText(text)
        persistDraft()
    }

    /** 显式保存草稿（「存草稿」按钮）：立即落盘，不等防抖。 */
    fun saveDraft() {
        persistDraft(immediate = true)
    }

    /**
     * 启动应用内语音识别（SpeechRecognizer，不依赖外部语音 App，国产机更可用）。
     * @return true 表示已开始聆听；false 表示设备无可用识别服务。
     */
    fun startListening(): Boolean = speechService.start()

    /** 开始录制语音附件；返回 false 表示麦克风被占用或初始化失败。 */
    fun startAudioRecording(): Boolean {
        if (isAudioRecording.value) return true
        val started = audioRecorder.start()
        if (!started) return false
        isAudioRecording.value = true
        audioElapsedMs.value = 0L
        audioTimerJob?.cancel()
        audioTimerJob = viewModelScope.launch {
            while (isAudioRecording.value) {
                audioElapsedMs.value = audioRecorder.elapsedMs
                delay(200)
            }
        }
        return true
    }

    /** 停止录音并保存为附件；时间过短或编码失败时通过 onError 提示。 */
    fun stopAudioRecording(onError: (String) -> Unit = {}) {
        if (!isAudioRecording.value) return
        audioTimerJob?.cancel()
        audioTimerJob = null
        isAudioRecording.value = false
        val recorded = audioRecorder.stop()
        audioElapsedMs.value = 0L
        if (recorded == null) {
            onError("录音时间太短或录制失败，请重试")
            return
        }
        attachments.add(
            AttachmentEntity(
                id = UUID.randomUUID().toString(),
                kindRaw = "audio",
                path = recorded.filename,
                duration = recorded.durationMs / 1000.0,
                createdAt = System.currentTimeMillis()
            )
        )
        persistDraft()
    }

    /** 取消录音并删除临时音频文件。 */
    fun cancelAudioRecording() {
        audioTimerJob?.cancel()
        audioTimerJob = null
        if (isAudioRecording.value || audioRecorder.isRecording) {
            audioRecorder.cancel()
        }
        isAudioRecording.value = false
        audioElapsedMs.value = 0L
    }

    /** 停止聆听并释放识别器。 */
    fun stopListening() {
        speechService.stop()
    }

    /** 把当前识别结果追加到草稿文本并清空 transcript。 */
    fun appendTranscriptToDraft() {
        val text = speechService.transcript.value
        if (text.isNotBlank()) appendToDraft(text)
        speechService.clearTranscript()
    }

    override fun onCleared() {
        super.onCleared()
        // 避免 SpeechRecognizer/MediaRecorder 泄漏：VM 销毁时停止语音识别与录音。
        speechService.stop()
        audioTimerJob?.cancel()
        if (audioRecorder.isRecording) audioRecorder.cancel()
        isAudioRecording.value = false
        // 页面销毁时兜底刷新尚未落盘的草稿，避免防抖窗口内丢失输入。
        draftSaveJob?.cancel()
        runCatching {
            val state = buildDraftState()
            if (state.isEmpty) draftService.clear() else draftService.save(state)
        }
    }

    /** 在当前文本末尾追加内容（表情/语音转写/markdown 标记等）。 */
    fun appendToText(insert: String) {
        draftText.value = limitText(draftText.value + insert)
        persistDraft()
    }

    fun clearDraft() {
        val oldAttachments = attachments.toList()
        draftSaveJob?.cancel()
        draftText.value = ""
        attachments.clear()
        tags.clear()
        selectedMood.value = null
        moodScore.floatValue = 50f
        selectedPeople.clear()
        pendingPersonIds = emptyList()
        spacetimeAnchor.value = null
        anchorEdited = false
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                oldAttachments.forEach { AttachmentStore.deleteFile(it.path) }
                draftService.clear()
            }
            captureSpacetimeAnchor()
        }
    }

    fun updateTimestamp(timestamp: Long) {
        anchorEdited = true
        val currentAnchor = spacetimeAnchor.value
        spacetimeAnchor.value = currentAnchor?.copy(timestamp = Date(timestamp))
            ?: SpacetimeAnchor(timestamp = Date(timestamp))
        persistDraft()
    }

    fun appendToDraft(text: String) {
        val combined = if (draftText.value.isEmpty()) text else "${draftText.value} $text"
        draftText.value = limitText(combined)
        persistDraft()
    }

    /** 清空语音识别结果（UI 已在光标处插入转写文本后调用）。 */
    fun clearSpeechTranscript() {
        speechService.clearTranscript()
    }

    /**
     * 捕获当前时间/位置作为时空锚点。
     * @param onResult 定位完成后回调，返回最终地点展示文案（获取失败/无权限为 null），
     *                 供 UI 给出"位置：xxx"或"未获取到位置"的反馈。
     */
    fun captureSpacetimeAnchor(onResult: ((String?) -> Unit)? = null) {
        if (isLocationLoading.value) {
            onResult?.invoke(spacetimeAnchor.value?.locationName)
            return
        }
        isLocationLoading.value = true
        viewModelScope.launch {
            val existingAnchor = spacetimeAnchor.value
            // 用户手动改过时间时，重新定位只更新地点，不覆盖用户选好的时间。
            val keepEditedTime = anchorEdited && existingAnchor != null
            val anchor = if (keepEditedTime) {
                existingAnchor!!
            } else {
                SpacetimeAnchor(timestamp = Date()).also {
                    anchorEdited = false
                    spacetimeAnchor.value = it
                }
            }

            var resolvedName: String? = null
            try {
                val location = locationService.requestCurrentLocation()
                location?.let {
                    val displayName = it.name?.takeIf { name -> name.isNotBlank() }
                        ?: String.format(Locale.CHINA, "%.5f, %.5f", it.latitude, it.longitude)
                    resolvedName = displayName
                    spacetimeAnchor.value = anchor.copy(
                        coordinate = Pair(it.latitude, it.longitude),
                        locationName = it.name?.takeIf { name -> name.isNotBlank() }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 定位失败不影响已有时间与地点。
            } finally {
                isLocationLoading.value = false
            }
            persistDraft()
            onResult?.invoke(resolvedName)
        }
    }

    fun toggleMood(mood: String) {
        if (selectedMood.value == mood) {
            // 再点一次取消预设，保留当前指数由滑杆继续细调。
            selectedMood.value = null
        } else {
            selectedMood.value = mood
            moodPresetScores[mood]?.let { moodScore.floatValue = it }
        }
        persistDraft()
    }

    fun updateMoodScore(score: Float) {
        val rounded = score.coerceIn(0f, 100f).roundToInt().toFloat()
        moodScore.floatValue = rounded
        // 滑杆靠近某个预设区间时自动高亮对应预设，保证两套控件状态一致。
        selectedMood.value = moodPresetScores.entries
            .minByOrNull { abs(it.value - rounded) }
            ?.takeIf { abs(it.value - rounded) <= 6f }
            ?.key
        persistDraft()
    }

    fun removePerson(person: PersonEntity) {
        selectedPeople.remove(person)
        persistDraft()
    }

    private fun buildDraftState(): DraftService.DraftState {
        val anchor = spacetimeAnchor.value
        return DraftService.DraftState(
            text = draftText.value,
            attachments = attachments.toList(),
            tags = tags.toList(),
            personIds = selectedPeople.map { it.id },
            mood = selectedMood.value,
            moodScore = moodScore.floatValue,
            anchorTimestamp = anchor?.timestamp?.time,
            anchorLocationName = anchor?.locationName,
            anchorLatitude = anchor?.coordinate?.first,
            anchorLongitude = anchor?.coordinate?.second,
            anchorEdited = anchorEdited
        )
    }

    /** 把当前草稿状态序列化落盘；默认 300ms 防抖并在 IO 线程写入。 */
    private fun persistDraft(immediate: Boolean = false) {
        val state = buildDraftState()
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            if (!immediate) delay(DRAFT_DEBOUNCE_MS)
            withContext(Dispatchers.IO) {
                if (state.isEmpty) draftService.clear() else draftService.save(state)
            }
        }
    }

    fun save(
        onSaved: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (draftText.value.isBlank() && attachments.isEmpty()) {
            onError("请先写下内容或添加附件")
            return
        }
        // 防止连点「保存/分享」并发插入多条（每次新 UUID）。
        if (isSaving.value) return
        isSaving.value = true

        // 点击保存时做快照，避免保存过程中继续编辑导致内容错乱。
        val textSnapshot = draftText.value
        val attachmentsSnapshot = attachments.toList()
        val tagsSnapshot = tags.toList()
        val personIdsSnapshot = selectedPeople.map { it.id }
        val moodSnapshot = selectedMood.value
        val scoreSnapshot = moodScore.floatValue
        val anchorSnapshot = spacetimeAnchor.value

        viewModelScope.launch {
            try {
                val derivedMoodTag = moodSnapshot ?: when {
                    scoreSnapshot < 20 -> "低落"
                    scoreSnapshot < 40 -> "忧郁"
                    scoreSnapshot < 60 -> "平静"
                    scoreSnapshot < 80 -> "舒畅"
                    else -> "愉悦"
                }

                val memoryId = UUID.randomUUID()
                val memory = Memory(
                    id = memoryId,
                    text = textSnapshot,
                    createdAt = Date(anchorSnapshot?.timestamp?.time ?: System.currentTimeMillis()),
                    locationName = anchorSnapshot?.locationName,
                    latitude = anchorSnapshot?.coordinate?.first,
                    longitude = anchorSnapshot?.coordinate?.second,
                    weatherIcon = anchorSnapshot?.weatherIcon,
                    moodTag = derivedMoodTag,
                    tags = tagsSnapshot
                )

                // 统一走 SaveMemoryUseCase，在单次事务内写入记忆/附件/人物关联。
                val result = saveMemoryUseCase(
                    memory = memory,
                    attachmentEntities = attachmentsSnapshot,
                    personIds = personIdsSnapshot
                )

                if (result.isSuccess) {
                    draftSaveJob?.cancel()
                    draftText.value = ""
                    selectedPeople.clear()
                    selectedMood.value = null
                    moodScore.floatValue = 50f
                    attachments.clear()
                    tags.clear()
                    anchorEdited = false
                    withContext(Dispatchers.IO) { draftService.clear() }
                    captureSpacetimeAnchor()
                    onSaved(memoryId.toString())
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
                isSaving.value = false
            }
        }
    }
}