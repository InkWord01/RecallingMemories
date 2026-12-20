package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.recallingmemories.domain.model.SavedSearch
import com.recallingmemories.domain.model.SearchFilters
import com.recallingmemories.domain.model.SearchSortOrder
import com.recallingmemories.domain.usecase.SearchHistoryPolicy
import com.recallingmemories.domain.usecase.SavedSearchPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 搜索偏好本地持久化：最近 10 条搜索关键词与「我的搜索」常用条件。
 */
@Singleton
class SearchPreferencesService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("search_prefs", Context.MODE_PRIVATE)
    }

    private val gson = Gson()
    private val stringListType = object : TypeToken<List<String>>() {}.type
    private val savedListType = object : TypeToken<List<SavedSearch>>() {}.type

    private val _history = MutableStateFlow(readHistory())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    private val _savedSearches = MutableStateFlow(readSavedSearches())
    val savedSearches: StateFlow<List<SavedSearch>> = _savedSearches.asStateFlow()

    private fun readHistory(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val parsed: List<String>? = gson.fromJson(raw, stringListType)
            val normalized = parsed.orEmpty()
                .map(SearchHistoryPolicy::normalize)
                .filter { it.isNotBlank() }
            normalized.fold(emptyList<String>()) { acc, item ->
                if (acc.any { it.equals(item, ignoreCase = true) }) acc else acc + item
            }.take(SearchHistoryPolicy.MAX_RECENT)
        }.getOrDefault(emptyList())
    }

    private fun writeHistory(list: List<String>) {
        prefs.edit().putString(KEY_HISTORY, gson.toJson(list)).apply()
        _history.value = list
    }

    fun addHistory(keyword: String) {
        val updated = SearchHistoryPolicy.add(_history.value, keyword)
        if (updated != _history.value) writeHistory(updated)
    }

    fun removeHistory(keyword: String) {
        val updated = SearchHistoryPolicy.remove(_history.value, keyword)
        if (updated != _history.value) writeHistory(updated)
    }

    /** 清空最近搜索并移除持久化键，确保重新进入和重启后都不残留。 */
    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
        _history.value = emptyList()
    }

    private fun readSavedSearches(): List<SavedSearch> {
        val raw = prefs.getString(KEY_SAVED_SEARCHES, null) ?: return emptyList()
        return runCatching {
            val parsed: List<SavedSearch>? = gson.fromJson(raw, savedListType)
            parsed.orEmpty()
                .filter { it.name.isNotBlank() && (it.keyword.isNotBlank() || it.filters.isActive) }
                .distinctBy { it.id }
                .take(MAX_SAVED_SEARCHES)
        }.getOrDefault(emptyList())
    }

    private fun writeSavedSearches(list: List<SavedSearch>) {
        prefs.edit().putString(KEY_SAVED_SEARCHES, gson.toJson(list)).apply()
        _savedSearches.value = list
    }

    /**
     * 保存常用搜索；当前没有关键词也没有筛选时拒绝保存。同名搜索会覆盖旧条目并置顶。
     */
    fun saveSearch(
        name: String,
        keyword: String,
        filters: SearchFilters,
        sortOrder: SearchSortOrder
    ): SavedSearch? {
        val cleanName = name.trim().takeIf { it.isNotBlank() } ?: return null
        val cleanKeyword = keyword.trim()
        if (cleanKeyword.isBlank() && !filters.isActive) return null
        val item = SavedSearch(
            name = cleanName,
            keyword = cleanKeyword,
            filters = filters,
            sortOrder = sortOrder
        )
        val updated = (listOf(item) + _savedSearches.value.filterNot { it.name == cleanName })
            .take(MAX_SAVED_SEARCHES)
        writeSavedSearches(updated)
        return item
    }

    fun deleteSavedSearch(id: String) {
        val updated = _savedSearches.value.filterNot { it.id == id }
        if (updated.size != _savedSearches.value.size) writeSavedSearches(updated)
    }

    /** 重命名已保存搜索；空名、重名或条目不存在时返回 false。 */
    fun renameSavedSearch(id: String, newName: String): Boolean {
        val current = _savedSearches.value
        val updated = SavedSearchPolicy.rename(current, id, newName) ?: return false
        if (updated != current) writeSavedSearches(updated)
        return true
    }

    companion object {
        private const val KEY_HISTORY = "recent_keywords"
        private const val KEY_SAVED_SEARCHES = "saved_searches"
        private const val MAX_SAVED_SEARCHES = 20
    }
}