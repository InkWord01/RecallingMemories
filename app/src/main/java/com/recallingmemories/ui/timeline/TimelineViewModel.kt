package com.recallingmemories.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.MemoryGroup
import com.recallingmemories.domain.usecase.TimelineGroupingUseCase
import com.recallingmemories.domain.usecase.TimelineInsights
import com.recallingmemories.domain.usecase.TimelineInsightsCalculator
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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

    private val _insights = MutableStateFlow(TimelineInsights())
    val insights: StateFlow<TimelineInsights> = _insights.asStateFlow()

    private val _selectedYear = MutableStateFlow(LocalDate.now().year)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(LocalDate.now().monthValue)
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    /** 日历热力点击某天后筛选的日期（1..31），null 表示查看整月。 */
    private val _selectedDay = MutableStateFlow<Int?>(null)
    val selectedDay: StateFlow<Int?> = _selectedDay.asStateFlow()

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
        _selectedDay.value = null
        filterMemories()
    }

    /** 点击日历中的某天：再次点击同一天取消筛选。 */
    fun selectDay(day: Int) {
        _selectedDay.value = if (_selectedDay.value == day) null else day
        filterMemories()
    }

    /** 清除按天筛选，恢复整月时间线。 */
    fun clearDayFilter() {
        if (_selectedDay.value != null) {
            _selectedDay.value = null
            filterMemories()
        }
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
        val selectedDay = _selectedDay.value
        val snapshot = _allMemories.value
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            // 过滤、统计、洞察与分组可能遍历大量记忆，放到 Default 线程避免阻塞主线程。
            val result = withContext(Dispatchers.Default) {
                val monthMemories = snapshot.filter { memory ->
                    val date = memory.createdLocalDate()
                    date.year == year && date.monthValue == month
                }
                val activeDays = monthMemories
                    .map { it.createdLocalDate().toEpochDay() }
                    .distinct()
                    .size
                val stats = TimelineStats(
                    monthCount = monthMemories.size,
                    activeDays = activeDays,
                    tagCount = monthMemories.flatMap { it.tags }.distinct().size
                )
                val visible = if (selectedDay == null) {
                    monthMemories
                } else {
                    monthMemories.filter { it.createdLocalDate().dayOfMonth == selectedDay }
                }
                val insights = TimelineInsightsCalculator.calculate(
                    memories = snapshot,
                    year = year,
                    month = month,
                    today = LocalDate.now()
                )
                Triple(timelineGroupingUseCase(visible), stats, insights)
            }
            // 用户快速连续翻月/切日时丢弃过期结果，避免显示错误月份或日期的内容。
            if (_selectedYear.value == year &&
                _selectedMonth.value == month &&
                _selectedDay.value == selectedDay
            ) {
                _selectedDay.value = if (result.second.monthCount == 0) null else selectedDay
                _groupedMemories.value = result.first
                _stats.value = result.second
                _insights.value = result.third
            }
        }
    }
}

private fun Memory.createdLocalDate(): LocalDate =
    Instant.ofEpochMilli(createdAt.time).atZone(ZoneId.systemDefault()).toLocalDate()