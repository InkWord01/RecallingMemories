package com.recallingmemories.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.MemoryGroup
import com.recallingmemories.domain.usecase.TimelineGroupingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TimelineViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val timelineGroupingUseCase: TimelineGroupingUseCase
) : ViewModel() {

    private val _groupedMemories = MutableStateFlow<List<MemoryGroup>>(emptyList())
    val groupedMemories: StateFlow<List<MemoryGroup>> = _groupedMemories.asStateFlow()

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                val memories = entities.map { MemoryMapper.toDomain(it) }
                _groupedMemories.value = timelineGroupingUseCase(memories)
            }
        }
    }
}
