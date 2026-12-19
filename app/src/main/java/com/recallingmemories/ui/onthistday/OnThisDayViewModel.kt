package com.recallingmemories.ui.onthistday

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.OnThisDayUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class OnThisDayGroup(
    val year: Int,
    val memories: List<Memory>
)

@HiltViewModel
class OnThisDayViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val onThisDayUseCase: OnThisDayUseCase
) : ViewModel() {

    private val _groups = MutableStateFlow<List<OnThisDayGroup>>(emptyList())
    val groups: StateFlow<List<OnThisDayGroup>> = _groups.asStateFlow()

    private val _todayMatchCount = MutableStateFlow(0)
    val todayMatchCount: StateFlow<Int> = _todayMatchCount.asStateFlow()

    init {
        loadMemories()
    }

    private fun loadMemories() {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                val (matches, groupedByYear) = withContext(Dispatchers.Default) {
                    val memories = entities.map { MemoryMapper.toDomain(it) }
                    val matched = onThisDayUseCase(memories)
                    val groups = matched.groupBy { memory ->
                        val cal = java.util.Calendar.getInstance().apply { time = memory.createdAt }
                        cal.get(java.util.Calendar.YEAR)
                    }.map { (year, yearMemories) ->
                        OnThisDayGroup(
                            year = year,
                            memories = yearMemories.sortedByDescending { it.createdAt }
                        )
                    }.sortedByDescending { it.year }
                    matched to groups
                }
                _todayMatchCount.value = matches.size
                _groups.value = groupedByYear
            }
        }
    }
}