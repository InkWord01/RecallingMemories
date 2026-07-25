package com.recallingmemories.ui.timeline

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MemoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val memoryRepository: MemoryRepository
) : ViewModel() {

    private val _memory = MutableStateFlow<Memory?>(null)
    val memory: StateFlow<Memory?> = _memory.asStateFlow()

    /** 编辑/删除操作完成后的结果事件，供 UI 一次性消费（如删除后返回）。 */
    private val _actionResult = MutableStateFlow<DetailAction?>(null)
    val actionResult: StateFlow<DetailAction?> = _actionResult.asStateFlow()

    fun loadMemory(memoryId: String) {
        viewModelScope.launch {
            val entity = memoryRepository.getByIdWithRelations(memoryId)
            entity?.let {
                _memory.value = MemoryMapper.toDomain(it)
            }
        }
    }

    /** 更新记忆的文本/标签/心情等字段（附件与人物关联不变）。 */
    fun updateMemory(updated: Memory) {
        viewModelScope.launch {
            memoryRepository.update(MemoryMapper.toEntity(updated))
            _memory.value = updated
            _actionResult.value = DetailAction.Updated
        }
    }

    /** 删除当前记忆（同时清理附件文件，见 MemoryRepository.deleteById）。 */
    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            memoryRepository.deleteById(memoryId)
            _actionResult.value = DetailAction.Deleted
        }
    }

    fun consumeActionResult() {
        _actionResult.value = null
    }

    sealed class DetailAction {
        data object Updated : DetailAction()
        data object Deleted : DetailAction()
    }
}
