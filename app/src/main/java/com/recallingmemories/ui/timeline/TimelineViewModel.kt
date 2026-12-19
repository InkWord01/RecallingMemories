package com.recallingmemories.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.MemoryGroup
import com.recallingmemories.domain.usecase.TimelineGroupingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject

data class TimelineStats(
    val monthCount: Int = 0,
    val activeDays: Int = 0,
    val tagCount: Int = 0
)

@HiltViewModel
class TimelineViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val timelineGroupingUseCase: TimelineGroupingUseCase
) : ViewModel() {

    private val _groupedMemories = MutableStateFlow<List<MemoryGroup>>(emptyList())
    val groupedMemories: StateFlow<List<MemoryGroup>> = _groupedMemories.asStateFlow()

    private val _stats = MutableStateFlow(TimelineStats())
    val stats: StateFlow<TimelineStats> = _stats.asStateFlow()

    private val _selectedYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH) + 1)
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _allMemories = MutableStateFlow<List<Memory>>(emptyList())
    val allMemories: StateFlow<List<Memory>> = _allMemories.asStateFlow()

    // 详情 sheet 选中的记忆 id（而非整个 Memory 对象）。VM 跨配置变更存活，
    // 旋转后 sheet 仍能恢复；原实现用 remember { mutableStateOf } 旋转即丢。
    private val _selectedMemoryId = MutableStateFlow<String?>(null)
    val selectedMemory: StateFlow<Memory?> = combine(_allMemories, _selectedMemoryId) { all, id ->
        id?.let { target -> all.firstOrNull { it.id.toString() == target } }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var filterJob: Job? = null

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                val memories = withContext(Dispatchers.Default) {
                    entities.map { MemoryMapper.toDomain(it) }
                }
                _allMemories.value = memories
                filterMemories()
            }
        }
    }

    fun setMonth(year: Int, month: Int) {
        _selectedYear.value = year
        _selectedMonth.value = month
        filterMemories()
    }

    /** 选中/清除详情 sheet 的记忆。传 null 关闭 sheet。 */
    fun selectMemory(memory: Memory?) {
        _selectedMemoryId.value = memory?.id?.toString()
    }

    /** 删除指定记忆（同时清理附件文件，见 MemoryRepository.deleteById）。 */
    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            memoryRepository.deleteById(memoryId)
            _selectedMemoryId.value = null
        }
    }

    private fun filterMemories() {
        val year = _selectedYear.value
        val month = _selectedMonth.value
        val snapshot = _allMemories.value
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            // 过滤、统计与分组可能遍历大量记忆，放到 Default 线程避免阻塞主线程。
            val result = withContext(Dispatchers.Default) {
                val calendar = Calendar.getInstance()
                val filtered = snapshot.filter { memory ->
                    calendar.time = memory.createdAt
                    calendar.get(Calendar.YEAR) == year && (calendar.get(Calendar.MONTH) + 1) == month
                }
                val activeDays = filtered.map { memory ->
                    calendar.time = memory.createdAt
                    Triple(
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.DAY_OF_YEAR),
                        calendar.get(Calendar.MONTH)
                    )
                }.distinct().size
                val stats = TimelineStats(
                    monthCount = filtered.size,
                    activeDays = activeDays,
                    tagCount = filtered.flatMap { it.tags }.distinct().size
                )
                timelineGroupingUseCase(filtered) to stats
            }
            // 用户快速连续翻月时丢弃过期结果，避免显示错误月份的内容。
            if (_selectedYear.value == year && _selectedMonth.value == month) {
                _groupedMemories.value = result.first
                _stats.value = result.second
            }
        }
    }
}