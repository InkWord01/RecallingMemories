package com.recallingmemories.ui.record

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.SpacetimeAnchor
import com.recallingmemories.domain.usecase.SaveMemoryUseCase
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.DraftService
import com.recallingmemories.service.LocationService
import com.recallingmemories.service.SpeechService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Date
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class RecordViewModel @Inject constructor(
    private val personRepository: PersonRepository,
    private val locationService: LocationService,
    private val saveMemoryUseCase: SaveMemoryUseCase,
    private val draftService: DraftService,
    private val speechService: SpeechService
) : ViewModel() {

    val draftText = mutableStateOf("")
    val spacetimeAnchor = mutableStateOf<SpacetimeAnchor?>(null)
    val selectedPeople = mutableStateListOf<PersonEntity>()
    val selectedMood = mutableStateOf<String?>(null)
    val moodScore = mutableFloatStateOf(50f)
    val attachments = mutableStateListOf<AttachmentEntity>()
    val availablePeople = mutableStateListOf<PersonEntity>()
    val tags = mutableStateListOf<String>()

    // 语音聆听状态来自 SpeechService（StateFlow），UI 用 collectAsState 读取。
    val isRecording: StateFlow<Boolean> get() = speechService.isRecording
    val speechTranscript: StateFlow<String> get() = speechService.transcript

    /** 保存防抖：避免连点导致并发插入多条记忆。 */
    @Volatile
    private var isSaving = false

    val moodOptions = listOf("💡顿悟", "🔥激动", "😌平静", "🌙怅然", "🌿温柔")

    companion object {
        /** 记录文本上限（与 RecordScreen 计数器 500 一致）。 */
        const val MAX_TEXT_LENGTH = 500
    }

    init {
        // 先恢复草稿（含文本/附件/标签/人物id/心情/锚点），人物id 需等人员列表加载后解析。
        restoreDraft()
        loadPeople()
        // 仅当草稿未带时空锚点时，才在首次创建 VM 时捕获一次当前时间/位置。
        // 原来在 RecordScreen 的 LaunchedEffect(Unit) 里调用，每次切回记录 tab 都会重跑、
        // 覆盖用户手动改过的时间/位置。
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

    fun addPerson(person: PersonEntity) {
        if (selectedPeople.none { it.id == person.id }) {
            selectedPeople.add(person)
            persistDraft()
        }
    }

    fun addAttachmentFromUri(uri: android.net.Uri, context: android.content.Context) {
        viewModelScope.launch {
            try {
                val attachment = AttachmentStore.saveFromUri(context, uri)
                attachment?.let {
                    attachments.add(it)
                    persistDraft()
                }
            } catch (e: Exception) {
                // Handle error
            }
        }
    }

    fun removeAttachment(attachment: AttachmentEntity) {
        attachments.remove(attachment)
        persistDraft()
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
        draftText.value = if (text.length > MAX_TEXT_LENGTH) text.take(MAX_TEXT_LENGTH) else text
        persistDraft()
    }

    /** 显式保存草稿（「存草稿」按钮）。 */
    fun saveDraft() {
        persistDraft()
    }

    /**
     * 启动应用内语音识别（SpeechRecognizer，不依赖外部语音 App，国产机更可用）。
     * @return true 表示已开始聆听；false 表示设备无可用识别服务。
     */
    fun startListening(): Boolean = speechService.start()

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
        // 避免 SpeechRecognizer 泄漏：VM 销毁时停止聆听。
        speechService.stop()
    }

    /** 在当前文本末尾追加内容（表情/语音转写/markdown 标记等）。 */
    fun appendToText(insert: String) {
        val combined = draftText.value + insert
        draftText.value = if (combined.length > MAX_TEXT_LENGTH) combined.take(MAX_TEXT_LENGTH) else combined
        persistDraft()
    }

    fun clearDraft() {
        draftText.value = ""
        attachments.clear()
        tags.clear()
        selectedMood.value = null
        moodScore.floatValue = 50f
        spacetimeAnchor.value = null
        draftService.clear()
    }

    fun updateTimestamp(timestamp: Long) {
        val currentAnchor = spacetimeAnchor.value
        spacetimeAnchor.value = currentAnchor?.copy(timestamp = Date(timestamp))
            ?: SpacetimeAnchor(timestamp = Date(timestamp))
        persistDraft()
    }

    fun appendToDraft(text: String) {
        val combined = if (draftText.value.isEmpty()) text else "${draftText.value} $text"
        draftText.value = if (combined.length > MAX_TEXT_LENGTH) combined.take(MAX_TEXT_LENGTH) else combined
        persistDraft()
    }

    /**
     * 捕获当前时间/位置作为时空锚点。
     * @param onResult 定位完成后回调，返回最终 locationName（获取失败/无权限为 null），
     *                 供 UI 给出"位置：xxx"或"未获取到位置"的反馈（原实现点击位置卡片无任何反馈）。
     */
    fun captureSpacetimeAnchor(onResult: ((String?) -> Unit)? = null) {
        viewModelScope.launch {
            val anchor = SpacetimeAnchor(timestamp = Date())
            spacetimeAnchor.value = anchor

            var resolvedName: String? = null
            try {
                val location = locationService.requestCurrentLocation()
                location?.let {
                    val poi = locationService.reverseGeocode(it)
                    resolvedName = poi
                    spacetimeAnchor.value = anchor.copy(
                        coordinate = Pair(it.latitude, it.longitude),
                        locationName = poi
                    )
                }
            } catch (e: Exception) {
                // Silent fail - location is optional
            }
            persistDraft()
            onResult?.invoke(resolvedName)
        }
    }

    fun toggleMood(mood: String) {
        selectedMood.value = if (selectedMood.value == mood) null else mood
        persistDraft()
    }

    fun updateMoodScore(score: Float) {
        moodScore.floatValue = score
        persistDraft()
    }

    fun removePerson(person: PersonEntity) {
        selectedPeople.remove(person)
        persistDraft()
    }

    /** 把当前所有草稿状态序列化落盘。 */
    private fun persistDraft() {
        val anchor = spacetimeAnchor.value
        val state = DraftService.DraftState(
            text = draftText.value,
            attachments = attachments.toList(),
            tags = tags.toList(),
            personIds = selectedPeople.map { it.id },
            mood = selectedMood.value,
            moodScore = moodScore.floatValue,
            anchorTimestamp = anchor?.timestamp?.time,
            anchorLocationName = anchor?.locationName,
            anchorLatitude = anchor?.coordinate?.first,
            anchorLongitude = anchor?.coordinate?.second
        )
        if (state.isEmpty) {
            draftService.clear()
        } else {
            draftService.save(state)
        }
    }

    fun save(onSaved: (String) -> Unit = {}) {
        if (draftText.value.isBlank() && attachments.isEmpty()) return
        // 防止连点「保存/分享」并发插入多条（每次新 UUID）。
        if (isSaving) return
        isSaving = true

        viewModelScope.launch {
            val score = moodScore.floatValue
            val derivedMoodTag = selectedMood.value ?: when {
                score < 20 -> "低落"
                score < 40 -> "忧郁"
                score < 60 -> "平静"
                score < 80 -> "舒畅"
                else -> "愉悦"
            }

            val memoryId = UUID.randomUUID()
            val memory = Memory(
                id = memoryId,
                text = draftText.value,
                createdAt = Date(spacetimeAnchor.value?.timestamp?.time ?: System.currentTimeMillis()),
                locationName = spacetimeAnchor.value?.locationName,
                latitude = spacetimeAnchor.value?.coordinate?.first,
                longitude = spacetimeAnchor.value?.coordinate?.second,
                weatherIcon = spacetimeAnchor.value?.weatherIcon,
                moodTag = derivedMoodTag,
                tags = tags.toList()
            )

            // 统一走 SaveMemoryUseCase，在单次事务内写入记忆/附件/人物关联。
            val personIds = selectedPeople.map { it.id }
            val result = saveMemoryUseCase(
                memory = memory,
                attachmentEntities = attachments.toList(),
                personIds = personIds
            )

            if (result.isSuccess) {
                // Reset form
                draftText.value = ""
                draftService.clear()
                selectedPeople.clear()
                selectedMood.value = null
                moodScore.floatValue = 50f
                attachments.clear()
                tags.clear()
                captureSpacetimeAnchor()
                onSaved(memoryId.toString())
            }
            isSaving = false
        }
    }
}
