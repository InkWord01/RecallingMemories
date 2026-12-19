package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.recallingmemories.data.model.AttachmentEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 草稿持久化：把「记录」页未保存的完整草稿状态写入本地偏好，应用重开时自动恢复。
 *
 * 持久化内容包括：文本、附件（附件文件本身已落盘，这里只存其 [AttachmentEntity] 元数据）、
 * 标签、已选人物 id、心情、心情分数、时空锚点（时间/位置）。
 *
 * 注意：附件文件以文件名引用 App 的 Attachments 目录，进程重启后仍可访问；
 * 但若用户在系统层清理了应用数据目录，附件文件会丢失，此时恢复的草稿中对应附件
 * 因文件不存在会被自动剔除（见 [RecordViewModel] 恢复时的校验）。
 */
@Singleton
class DraftService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("record_draft", Context.MODE_PRIVATE)
    }

    private val gson = Gson()

    /** 草稿的可序列化快照。 */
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
        /** 用户是否主动修改过时间（自动捕获的当前时间不算有效草稿内容）。 */
        val anchorEdited: Boolean = false
    ) {
        /** 草稿是否完全为空（没有任何待保存内容）。 */
        val isEmpty: Boolean
            get() = text.isBlank() && attachments.isEmpty() && tags.isEmpty() &&
                personIds.isEmpty() && mood == null && moodScore == 50f &&
                !anchorEdited && anchorLocationName == null
    }

    fun save(state: DraftState) {
        prefs.edit().putString(KEY_DRAFT, gson.toJson(state)).apply()
    }

    fun load(): DraftState {
        val raw = prefs.getString(KEY_DRAFT, null) ?: return DraftState()
        return runCatching {
            gson.fromJson(raw, DraftState::class.java) ?: DraftState()
        }.getOrDefault(DraftState())
    }

    fun clear() {
        prefs.edit().remove(KEY_DRAFT).apply()
    }

    companion object {
        private const val KEY_DRAFT = "draft_state"
    }
}
