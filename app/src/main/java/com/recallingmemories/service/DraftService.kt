package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.domain.model.MemoryMusic
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 草稿持久化（多草稿版）：支持同时保存多份记录中的草稿，并把「当前打开的草稿」单独记录，
 * 供记录页重进时提示「继续上次草稿？」。
 *
 * 持久化内容包括：文本、附件（附件文件本身已落盘，这里只存其 [AttachmentEntity] 元数据）、
 * 标签、已选人物 id、心情、心情分数、时空锚点（时间/位置）。
 *
 * 旧版本只保存单份草稿（[KEY_LEGACY_DRAFT]），首次初始化时会自动迁移为草稿箱中的一条记录，
 * 不会丢失升级前未保存的内容。
 */
@Singleton
class DraftService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("record_draft", Context.MODE_PRIVATE)
    }

    private val gson = Gson()
    private val lock = Any()
    private val listType = object : TypeToken<List<DraftRecord>>() {}.type

    /** 单份草稿的可序列化快照。 */
    data class DraftState(
        val text: String = "",
        val attachments: List<AttachmentEntity> = emptyList(),
        val tags: List<String> = emptyList(),
        val personIds: List<String> = emptyList(),
        val mood: String? = null,
        val moodScore: Float = 50f,
        val anchorTimestamp: Long? = null,
        val anchorLocationName: String? = null,
        val anchorLatitude: Double? = null,
        val anchorLongitude: Double? = null,
        /** 用户选择的天气 code（保留在草稿里，避免切换草稿或重启后丢失）。 */
        val anchorWeather: String? = null,
        /** 用户是否主动修改过时间（自动捕获的当前时间不算有效草稿内容）。 */
        val anchorEdited: Boolean = false,
        /** 当前记录可选关联的背景音乐；旧版草稿 JSON 缺少该字段时默认为 null。 */
        val music: MemoryMusic? = null
    ) {
        /**
         * 草稿是否没有用户主动写入的内容。
         * 自动捕获的当前位置/当前时间不算内容，避免仅打开记录页就产生空草稿。
         */
        val isEmpty: Boolean
            get() = text.isBlank() && attachments.isEmpty() && tags.isEmpty() &&
                personIds.isEmpty() && mood == null && moodScore == 50f &&
                anchorWeather == null && !anchorEdited && music == null
    }

    /** 草稿箱中的一条草稿记录。 */
    data class DraftRecord(
        val id: String = UUID.randomUUID().toString(),
        val updatedAt: Long = System.currentTimeMillis(),
        val state: DraftState = DraftState()
    ) {
        val isEmpty: Boolean get() = state.isEmpty
    }

    init {
        migrateLegacyIfNeeded()
    }

    /** 草稿箱列表，按更新时间倒序。 */
    fun listDrafts(): List<DraftRecord> = synchronized(lock) {
        readAllLocked().sortedByDescending { it.updatedAt }
    }

    fun getDraft(id: String): DraftRecord? = synchronized(lock) {
        readAllLocked().firstOrNull { it.id == id }
    }

    /** 新增或覆盖一份草稿。 */
    fun saveDraft(record: DraftRecord) = synchronized(lock) {
        val list = readAllLocked().toMutableList()
        val index = list.indexOfFirst { it.id == record.id }
        if (index >= 0) list[index] = record else list.add(record)
        writeAllLocked(list)
    }

    /** 移除一份草稿记录（不处理附件文件，文件清理由调用方按引用计数决定）。 */
    fun removeDraft(id: String): DraftRecord? = synchronized(lock) {
        val list = readAllLocked().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return@synchronized null
        val removed = list.removeAt(index)
        writeAllLocked(list)
        if (prefs.getString(KEY_ACTIVE_DRAFT_ID, null) == id) {
            prefs.edit().remove(KEY_ACTIVE_DRAFT_ID).apply()
        }
        removed
    }

    fun getActiveDraftId(): String? = synchronized(lock) {
        prefs.getString(KEY_ACTIVE_DRAFT_ID, null)
    }

    fun setActiveDraftId(id: String?) = synchronized(lock) {
        val edit = prefs.edit()
        if (id.isNullOrBlank()) edit.remove(KEY_ACTIVE_DRAFT_ID)
        else edit.putString(KEY_ACTIVE_DRAFT_ID, id)
        edit.apply()
    }

    private fun readAllLocked(): List<DraftRecord> {
        val raw = prefs.getString(KEY_DRAFTS, null) ?: return emptyList()
        return runCatching {
            val parsed: List<DraftRecord>? = gson.fromJson(raw, listType)
            parsed ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun writeAllLocked(drafts: List<DraftRecord>) {
        prefs.edit().putString(KEY_DRAFTS, gson.toJson(drafts, listType)).apply()
    }

    /**
     * 旧版单草稿迁移：仅当新版草稿箱键不存在时执行一次。
     * 迁移后旧键会被移除，新版以草稿箱列表 + 活动草稿 id 为准。
     */
    private fun migrateLegacyIfNeeded() = synchronized(lock) {
        if (prefs.contains(KEY_DRAFTS)) return@synchronized
        val legacyRaw = prefs.getString(KEY_LEGACY_DRAFT, null)
        val legacy = legacyRaw?.let { raw ->
            runCatching { gson.fromJson(raw, DraftState::class.java) }.getOrNull()
        }
        val migrated = legacy?.takeIf { !it.isEmpty }
        if (migrated != null) {
            val record = DraftRecord(
                id = UUID.randomUUID().toString(),
                updatedAt = System.currentTimeMillis(),
                state = migrated
            )
            writeAllLocked(listOf(record))
            prefs.edit()
                .putString(KEY_ACTIVE_DRAFT_ID, record.id)
                .remove(KEY_LEGACY_DRAFT)
                .apply()
        } else {
            writeAllLocked(emptyList())
            prefs.edit().remove(KEY_LEGACY_DRAFT).apply()
        }
    }

    companion object {
        private const val KEY_DRAFTS = "drafts_v2"
        private const val KEY_ACTIVE_DRAFT_ID = "active_draft_id"
        private const val KEY_LEGACY_DRAFT = "draft_state"
    }
}