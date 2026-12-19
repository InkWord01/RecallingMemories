package com.recallingmemories.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.usecase.SearchMemoriesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject

enum class SearchDatePreset(val label: String) {
    ALL("全部时间"),
    LAST_7_DAYS("近 7 天"),
    LAST_30_DAYS("近 30 天"),
    THIS_YEAR("今年")
}

data class SearchFilters(
    val moodTag: String? = null,
    val personId: String? = null,
    val requireAttachments: Boolean = false,
    val requireLocation: Boolean = false,
    val datePreset: SearchDatePreset = SearchDatePreset.ALL
) {
    val activeCount: Int
        get() = listOf(
            moodTag != null,
            personId != null,
            requireAttachments,
            requireLocation,
            datePreset != SearchDatePreset.ALL
        ).count { it }

    val isActive: Boolean get() = activeCount > 0
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val searchMemoriesUseCase: SearchMemoriesUseCase
) : ViewModel() {

    private val _results = MutableStateFlow<List<Memory>>(emptyList())
    val results: StateFlow<List<Memory>> = _results.asStateFlow()

    /** 是否已经执行过搜索（关键词或筛选至少有一个条件）。 */
    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched.asStateFlow()

    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    /** 从全部记忆中提取的可选心情，避免用户看到空筛选项。 */
    private val _moodOptions = MutableStateFlow<List<String>>(emptyList())
    val moodOptions: StateFlow<List<String>> = _moodOptions.asStateFlow()

    /** 可筛选的人物列表（按 id 去重）。 */
    private val _peopleOptions = MutableStateFlow<List<Person>>(emptyList())
    val peopleOptions: StateFlow<List<Person>> = _peopleOptions.asStateFlow()

    private var allMemories: List<Memory> = emptyList()
    private var currentKeyword: String = ""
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
                // 数据变化时刷新当前条件的结果，避免新增/删除记忆后搜索列表过期。
                if (hasActiveQuery()) scheduleSearch(debounceMs = 0)
            }
        }
    }

    /**
     * 带防抖的关键词搜索：输入停止 300ms 后才真正过滤，避免每个按键都做全量计算。
     */
    fun search(keyword: String) {
        currentKeyword = keyword
        if (!hasActiveQuery()) {
            searchJob?.cancel()
            _results.value = emptyList()
            _hasSearched.value = false
            return
        }
        scheduleSearch(debounceMs = 300)
    }

    fun toggleMood(mood: String) {
        updateFilters(_filters.value.copy(moodTag = if (_filters.value.moodTag == mood) null else mood))
    }

    fun togglePerson(personId: String) {
        updateFilters(_filters.value.copy(personId = if (_filters.value.personId == personId) null else personId))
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

    fun clearFilters() {
        updateFilters(SearchFilters())
    }

    private fun updateFilters(filters: SearchFilters) {
        _filters.value = filters
        if (!hasActiveQuery()) {
            searchJob?.cancel()
            _results.value = emptyList()
            _hasSearched.value = false
            return
        }
        scheduleSearch(debounceMs = 120)
    }

    private fun hasActiveQuery(): Boolean =
        currentKeyword.isNotBlank() || _filters.value.isActive

    private fun scheduleSearch(debounceMs: Long) {
        searchJob?.cancel()
        val keywordSnapshot = currentKeyword.trim()
        val filtersSnapshot = _filters.value
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            val matched = withContext(Dispatchers.Default) {
                searchMemoriesUseCase(
                    memories = allMemories,
                    keyword = keywordSnapshot,
                    personIds = setOfNotNull(filtersSnapshot.personId),
                    moodTag = filtersSnapshot.moodTag,
                    requireAttachments = filtersSnapshot.requireAttachments,
                    requireLocation = filtersSnapshot.requireLocation,
                    dateRange = dateRangeFor(filtersSnapshot.datePreset)
                )
            }
            _results.value = matched
            _hasSearched.value = true
        }
    }

    private fun dateRangeFor(preset: SearchDatePreset): ClosedRange<Long>? {
        if (preset == SearchDatePreset.ALL) return null
        val now = Calendar.getInstance()
        val start = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            when (preset) {
                SearchDatePreset.LAST_7_DAYS -> add(Calendar.DAY_OF_YEAR, -6)
                SearchDatePreset.LAST_30_DAYS -> add(Calendar.DAY_OF_YEAR, -29)
                SearchDatePreset.THIS_YEAR -> {
                    set(Calendar.DAY_OF_YEAR, 1)
                }
                SearchDatePreset.ALL -> Unit
            }
        }
        val end = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis..end.timeInMillis
    }
}