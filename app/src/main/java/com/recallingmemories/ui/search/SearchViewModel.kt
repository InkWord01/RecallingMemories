package com.recallingmemories.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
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
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val searchMemoriesUseCase: SearchMemoriesUseCase
) : ViewModel() {

    private val _results = MutableStateFlow<List<Memory>>(emptyList())
    val results: StateFlow<List<Memory>> = _results.asStateFlow()

    /** 是否已输入关键词但尚未搜索（用于区分「未搜索」与「搜索无结果」两种空态） */
    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched.asStateFlow()

    private var allMemories: List<Memory> = emptyList()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                allMemories = withContext(Dispatchers.Default) {
                    entities.map { MemoryMapper.toDomain(it) }
                }
            }
        }
    }

    /**
     * 带防抖的搜索：输入停止 300ms 后才真正执行，避免每键一次都全量过滤。
     */
    fun search(keyword: String) {
        searchJob?.cancel()
        if (keyword.isBlank()) {
            _results.value = emptyList()
            _hasSearched.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            val matched = withContext(Dispatchers.Default) {
                searchMemoriesUseCase(allMemories, keyword = keyword.trim())
            }
            _results.value = matched
            _hasSearched.value = true
        }
    }
}
