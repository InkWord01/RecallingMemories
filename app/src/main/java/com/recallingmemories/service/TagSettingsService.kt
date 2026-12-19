package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.recallingmemories.domain.usecase.TagOperations
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 标签偏好持久化：记录置顶的常用标签。置顶标签会在记录页标签区优先展示，
 * 并在添加标签建议中排在历史标签之前。
 */
@Singleton
class TagSettingsService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("tag_prefs", Context.MODE_PRIVATE)
    }

    private val gson = Gson()
    private val listType = object : TypeToken<List<String>>() {}.type

    private val _pinnedTags = MutableStateFlow(readPinned())
    val pinnedTags: StateFlow<List<String>> = _pinnedTags.asStateFlow()

    private fun readPinned(): List<String> {
        val raw = prefs.getString(KEY_PINNED_TAGS, null) ?: return emptyList()
        return runCatching {
            val parsed: List<String>? = gson.fromJson(raw, listType)
            parsed.orEmpty()
                .mapNotNull { TagOperations.normalizeTag(it) }
                .distinct()
        }.getOrDefault(emptyList())
    }

    private fun writePinned(tags: List<String>) {
        val cleaned = tags.mapNotNull { TagOperations.normalizeTag(it) }.distinct()
        prefs.edit().putString(KEY_PINNED_TAGS, gson.toJson(cleaned)).apply()
        _pinnedTags.value = cleaned
    }

    /** 切换置顶状态，返回切换后是否为置顶。 */
    fun togglePinned(tagName: String): Boolean {
        val tag = TagOperations.normalizeTag(tagName) ?: return false
        val current = _pinnedTags.value
        val nowPinned = tag !in current
        writePinned(if (nowPinned) current + tag else current - tag)
        return nowPinned
    }

    /** 标签重命名/合并后同步更新置顶记录，避免置顶指向旧名称。 */
    fun renamePinned(from: String, to: String) {
        val current = _pinnedTags.value
        if (from !in current) return
        writePinned(current.map { if (it == from) to else it })
    }

    /** 标签删除后移除置顶记录。 */
    fun removePinned(tagName: String) {
        val current = _pinnedTags.value
        if (tagName !in current) return
        writePinned(current - tagName)
    }

    companion object {
        private const val KEY_PINNED_TAGS = "pinned_tags"
    }
}