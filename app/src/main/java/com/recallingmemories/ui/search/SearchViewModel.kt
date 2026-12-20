package com.recallingmemories.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.SavedSearch
import com.recallingmemories.domain.model.SearchDatePreset
import com.recallingmemories.domain.model.SearchFilters
import com.recallingmemories.domain.model.SearchSortOrder
import com.recallingmemories.domain.model.WeatherOption
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.domain.usecase.SearchDateRangePolicy
import com.recallingmemories.domain.usecase.SearchHistoryPolicy
import com.recallingmemories.domain.usecase.SearchMemoriesUseCase
import com.recallingmemories.domain.usecase.SearchSelectionPolicy
import com.recallingmemories.domain.usecase.TagOperations
import com.recallingmemories.service.SearchPreferencesService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val searchMemoriesUseCase: SearchMemoriesUseCase,
    private val searchPreferencesService: SearchPreferencesService
) : ViewModel() {

    private val _results = MutableStateFlow<List<Memory>>(emptyList())
    val results: StateFlow<List<Memory>> = _results.asStateFlow()

    /** 是否已经执行过搜索（关键词或筛选至少有一个条件）。 */
    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched.asStateFlow()

    /** 搜索框关键词放在 ViewModel，便于一键复用历史/我的搜索并回填输入框。 */
    private val _keyword = MutableStateFlow("")
    val keyword: StateFlow<String> = _keyword.asStateFlow()

    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    private val _sortOrder = MutableStateFlow(SearchSortOrder.NEWEST)
    val sortOrder: StateFlow<SearchSortOrder> = _sortOrder.asStateFlow()

    val history: StateFlow<List<String>> = searchPreferencesService.history
    val savedSearches: StateFlow<List<SavedSearch>> = searchPreferencesService.savedSearches

    /** 从全部记忆中提取的可选心情，避免用户看到空筛选项。 */
    private val _moodOptions = MutableStateFlow<List<String>>(emptyList())
    val moodOptions: StateFlow<List<String>> = _moodOptions.asStateFlow()

    /** 可筛选的人物列表（按 id 去重）。 */
    private val _peopleOptions = MutableStateFlow<List<Person>>(emptyList())
    val peopleOptions: StateFlow<List<Person>> = _peopleOptions.asStateFlow()

    /** 可筛选的标签列表（来自全部记忆，去重排序）。 */
    private val _tagOptions = MutableStateFlow<List<String>>(emptyList())
    val tagOptions: StateFlow<List<String>> = _tagOptions.asStateFlow()

    /** 可筛选的天气类型（仅展示全部记忆中出现过的有效天气，按固定顺序）。 */
    private val _weatherOptions = MutableStateFlow<List<WeatherOption>>(emptyList())
    val weatherOptions: StateFlow<List<WeatherOption>> = _weatherOptions.asStateFlow()

    /** 搜索结果多选批量操作状态。 */
    private val _selectionMode = MutableStateFlow(false)
    val selectionMode: StateFlow<Boolean> = _selectionMode.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    private var allMemories: List<Memory> = emptyList()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                val mapped = withContext(Dispatchers.Default) {
                    entities.map { MemoryMapper.toDomain(it) }
                }
                allMemories = mapped
                _moodOptions.value = mapped.mapNotNull { it.moodTag?.takeIf(String::isNotBlank) }
                    .distinct()
                    .sorted()
                _peopleOptions.value = mapped.flatMap { it.people }
                    .distinctBy { it.id }
                    .sortedBy { it.name }
                _tagOptions.value = mapped.flatMap { it.tags }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted()
                val presentWeather = mapped.mapNotNull { WeatherOptions.fromCode(it.weatherIcon) }.toSet()
                _weatherOptions.value = WeatherOption.entries.filter { it in presentWeather }
                // 数据变化时刷新当前条件的结果，避免新增/删除记忆后搜索列表过期。
                if (hasActiveQuery()) scheduleSearch(debounceMs = 0)
            }
        }
    }

    /** 输入关键词：带防抖执行搜索，避免每个按键都做全量计算。 */
    fun search(keyword: String) {
        _keyword.value = keyword
        if (!hasActiveQuery()) {
            clearSearchResults()
            return
        }
        scheduleSearch(debounceMs = 300)
    }

    /** 提交搜索（键盘搜索键）：立即执行并把关键词记入最近搜索。 */
    fun submitSearch() {
        recordCurrentKeyword()
        if (!hasActiveQuery()) {
            clearSearchResults()
            return
        }
        scheduleSearch(debounceMs = 0)
    }

    fun recordCurrentKeyword() {
        val keyword = SearchHistoryPolicy.normalize(_keyword.value)
        if (keyword.isNotBlank()) searchPreferencesService.addHistory(keyword)
    }

    fun toggleMood(mood: String) {
        val current = _filters.value.moodTags
        val next = if (mood in current) current - mood else current + mood
        updateFilters(_filters.value.copy(moodTags = next))
    }

    fun togglePerson(personId: String) {
        val current = _filters.value.personIds
        val next = if (personId in current) current - personId else current + personId
        updateFilters(_filters.value.copy(personIds = next))
    }

    fun toggleTag(tag: String) {
        val current = _filters.value.tags
        val next = if (tag in current) current - tag else current + tag
        updateFilters(_filters.value.copy(tags = next))
    }

    fun toggleDatePreset(preset: SearchDatePreset) {
        val next = if (preset == SearchDatePreset.ALL || _filters.value.datePreset == preset) {
            SearchDatePreset.ALL
        } else {
            preset
        }
        updateFilters(_filters.value.copy(datePreset = next))
    }

    fun toggleAttachments() {
        updateFilters(_filters.value.copy(requireAttachments = !_filters.value.requireAttachments))
    }

    fun toggleLocation() {
        updateFilters(_filters.value.copy(requireLocation = !_filters.value.requireLocation))
    }

    fun toggleFavoritesOnly() {
        setFavoritesOnly(!_filters.value.favoritesOnly)
    }

    /** 从「我的收藏」入口进入时直接启用仅收藏筛选；重复调用不会改变其它条件。 */
    fun setFavoritesOnly(enabled: Boolean) {
        if (_filters.value.favoritesOnly == enabled) return
        updateFilters(_filters.value.copy(favoritesOnly = enabled))
    }

    fun toggleWeather(rawCode: String) {
        val code = WeatherOptions.fromCode(rawCode)?.code ?: return
        val current = _filters.value.weatherCodes
        val next = if (code in current) current - code else current + code
        updateFilters(_filters.value.copy(weatherCodes = next))
    }

    fun clearFilters() {
        updateFilters(SearchFilters())
    }

    fun clearAllConditions() {
        _keyword.value = ""
        _filters.value = SearchFilters()
        clearSearchResults()
    }

    /** 切换排序：立即按当前结果重排，不经过输入防抖延迟。 */
    fun setSortOrder(order: SearchSortOrder) {
        if (_sortOrder.value == order) return
        _sortOrder.value = order
        if (hasActiveQuery()) scheduleSearch(debounceMs = 0)
    }

    fun applyRecentKeyword(keyword: String) {
        val normalized = SearchHistoryPolicy.normalize(keyword)
        if (normalized.isBlank()) return
        _keyword.value = normalized
        searchPreferencesService.addHistory(normalized)
        if (hasActiveQuery()) scheduleSearch(debounceMs = 0)
    }

    fun removeHistory(keyword: String) {
        searchPreferencesService.removeHistory(keyword)
    }

    fun clearHistory() {
        searchPreferencesService.clearHistory()
    }

    fun applySavedSearch(saved: SavedSearch) {
        _keyword.value = saved.keyword
        _filters.value = saved.filters
        _sortOrder.value = saved.sortOrder
        if (saved.keyword.isNotBlank()) searchPreferencesService.addHistory(saved.keyword)
        if (!hasActiveQuery()) {
            clearSearchResults()
            return
        }
        scheduleSearch(debounceMs = 0)
    }

    fun saveCurrentSearch(name: String, onResult: (Boolean) -> Unit = {}) {
        val saved = searchPreferencesService.saveSearch(
            name = name,
            keyword = _keyword.value,
            filters = _filters.value,
            sortOrder = _sortOrder.value
        )
        if (saved != null && saved.keyword.isNotBlank()) {
            searchPreferencesService.addHistory(saved.keyword)
        }
        onResult(saved != null)
    }

    fun deleteSavedSearch(id: String) {
        searchPreferencesService.deleteSavedSearch(id)
    }

    fun renameSavedSearch(id: String, newName: String, onResult: (Boolean) -> Unit = {}) {
        onResult(searchPreferencesService.renameSavedSearch(id, newName))
    }

    /** 进入多选模式；没有搜索结果时不进入。 */
    fun enterSelectionMode() {
        if (_results.value.isEmpty()) return
        _selectionMode.value = true
    }

    fun exitSelectionMode() {
        _selectionMode.value = false
        _selectedIds.value = emptySet()
    }

    fun toggleSelection(memoryId: String) {
        if (!_selectionMode.value) return
        _selectedIds.value = SearchSelectionPolicy.toggle(_selectedIds.value, memoryId)
    }

    fun toggleSelectAllVisible() {
        val visibleIds = _results.value.map { it.id.toString() }
        if (visibleIds.isEmpty()) return
        _selectedIds.value = if (SearchSelectionPolicy.allSelected(_selectedIds.value, visibleIds)) {
            emptySet()
        } else {
            visibleIds.toSet()
        }
    }

    /** 批量删除已选记忆（同时清理附件文件），完成后退出多选并返回实际删除条数。 */
    fun deleteSelected(onResult: (Int) -> Unit = {}) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                ids.count { id ->
                    runCatching { memoryRepository.deleteById(id) }.isSuccess
                }
            }
            _selectedIds.value = emptySet()
            _selectionMode.value = false
            onResult(deleted)
        }
    }

    /** 批量收藏/取消收藏已选记忆；有变化时退出多选并回调实际变化条数。 */
    fun setFavoriteSelected(favorite: Boolean, onResult: (success: Boolean, updatedCount: Int) -> Unit = { _, _ -> }) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) {
            onResult(false, 0)
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { memoryRepository.setFavoriteForMemories(ids, favorite) }
            }
            val updated = result.getOrDefault(0)
            if (updated > 0) {
                _selectedIds.value = emptySet()
                _selectionMode.value = false
            }
            onResult(result.isSuccess, updated)
        }
    }

    /** 批量为已选记忆追加同一标签；全部已包含该标签时仍保留多选便于继续操作。 */
    fun addTagToSelected(rawTag: String, onResult: (success: Boolean, updatedCount: Int) -> Unit = { _, _ -> }) {
        val tag = TagOperations.normalizeTag(rawTag)
        val ids = _selectedIds.value.toList()
        if (tag == null || ids.isEmpty()) {
            onResult(false, 0)
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { memoryRepository.addTagToMemories(ids, tag) }
            }
            val updated = result.getOrDefault(0)
            if (updated > 0) {
                _selectedIds.value = emptySet()
                _selectionMode.value = false
            }
            onResult(result.isSuccess, updated)
        }
    }

    private fun updateFilters(filters: SearchFilters) {
        _filters.value = filters
        if (!hasActiveQuery()) {
            clearSearchResults()
            return
        }
        scheduleSearch(debounceMs = 120)
    }

    private fun clearSearchResults() {
        searchJob?.cancel()
        _results.value = emptyList()
        _hasSearched.value = false
        _selectionMode.value = false
        _selectedIds.value = emptySet()
    }

    private fun hasActiveQuery(): Boolean =
        _keyword.value.isNotBlank() || _filters.value.isActive

    private fun scheduleSearch(debounceMs: Long) {
        searchJob?.cancel()
        val keywordSnapshot = _keyword.value.trim()
        val filtersSnapshot = _filters.value
        val sortSnapshot = _sortOrder.value
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            val matched = withContext(Dispatchers.Default) {
                searchMemoriesUseCase(
                    memories = allMemories,
                    keyword = keywordSnapshot,
                    personIds = filtersSnapshot.personIds,
                    moodTags = filtersSnapshot.moodTags,
                    tags = filtersSnapshot.tags,
                    requireAttachments = filtersSnapshot.requireAttachments,
                    requireLocation = filtersSnapshot.requireLocation,
                    favoritesOnly = filtersSnapshot.favoritesOnly,
                    weatherCodes = filtersSnapshot.weatherCodes,
                    dateRange = SearchDateRangePolicy.rangeFor(filtersSnapshot.datePreset),
                    sortOrder = sortSnapshot
                )
            }
            // 条件在计算期间被修改时丢弃过期结果，避免短暂显示旧筛选的结果。
            if (_keyword.value.trim() == keywordSnapshot &&
                _filters.value == filtersSnapshot &&
                _sortOrder.value == sortSnapshot
            ) {
                _results.value = matched
                _hasSearched.value = true
                val visibleIds = matched.map { it.id.toString() }
                _selectedIds.value = SearchSelectionPolicy.prune(_selectedIds.value, visibleIds)
                if (visibleIds.isEmpty()) _selectionMode.value = false
            }
        }
    }
}
