package com.recallingmemories.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.SearchMemoriesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val searchMemoriesUseCase: SearchMemoriesUseCase
) : ViewModel() {

    private val _results = MutableStateFlow<List<Memory>>(emptyList())
    val results: StateFlow<List<Memory>> = _results.asStateFlow()

    private var allMemories: List<Memory> = emptyList()

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                allMemories = entities.map { MemoryMapper.toDomain(it) }
            }
        }
    }

    fun search(keyword: String) {
        if (keyword.isBlank()) {
            _results.value = emptyList()
            return
        }
        _results.value = searchMemoriesUseCase(allMemories, keyword = keyword)
    }
}
