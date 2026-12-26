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
import com.recallingmemories.data.repository.AttachmentRepository
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.SpacetimeAnchor
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.domain.usecase.MentionUsage
import com.recallingmemories.domain.usecase.RecordSavePolicy
import com.recallingmemories.domain.usecase.SaveMemoryUseCase
import com.recallingmemories.domain.usecase.VideoAttachmentPolicy
import com.recallingmemories.domain.usecase.VideoValidationError
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.AudioRecorder
import com.recallingmemories.service.DraftReferences
import com.recallingmemories.service.DraftService
import com.recallingmemories.service.LocationService
import com.recallingmemories.service.MentionUsageService
import com.recallingmemories.service.ResolvedLocation
import com.recallingmemories.service.SpeechPhase
import com.recallingmemories.service.SpeechService
import com.recallingmemories.service.SpeechState
import com.recallingmemories.service.TagSettingsService
import com.recallingmemories.service.VideoSupport
import com.recallingmemories.service.WeatherService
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
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

/** 当前天气值的来源：自动按本机定位获取 / 用户手动选择。 */
enum class WeatherSource { NONE, AUTO, MANUAL }

/** 草稿自动保存状态：底栏据此反馈「正在保存 / 已自动保存 HH:mm / 保存失败可重试」。 */
enum class DraftSaveStatus { IDLE, SAVING, SAVED, FAILED }

data class DraftSaveUiState(
    val status: DraftSaveStatus = DraftSaveStatus.IDLE,
    val savedAtMillis: Long? = null
)

@HiltViewModel
class RecordViewModel @Inject constructor(
    private val personRepository: PersonRepository,
    private val memoryRepository: MemoryRepository,
    private val attachmentRepository: AttachmentRepository,
    private val locationService: LocationService,
    private val weatherService: WeatherService,
    private val saveMemoryUseCase: SaveMemoryUseCase,
    private val draftService: DraftService,
    private val speechService: SpeechService,
    private val audioRecorder: AudioRecorder,
    private val tagSettingsService: TagSettingsService,
    private val mentionUsageService: MentionUsageService
) : ViewModel() {

    val draftText = mutableStateOf("")
    val spacetimeAnchor = mutableStateOf<SpacetimeAnchor?>(null)
    val selectedPeople = mutableStateListOf<PersonEntity>()
    val selectedMood = mutableStateOf<String?>(null)
    val moodScore = mutableFloatStateOf(50f)
    /** 当前记录可选关联的背景音乐。 */
    val selectedMusic = mutableStateOf<MemoryMusic?>(null)
    val attachments = mutableStateListOf<AttachmentEntity>()
    val availablePeople = mutableStateListOf<PersonEntity>()
    /** `@人名` 使用统计（使用次数与最近使用时间），用于默认联想排序。 */
    val mentionUsages = mutableStateListOf<MentionUsage>()
    /** 历史记忆中出现过的标签（按最近使用排序），用于添加标签时一键补全。 */
    val recentTags = mutableStateListOf<String>()
    /** 标签管理中置顶的常用标签，记录页默认标签区优先展示。 */
    val pinnedTags = mutableStateListOf<String>()
    val tags = mutableStateListOf<String>()
    val isSaving = mutableStateOf(false)
    val isLocationLoading = mutableStateOf(false)

    /** 天气自动获取状态：来源用于决定文案与是否允许自动覆盖；loading 用于展示「正在获取…」。 */
    val weatherSource = mutableStateOf(WeatherSource.NONE)
    val isWeatherLoading = mutableStateOf(false)

    /** 草稿自动保存状态（StateFlow 供底部常驻操作栏展示保存反馈）。 */
    private val _draftSaveState = MutableStateFlow(DraftSaveUiState())
    val draftSaveState: StateFlow<DraftSaveUiState> = _draftSaveState.asStateFlow()

    /** 当前正在编辑的草稿 id；未决定是否继续旧草稿时为空。 */
    val currentDraftId = mutableStateOf<String?>(null)
    /** 草稿箱列表（不含空草稿），按最近更新时间倒序。 */
    val savedDrafts = mutableStateOf<List<DraftService.DraftRecord>>(emptyList())
    /** 再次进入记录页时发现的上次未完成草稿，等待用户选择「继续编辑」或「新建记录」。 */
    val pendingResumeDraft = mutableStateOf<DraftService.DraftRecord?>(null)

    /** 当前编辑内容是否值得存入草稿箱/另存新草稿。 */
    val hasDraftContent: Boolean
        get() = !buildDraftState().isEmpty

    private var peopleLoaded = false
    /** 草稿上下文版本号，用于丢弃切换草稿后才返回的旧定位结果。 */
    private var draftGeneration = 0
    /** 定位请求令牌：切换草稿/新建草稿后递增，旧请求返回时不再修改加载状态与锚点。 */
    private var locationRequestToken = 0L
    /** 天气请求令牌：手动改选/切换草稿/保存后递增，旧请求返回时直接丢弃。 */
    private var weatherRequestToken = 0L

    private fun invalidatePendingLocation() {
        locationRequestToken++
        isLocationLoading.value = false
    }

    private fun invalidatePendingWeather() {
        weatherRequestToken++
        isWeatherLoading.value = false
    }

    /** 音频附件录制状态与已录制时长。 */
    val isAudioRecording = mutableStateOf(false)
    val audioElapsedMs = mutableStateOf(0L)
    private var audioTimerJob: Job? = null

    // 纯离线听写状态来自 SpeechService（StateFlow），UI 用 collectAsState 读取。
    val speechState: StateFlow<SpeechState> get() = speechService.state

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
        initDraftSession()
        loadPeople()
        loadRecentTags()
        loadPinnedTags()
        loadMentionUsages()
    }

    /**
     * 初始化草稿会话：
     * - 上次活动草稿有内容时先提示「继续上次草稿？」，不直接覆盖或丢弃；
     * - 没有未完成草稿时默认开启一份新的空白草稿。
     */
    private fun initDraftSession() {
        val drafts = draftService.listDrafts()
        val activeId = draftService.getActiveDraftId()
        val active = activeId?.let { id -> drafts.firstOrNull { it.id == id && !it.isEmpty } }
        if (active != null) {
            pendingResumeDraft.value = active
            currentDraftId.value = null
        } else {
            if (activeId != null) draftService.removeDraft(activeId)
            allocateNewDraftId()
            beginLocationForCurrentDraft()
        }
        refreshDraftList()
    }

    private fun allocateNewDraftId(): String {
        draftGeneration++
        val id = UUID.randomUUID().toString()
        currentDraftId.value = id
        draftService.setActiveDraftId(id)
        return id
    }

    fun refreshDraftList() {
        savedDrafts.value = draftService.listDrafts().filter { !it.isEmpty }
    }

    /** 用户选择继续上次未完成草稿。 */
    fun resumePendingDraft() {
        val draft = pendingResumeDraft.value ?: return
        pendingResumeDraft.value = null
        draftSaveJob?.cancel()
        draftGeneration++
        currentDraftId.value = draft.id
        draftService.setActiveDraftId(draft.id)
        applyDraftState(draft.state)
        refreshDraftList()
        if (spacetimeAnchor.value == null) {
            beginLocationForCurrentDraft()
        } else {
            // 恢复草稿时保留原时间；手动选过天气则不覆盖，否则按已有坐标或系统定位补取本机天气。
            val coordinate = spacetimeAnchor.value?.coordinate
            if (coordinate != null) {
                maybeAutoFetchWeather(coordinate.first, coordinate.second)
            } else {
                maybeAutoFetchWeatherFromSystemLocation()
            }
        }
    }

    /** 用户选择不继续旧草稿，开启一份新的空白草稿（旧草稿仍保留在草稿箱）。 */
    fun startNewDraftAfterPrompt() {
        if (pendingResumeDraft.value == null) return
        pendingResumeDraft.value = null
        draftSaveJob?.cancel()
        resetEditorState()
        allocateNewDraftId()
        refreshDraftList()
        beginLocationForCurrentDraft()
    }

    private fun applyDraftState(state: DraftService.DraftState) {
        invalidatePendingLocation()
        invalidatePendingWeather()
        val restoredWeather = WeatherOptions.fromCode(state.anchorWeather)?.code
        weatherSource.value = if (restoredWeather != null) WeatherSource.MANUAL else WeatherSource.NONE
        draftText.value = limitText(state.text)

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
        selectedMusic.value = state.music
        anchorEdited = state.anchorEdited

        spacetimeAnchor.value = state.anchorTimestamp?.let { ts ->
            SpacetimeAnchor(
                timestamp = Date(ts),
                locationName = state.anchorLocationName,
                coordinate = state.anchorLatitude?.let { lat -> state.anchorLongitude?.let { lng -> Pair(lat, lng) } },
                weatherIcon = restoredWeather
            )
        } ?: restoredWeather?.let { weather ->
            SpacetimeAnchor(timestamp = Date(), weatherIcon = weather)
        }

        // 人物需要按 id 从仓库查回完整实体，延迟到人员列表加载完成后解析。
        pendingPersonIds = state.personIds
        selectedPeople.clear()
        resolvePendingPeople()
        _draftSaveState.value = if (state.isEmpty) {
            DraftSaveUiState()
        } else {
            DraftSaveUiState(DraftSaveStatus.SAVED, System.currentTimeMillis())
        }
    }

    /** 清空内存中的编辑状态，不删除任何已存入草稿箱的记录或附件文件。 */
    private fun resetEditorState() {
        invalidatePendingLocation()
        invalidatePendingWeather()
        weatherSource.value = WeatherSource.NONE
        draftText.value = ""
        attachments.clear()
        tags.clear()
        selectedMood.value = null
        moodScore.floatValue = 50f
        selectedMusic.value = null
        selectedPeople.clear()
        pendingPersonIds = emptyList()
        spacetimeAnchor.value = null
        anchorEdited = false
        _draftSaveState.value = DraftSaveUiState()
    }

    /** 恢复草稿时记录的待解析人物id，在人员列表就绪后匹配。 */
    private var pendingPersonIds: List<String> = emptyList()

    private fun resolvePendingPeople() {
        if (pendingPersonIds.isEmpty() || !peopleLoaded) return
        val wanted = pendingPersonIds
        val resolved = availablePeople.filter { it.id in wanted }
        selectedPeople.clear()
        selectedPeople.addAll(resolved)
        pendingPersonIds = emptyList()
    }

    private fun beginLocationForCurrentDraft() {
        if (spacetimeAnchor.value == null) {
            spacetimeAnchor.value = SpacetimeAnchor(timestamp = Date())
            anchorEdited = false
        }
        captureSpacetimeAnchor()
    }

    private fun loadPeople() {
        viewModelScope.launch {
            personRepository.getAll().collect { people ->
                availablePeople.clear()
                availablePeople.addAll(people)
                peopleLoaded = true

                // 用当前可用人员解析草稿中记录的人物id（仅匹配仍存在的人物）。
                resolvePendingPeople()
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

    private fun loadPinnedTags() {
        viewModelScope.launch {
            tagSettingsService.pinnedTags.collect { pinned ->
                pinnedTags.clear()
                pinnedTags.addAll(pinned)
            }
        }
    }

    private fun loadMentionUsages() {
        viewModelScope.launch {
            mentionUsageService.usages.collect { usages ->
                mentionUsages.clear()
                mentionUsages.addAll(usages)
            }
        }
    }

    /** 用户在 @ 联想中点选了某个人名：累计使用次数与最近使用时间，供下次默认排序。 */
    fun recordMention(person: PersonEntity) {
        mentionUsageService.recordUse(person.id, System.currentTimeMillis())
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

    /** 相册选择一个或多个视频：校验 60 秒/100MB 限制后落盘并加入草稿。 */
    fun addVideosFromUris(
        uris: List<Uri>,
        context: Context,
        onMessage: (String) -> Unit = {}
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = mutableListOf<AttachmentEntity>()
            var tooLong = 0
            var tooLarge = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    val entity = runCatching {
                        AttachmentStore.saveFromUri(
                            context,
                            uri,
                            maxBytes = VideoAttachmentPolicy.MAX_SIZE_BYTES
                        )
                    }.getOrNull()
                    if (entity == null) {
                        failed++
                        return@forEach
                    }
                    if (entity.kindRaw != "video") {
                        AttachmentStore.deleteFile(entity.path)
                        failed++
                        return@forEach
                    }
                    val file = AttachmentStore.resolveFile(entity.path)
                    val durationMs = VideoSupport.readDurationMs(file)
                    when (VideoAttachmentPolicy.validate(durationMs, file.length())) {
                        null -> {
                            // 预生成首帧缩略图，列表/详情首次展示更快。
                            VideoSupport.ensureThumbnail(context, file, entity.id)
                            added.add(entity.copy(duration = durationMs.takeIf { it > 0 }?.div(1000.0)))
                        }
                        VideoValidationError.TOO_LONG -> {
                            AttachmentStore.deleteFile(entity.path)
                            tooLong++
                        }
                        VideoValidationError.TOO_LARGE -> {
                            AttachmentStore.deleteFile(entity.path)
                            tooLarge++
                        }
                        VideoValidationError.EMPTY -> {
                            AttachmentStore.deleteFile(entity.path)
                            failed++
                        }
                    }
                }
            }
            if (added.isNotEmpty()) {
                attachments.addAll(added)
                persistDraft()
            }
            val problems = buildList {
                if (tooLong > 0) add("$tooLong 段视频超过 60 秒")
                if (tooLarge > 0) add("$tooLarge 段视频超过 100MB")
                if (failed > 0) add("$failed 个视频无法读取")
            }
            val message = if (problems.isNotEmpty()) {
                problems.joinToString("，") + "，未添加"
            } else if (added.isNotEmpty()) {
                "已添加 ${added.size} 段视频"
            } else ""
            if (message.isNotBlank()) onMessage(message)
        }
    }

    /** 系统录像完成后导入缓存文件：校验时长/体积，校验失败或成功都清理缓存临时文件。 */
    fun addCapturedVideo(file: File, context: Context, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    if (!file.exists() || file.length() <= 0L) {
                        null to "视频录制已取消或文件为空"
                    } else {
                        val durationMs = VideoSupport.readDurationMs(file)
                        when (VideoAttachmentPolicy.validate(durationMs, file.length())) {
                            VideoValidationError.EMPTY -> null to "视频文件为空，未保存"
                            VideoValidationError.TOO_LARGE -> null to "视频文件超过 100MB，未保存"
                            VideoValidationError.TOO_LONG -> null to "视频超过 60 秒，未保存"
                            null -> {
                                val entity = AttachmentStore.saveFromFile(
                                    source = file,
                                    kindRaw = "video",
                                    extension = "mp4",
                                    maxBytes = VideoAttachmentPolicy.MAX_SIZE_BYTES
                                )
                                if (entity == null) {
                                    null to "视频保存失败，请重试"
                                } else {
                                    val savedFile = AttachmentStore.resolveFile(entity.path)
                                    VideoSupport.ensureThumbnail(context = context, file = savedFile, key = entity.id)
                                    entity.copy(duration = durationMs.takeIf { it > 0 }?.div(1000.0)) to
                                        "已添加视频（${VideoAttachmentPolicy.formatDuration(durationMs)}）"
                                }
                            }
                        }
                    }
                } finally {
                    runCatching { if (file.exists()) file.delete() }
                }
            }
            val (attachment, message) = outcome
            if (attachment != null) {
                attachments.add(attachment)
                persistDraft()
            }
            if (message.isNotBlank()) onMessage(message)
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
            persistDraft()
            // 按引用计数清理附件：只有不再被其他草稿或已保存记忆引用时才删除磁盘文件。
            val path = attachment.path
            viewModelScope.launch {
                val stillReferenced = withContext(Dispatchers.IO) {
                    val currentId = currentDraftId.value
                    val inOtherDraft = draftService.listDrafts()
                        .filter { it.id != currentId }
                        .any { draft -> draft.state.attachments.any { it.path == path } }
                    if (inOtherDraft) {
                        true
                    } else {
                        runCatching { attachmentRepository.getAllPathsOnce().contains(path) }.getOrDefault(false)
                    }
                }
                if (!stillReferenced) {
                    withContext(Dispatchers.IO) { AttachmentStore.deleteFile(path) }
                }
            }
        }
    }

    /** 选择背景音乐（正在播放 / 本地推荐 / 手动选歌），并随草稿自动保存。 */
    fun setMusic(music: MemoryMusic?) {
        selectedMusic.value = music
        persistDraft()
    }

    fun removeMusic() {
        if (selectedMusic.value != null) {
            selectedMusic.value = null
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
        val limited = limitText(text)
        if (draftText.value == limited) return
        draftText.value = limited
        persistDraft()
    }

    /** 显式保存草稿（「存草稿」按钮）：立即写入草稿箱，不等防抖；空内容会同步移除可能残留的旧记录。 */
    fun saveDraft(): Boolean {
        draftSaveJob?.cancel()
        val id = currentDraftId.value ?: return false
        val state = buildDraftState()
        return try {
            writeDraftState(id, state)
            refreshDraftList()
            _draftSaveState.value = if (state.isEmpty) {
                DraftSaveUiState()
            } else {
                DraftSaveUiState(DraftSaveStatus.SAVED, System.currentTimeMillis())
            }
            !state.isEmpty
        } catch (_: Exception) {
            _draftSaveState.value = DraftSaveUiState(
                DraftSaveStatus.FAILED,
                _draftSaveState.value.savedAtMillis
            )
            false
        }
    }

    /** 立即把当前编辑内容同步落入草稿箱并刷新列表（离开页面/打开草稿箱前调用）。 */
    fun flushDraftNow() {
        draftSaveJob?.cancel()
        persistCurrentDraftNow()
        refreshDraftList()
    }

    /** 底栏「点此重试」：对当前草稿重新走一次自动保存。 */
    fun retryDraftSave() {
        if (pendingResumeDraft.value != null) return
        val state = buildDraftState()
        _draftSaveState.value = if (state.isEmpty) {
            DraftSaveUiState()
        } else {
            DraftSaveUiState(DraftSaveStatus.SAVING, _draftSaveState.value.savedAtMillis)
        }
        persistDraft()
    }

    private fun persistCurrentDraftNow() {
        val id = currentDraftId.value ?: return
        if (pendingResumeDraft.value != null) return
        val state = buildDraftState()
        try {
            writeDraftState(id, state)
            _draftSaveState.value = if (state.isEmpty) {
                DraftSaveUiState()
            } else {
                DraftSaveUiState(DraftSaveStatus.SAVED, System.currentTimeMillis())
            }
        } catch (_: Exception) {
            _draftSaveState.value = DraftSaveUiState(
                DraftSaveStatus.FAILED,
                _draftSaveState.value.savedAtMillis
            )
        }
    }

    private fun writeDraftState(id: String, state: DraftService.DraftState) {
        if (state.isEmpty) {
            draftService.removeDraft(id)
        } else {
            draftService.saveDraft(
                DraftService.DraftRecord(id = id, updatedAt = System.currentTimeMillis(), state = state)
            )
        }
        draftService.setActiveDraftId(id)
    }

    /** 继续编辑草稿箱中的某一份草稿；当前草稿会先自动保存，其他草稿不受影响。 */
    fun openDraft(draftId: String): Boolean {
        if (draftId == currentDraftId.value) {
            refreshDraftList()
            return true
        }
        draftSaveJob?.cancel()
        persistCurrentDraftNow()
        val target = draftService.getDraft(draftId)
        if (target == null || target.isEmpty) {
            refreshDraftList()
            return false
        }
        draftGeneration++
        currentDraftId.value = target.id
        draftService.setActiveDraftId(target.id)
        applyDraftState(target.state)
        refreshDraftList()
        if (spacetimeAnchor.value == null) {
            beginLocationForCurrentDraft()
        } else {
            // 恢复草稿时保留原时间；手动选过天气则不覆盖，否则按已有坐标或系统定位补取本机天气。
            val coordinate = spacetimeAnchor.value?.coordinate
            if (coordinate != null) {
                maybeAutoFetchWeather(coordinate.first, coordinate.second)
            } else {
                maybeAutoFetchWeatherFromSystemLocation()
            }
        }
        return true
    }

    /**
     * 把当前内容保存为草稿箱中的一份草稿，并立即开始新的空白记录。
     * 旧的附件文件仍由新保存的草稿引用，不会被清理。
     * @param onResult true 表示保存了一份有内容的草稿，false 表示当前本就为空、仅新建空白草稿。
     */
    fun saveCurrentAsNewDraft(onResult: (Boolean) -> Unit = {}) {
        draftSaveJob?.cancel()
        val hadContent = !buildDraftState().isEmpty
        persistCurrentDraftNow()
        resetEditorState()
        allocateNewDraftId()
        refreshDraftList()
        beginLocationForCurrentDraft()
        onResult(hadContent)
    }

    /** 删除草稿箱中的草稿；若是当前草稿会清空编辑区并开启新的空白草稿。 */
    fun deleteDraft(draftId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val isCurrent = draftId == currentDraftId.value
            draftSaveJob?.cancel()
            if (!isCurrent) persistCurrentDraftNow()
            val remainingBefore = draftService.listDrafts().filter { it.id != draftId }
            val removed = draftService.removeDraft(draftId)
            if (removed == null) {
                refreshDraftList()
                onResult(false)
                return@launch
            }
            // 只删除目标草稿独占的附件，仍被其他草稿或已保存记忆引用的文件保留。
            val draftExclusive = DraftReferences.exclusiveAttachmentPaths(removed, remainingBefore)
            if (draftExclusive.isNotEmpty()) {
                val savedPaths = withContext(Dispatchers.IO) {
                    runCatching { attachmentRepository.getAllPathsOnce() }.getOrDefault(emptyList()).toSet()
                }
                val toDelete = draftExclusive.filter { it !in savedPaths }
                if (toDelete.isNotEmpty()) {
                    withContext(Dispatchers.IO) { toDelete.forEach { AttachmentStore.deleteFile(it) } }
                }
            }
            if (isCurrent) {
                resetEditorState()
                allocateNewDraftId()
                beginLocationForCurrentDraft()
            }
            refreshDraftList()
            onResult(true)
        }
    }

    /**
     * 启动纯离线听写（Vosk 中文模型，不联网、不依赖系统语音服务）。
     * 模型首次准备需要几秒，状态通过 [speechState] 反馈，不在主线程阻塞。
     * @return true 表示已进入准备/聆听；false 表示麦克风正被录音附件占用。
     */
    fun startListening(onBlocked: (String) -> Unit = {}): Boolean {
        if (speechService.state.value.isActive) return true
        if (isAudioRecording.value) {
            onBlocked("正在录制语音附件，请先结束录音")
            return false
        }
        speechService.start()
        return true
    }

    /** 结束听写并生成最终文本；UI 消费 resultId 后一次性插入光标（单步撤销）。 */
    fun finishListening() {
        speechService.finish()
    }

    /** 取消听写并丢弃识别结果（不修改已输入文字）。 */
    fun cancelListening() {
        speechService.cancel()
    }

    fun consumeSpeechResult() {
        speechService.consumeResult()
    }

    fun dismissSpeechError() {
        speechService.dismissError()
    }

    /** 开始录制语音附件；返回 false 表示麦克风被听写占用或初始化失败。 */
    fun startAudioRecording(): Boolean {
        if (speechService.state.value.isActive) return false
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

    override fun onCleared() {
        super.onCleared()
        // 避免 Vosk 麦克风/识别会话与 MediaRecorder 泄漏：VM 销毁时停止听写与录音。
        speechService.cancel()
        audioTimerJob?.cancel()
        if (audioRecorder.isRecording) audioRecorder.cancel()
        isAudioRecording.value = false
        // 页面销毁时兜底刷新尚未落盘的草稿，避免防抖窗口内丢失输入；
        // 若仍在等待用户选择是否继续旧草稿，则不触碰已保存的草稿。
        draftSaveJob?.cancel()
        if (pendingResumeDraft.value == null && currentDraftId.value != null) {
            runCatching { persistCurrentDraftNow() }
        }
    }

    /** 在当前文本末尾追加内容（表情/语音转写/markdown 标记等）。 */
    fun appendToText(insert: String) {
        draftText.value = limitText(draftText.value + insert)
        persistDraft()
    }

    fun clearDraft() {
        draftSaveJob?.cancel()
        val oldId = currentDraftId.value
        val oldPaths = attachments.map { it.path }.filter { it.isNotBlank() }.distinct()
        val removed = oldId?.let { draftService.removeDraft(it) }
        val candidatePaths = (oldPaths + removed?.state?.attachments?.map { it.path }.orEmpty())
            .filter { it.isNotBlank() }
            .distinct()
        resetEditorState()
        allocateNewDraftId()
        refreshDraftList()
        beginLocationForCurrentDraft()
        if (candidatePaths.isNotEmpty()) {
            viewModelScope.launch {
                val remainingDrafts = draftService.listDrafts()
                val exclusive = candidatePaths.filter { path ->
                    remainingDrafts.none { draft -> draft.state.attachments.any { it.path == path } }
                }
                if (exclusive.isNotEmpty()) {
                    val savedPaths = withContext(Dispatchers.IO) {
                        runCatching { attachmentRepository.getAllPathsOnce() }.getOrDefault(emptyList()).toSet()
                    }
                    val toDelete = exclusive.filter { it !in savedPaths }
                    if (toDelete.isNotEmpty()) {
                        withContext(Dispatchers.IO) { toDelete.forEach { AttachmentStore.deleteFile(it) } }
                    }
                }
            }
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
        val requestDraftId = currentDraftId.value
        val requestGeneration = draftGeneration
        if (requestDraftId == null) {
            onResult?.invoke(null)
            return
        }
        val requestToken = ++locationRequestToken
        isLocationLoading.value = true
        viewModelScope.launch {
            fun isSameContext(): Boolean =
                locationRequestToken == requestToken &&
                    draftGeneration == requestGeneration &&
                    currentDraftId.value == requestDraftId

            val existingAnchor = spacetimeAnchor.value
            // 用户手动改过时间时，重新定位只更新地点，不覆盖用户选好的时间；天气选择同样保留。
            val keepEditedTime = anchorEdited && existingAnchor != null
            val existingWeather = existingAnchor?.weatherIcon
            val anchor = if (keepEditedTime) {
                existingAnchor!!
            } else {
                SpacetimeAnchor(timestamp = Date(), weatherIcon = existingWeather).also {
                    anchorEdited = false
                    spacetimeAnchor.value = it
                }
            }

            var resolvedName: String? = null
            var resolvedLocation: ResolvedLocation? = null
            try {
                val location = locationService.requestCurrentLocation()
                resolvedLocation = location
                if (location != null && isSameContext()) {
                    resolvedName = location.name?.takeIf { name -> name.isNotBlank() }
                        ?: String.format(Locale.CHINA, "%.5f, %.5f", location.latitude, location.longitude)
                    spacetimeAnchor.value = spacetimeAnchor.value?.copy(
                        coordinate = Pair(location.latitude, location.longitude),
                        locationName = location.name?.takeIf { name -> name.isNotBlank() }
                    ) ?: anchor.copy(
                        coordinate = Pair(location.latitude, location.longitude),
                        locationName = location.name?.takeIf { name -> name.isNotBlank() }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 定位失败不影响已有时间与地点。
            } finally {
                if (locationRequestToken == requestToken) {
                    isLocationLoading.value = false
                }
            }
            if (isSameContext()) {
                // 定位完成后自动获取天气：高德没拿到坐标时退回系统最近位置/单次定位，仅用于天气。
                if (weatherSource.value != WeatherSource.MANUAL) {
                    val coords = resolvedLocation?.let { Pair(it.latitude, it.longitude) }
                    if (coords != null) {
                        invalidatePendingWeather()
                        weatherSource.value = WeatherSource.NONE
                        spacetimeAnchor.value = spacetimeAnchor.value?.copy(weatherIcon = null)
                        maybeAutoFetchWeather(coords.first, coords.second)
                    } else {
                        maybeAutoFetchWeatherFromSystemLocation()
                    }
                }
                persistDraft()
                onResult?.invoke(resolvedName)
            } else {
                // 等待定位期间用户已切换/新建草稿，丢弃旧请求结果，避免覆盖新草稿的位置或加载状态。
                onResult?.invoke(null)
            }
        }
    }

    /**
     * 应用地图选点返回的地点与坐标：保留用户已选时间，并丢弃仍在进行的旧定位结果。
     */
    fun applyPickedLocation(name: String?, latitude: Double, longitude: Double) {
        if (!latitude.isFinite() || !longitude.isFinite()) return
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        if (currentDraftId.value == null) return
        invalidatePendingLocation()
        val anchor = spacetimeAnchor.value ?: SpacetimeAnchor(timestamp = Date()).also {
            spacetimeAnchor.value = it
        }
        spacetimeAnchor.value = anchor.copy(
            locationName = name?.trim()?.takeIf { it.isNotBlank() },
            coordinate = Pair(latitude, longitude)
        )
        persistDraft()
        // 地图选点换了地点后刷新自动天气；手动选过的天气保持不变。
        if (weatherSource.value != WeatherSource.MANUAL) {
            invalidatePendingWeather()
            weatherSource.value = WeatherSource.NONE
            spacetimeAnchor.value = spacetimeAnchor.value?.copy(weatherIcon = null)
            maybeAutoFetchWeather(latitude, longitude)
        }
    }

    /**
     * 手动输入或清除地点名称：不保存坐标，避免文字地点与地图坐标不一致。
     */
    fun setManualLocation(name: String?) {
        if (currentDraftId.value == null) return
        invalidatePendingLocation()
        val anchor = spacetimeAnchor.value ?: SpacetimeAnchor(timestamp = Date()).also {
            spacetimeAnchor.value = it
        }
        spacetimeAnchor.value = anchor.copy(
            locationName = name?.trim()?.takeIf { it.isNotBlank() },
            coordinate = null
        )
        persistDraft()
    }

    /**
     * 选择或取消当前记录的天气；天气 code 随草稿保存并在保存记忆时写入 weatherIcon。
     * 用户一旦手动点选就记为手动来源，后续定位刷新不会覆盖；再点一次取消。
     */
    fun toggleWeather(code: String?) {
        if (currentDraftId.value == null) return
        invalidatePendingWeather()
        val normalized = code?.let { WeatherOptions.fromCode(it)?.code }
        val current = spacetimeAnchor.value ?: SpacetimeAnchor(timestamp = Date())
        val currentCode = WeatherOptions.fromCode(current.weatherIcon)?.code
        val next = if (normalized == currentCode) null else normalized
        spacetimeAnchor.value = current.copy(weatherIcon = next)
        weatherSource.value = if (next != null) WeatherSource.MANUAL else WeatherSource.NONE
        persistDraft()
    }

    /**
     * 用户主动点击「自动获取 / 刷新」：重新定位并查询当前天气，成功后覆盖手动值。
     * @param onResult true 表示已更新；false 表示定位/网络失败或请求被取消
     */
    fun requestAutoWeather(onResult: ((Boolean) -> Unit)? = null) {
        val requestDraftId = currentDraftId.value
        if (requestDraftId == null || isWeatherLoading.value) {
            onResult?.invoke(false)
            return
        }
        val requestGeneration = draftGeneration
        val token = ++weatherRequestToken
        isWeatherLoading.value = true
        viewModelScope.launch {
            var resolved: ResolvedLocation? = null
            var coordinate: Pair<Double, Double>? = null
            val code = try {
                val location = locationService.requestCurrentLocation()
                resolved = location
                coordinate = location?.let { Pair(it.latitude, it.longitude) }
                    ?: locationService.requestSystemCoordinate()
                coordinate?.let { (lat, lng) -> weatherService.fetchCurrentWeather(lat, lng) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (weatherRequestToken != token ||
                draftGeneration != requestGeneration ||
                currentDraftId.value != requestDraftId
            ) {
                onResult?.invoke(false)
                return@launch
            }
            isWeatherLoading.value = false
            if (code != null) {
                val current = spacetimeAnchor.value ?: SpacetimeAnchor(timestamp = Date())
                val location = resolved
                val picked = coordinate
                spacetimeAnchor.value = current.copy(
                    weatherIcon = code,
                    coordinate = current.coordinate ?: picked,
                    locationName = current.locationName?.takeIf { it.isNotBlank() }
                        ?: location?.name?.takeIf { it.isNotBlank() }
                )
                weatherSource.value = WeatherSource.AUTO
                persistDraft()
                onResult?.invoke(true)
            } else {
                onResult?.invoke(false)
            }
        }
    }

    /**
     * 静默自动获取天气：仅当天气尚未手动选择时生效；网络或接口失败静默降级，不影响手动选择。
     */
    private fun maybeAutoFetchWeather(latitude: Double, longitude: Double) {
        launchAutoWeatherFetch { Pair(latitude, longitude) }
    }

    /** 高德未取到坐标时，尝试用系统定位兜底获取天气坐标。 */
    private fun maybeAutoFetchWeatherFromSystemLocation() {
        if (weatherSource.value != WeatherSource.NONE || isWeatherLoading.value) return
        launchAutoWeatherFetch { locationService.requestSystemCoordinate() }
    }

    private fun launchAutoWeatherFetch(
        resolveCoordinate: suspend () -> Pair<Double, Double>?
    ) {
        val requestDraftId = currentDraftId.value ?: return
        if (weatherSource.value != WeatherSource.NONE || isWeatherLoading.value) return
        val requestGeneration = draftGeneration
        val token = ++weatherRequestToken
        isWeatherLoading.value = true
        viewModelScope.launch {
            val code = try {
                val coords = resolveCoordinate()
                if (coords == null) null else weatherService.fetchCurrentWeather(coords.first, coords.second)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (weatherRequestToken != token ||
                draftGeneration != requestGeneration ||
                currentDraftId.value != requestDraftId
            ) {
                return@launch
            }
            isWeatherLoading.value = false
            if (code != null && weatherSource.value == WeatherSource.NONE) {
                val current = spacetimeAnchor.value ?: SpacetimeAnchor(timestamp = Date())
                spacetimeAnchor.value = current.copy(weatherIcon = code)
                weatherSource.value = WeatherSource.AUTO
            }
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
            // 自动获取的天气只用于当前记录，不写入草稿；仅手动选择的天气随草稿保存。
            anchorWeather = if (weatherSource.value == WeatherSource.MANUAL) {
                WeatherOptions.fromCode(anchor?.weatherIcon)?.code
            } else {
                null
            },
            anchorEdited = anchorEdited,
            music = selectedMusic.value
        )
    }

    /** 把当前草稿状态序列化落盘；默认 300ms 防抖并在 IO 线程写入，同时更新自动保存状态。 */
    private fun persistDraft() {
        val id = currentDraftId.value ?: return
        if (pendingResumeDraft.value != null) return
        val state = buildDraftState()
        val hasContent = !state.isEmpty
        draftSaveJob?.cancel()
        _draftSaveState.value = if (hasContent) {
            DraftSaveUiState(DraftSaveStatus.SAVING, _draftSaveState.value.savedAtMillis)
        } else {
            DraftSaveUiState()
        }
        draftSaveJob = viewModelScope.launch {
            try {
                delay(DRAFT_DEBOUNCE_MS)
                withContext(Dispatchers.IO) { writeDraftState(id, state) }
                refreshDraftList()
                _draftSaveState.value = if (hasContent) {
                    DraftSaveUiState(DraftSaveStatus.SAVED, System.currentTimeMillis())
                } else {
                    DraftSaveUiState()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _draftSaveState.value = DraftSaveUiState(
                    DraftSaveStatus.FAILED,
                    _draftSaveState.value.savedAtMillis
                )
            }
        }
    }

    fun save(
        onSaved: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (!RecordSavePolicy.canSave(draftText.value, attachments.isNotEmpty())) {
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
        val musicSnapshot = selectedMusic.value
        val anchorSnapshot = spacetimeAnchor.value
        val draftIdSnapshot = currentDraftId.value

        viewModelScope.launch {
            try {
                val derivedMoodTag = RecordSavePolicy.deriveMoodTag(moodSnapshot, scoreSnapshot)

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
                    tags = tagsSnapshot,
                    music = musicSnapshot
                )

                // 统一走 SaveMemoryUseCase，在单次事务内写入记忆/附件/人物关联。
                val result = saveMemoryUseCase(
                    memory = memory,
                    attachmentEntities = attachmentsSnapshot,
                    personIds = personIdsSnapshot
                )

                if (result.isSuccess) {
                    draftSaveJob?.cancel()
                    invalidatePendingLocation()
                    invalidatePendingWeather()
                    weatherSource.value = WeatherSource.NONE
                    val newDraftId = UUID.randomUUID().toString()
                    draftGeneration++
                    currentDraftId.value = newDraftId
                    draftText.value = ""
                    selectedPeople.clear()
                    selectedMood.value = null
                    moodScore.floatValue = 50f
                    selectedMusic.value = null
                    attachments.clear()
                    tags.clear()
                    pendingPersonIds = emptyList()
                    spacetimeAnchor.value = null
                    anchorEdited = false
                    withContext(Dispatchers.IO) {
                        // 只移除已保存的草稿记录，不删除附件文件：附件已随记忆入库。
                        if (draftIdSnapshot != null) draftService.removeDraft(draftIdSnapshot)
                        draftService.setActiveDraftId(newDraftId)
                    }
                    refreshDraftList()
                    _draftSaveState.value = DraftSaveUiState()
                    beginLocationForCurrentDraft()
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