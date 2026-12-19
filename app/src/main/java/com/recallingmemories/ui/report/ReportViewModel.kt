package com.recallingmemories.ui.report

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.MemoryReport
import com.recallingmemories.domain.model.ReportPeriodType
import com.recallingmemories.domain.usecase.MemoryReportCalculator
import com.recallingmemories.service.ReportCardRenderer
import com.recallingmemories.service.ReportPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** 空状态里“查看最近有记录的报告”的目标周期。 */
data class ReportPeriodChoice(
    val periodType: ReportPeriodType,
    val year: Int,
    val month: Int?
)

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val now = LocalDate.now()

    private val _periodType = MutableStateFlow(ReportPeriodType.MONTH)
    val periodType: StateFlow<ReportPeriodType> = _periodType.asStateFlow()

    private val _selectedYear = MutableStateFlow(
        savedStateHandle.get<Int>("year") ?: now.year
    )
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(
        (savedStateHandle.get<Int>("month") ?: now.monthValue).coerceIn(1, 12)
    )
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _report = MutableStateFlow<MemoryReport?>(null)
    val report: StateFlow<MemoryReport?> = _report.asStateFlow()

    private val _latestMonthPeriod = MutableStateFlow<ReportPeriodChoice?>(null)
    val latestMonthPeriod: StateFlow<ReportPeriodChoice?> = _latestMonthPeriod.asStateFlow()

    private val _latestYearPeriod = MutableStateFlow<ReportPeriodChoice?>(null)
    val latestYearPeriod: StateFlow<ReportPeriodChoice?> = _latestYearPeriod.asStateFlow()

    private var reportJob: Job? = null
    private var renderJob: Job? = null
    private var allMemories: List<Memory> = emptyList()

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                val memories = withContext(Dispatchers.Default) {
                    entities.map { MemoryMapper.toDomain(it) }
                }
                allMemories = memories
                val latestDate = memories.maxByOrNull { it.createdAt.time }?.let { memory ->
                    Instant.ofEpochMilli(memory.createdAt.time)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                }
                _latestMonthPeriod.value = latestDate?.let {
                    ReportPeriodChoice(ReportPeriodType.MONTH, it.year, it.monthValue)
                }
                _latestYearPeriod.value = latestDate?.let {
                    ReportPeriodChoice(ReportPeriodType.YEAR, it.year, null)
                }
                _loaded.value = true
                recompute()
            }
        }
    }

    fun setPeriodType(type: ReportPeriodType) {
        if (_periodType.value == type) return
        _periodType.value = type
        recompute()
    }

    fun previousPeriod() {
        if (_periodType.value == ReportPeriodType.YEAR) {
            _selectedYear.value = _selectedYear.value - 1
        } else if (_selectedMonth.value == 1) {
            _selectedYear.value = _selectedYear.value - 1
            _selectedMonth.value = 12
        } else {
            _selectedMonth.value = _selectedMonth.value - 1
        }
        recompute()
    }

    fun nextPeriod() {
        if (!canGoNext()) return
        if (_periodType.value == ReportPeriodType.YEAR) {
            _selectedYear.value = _selectedYear.value + 1
        } else if (_selectedMonth.value == 12) {
            _selectedYear.value = _selectedYear.value + 1
            _selectedMonth.value = 1
        } else {
            _selectedMonth.value = _selectedMonth.value + 1
        }
        recompute()
    }

    fun goCurrent() {
        _selectedYear.value = now.year
        _selectedMonth.value = now.monthValue
        recompute()
    }

    /** 跳到当前报告类型下最近有记录的周期（用于空状态一键返回）。 */
    fun jumpToLatest() {
        val target = if (_periodType.value == ReportPeriodType.YEAR) {
            _latestYearPeriod.value
        } else {
            _latestMonthPeriod.value
        } ?: return
        _selectedYear.value = target.year
        if (target.month != null) _selectedMonth.value = target.month
        recompute()
    }

    fun canGoNext(): Boolean = when (_periodType.value) {
        ReportPeriodType.YEAR -> _selectedYear.value < now.year
        ReportPeriodType.MONTH ->
            _selectedYear.value < now.year ||
                (_selectedYear.value == now.year && _selectedMonth.value < now.monthValue)
    }

    fun isCurrentPeriod(): Boolean = when (_periodType.value) {
        ReportPeriodType.YEAR -> _selectedYear.value == now.year
        ReportPeriodType.MONTH ->
            _selectedYear.value == now.year && _selectedMonth.value == now.monthValue
    }

    /**
     * 在 Dispatchers.Default 生成 1080px 宽长图，回调在主线程。
     * 报告为空或生成失败时返回 null。
     */
    fun renderReport(palette: ReportPalette, onResult: (ByteArray?) -> Unit) {
        val snapshot = _report.value
        if (snapshot == null || snapshot.isEmpty) {
            onResult(null)
            return
        }
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            val image = try {
                withContext(Dispatchers.Default) {
                    ReportCardRenderer.render(snapshot, palette)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            onResult(image)
        }
    }

    private fun recompute() {
        val snapshot = allMemories
        val type = _periodType.value
        val year = _selectedYear.value
        val month = _selectedMonth.value
        reportJob?.cancel()
        _report.value = null
        reportJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                MemoryReportCalculator.calculate(
                    memories = snapshot,
                    periodType = type,
                    year = year,
                    month = if (type == ReportPeriodType.MONTH) month else null
                )
            }
            // 快速切换周期/类型时丢弃过期结果，避免报告与标题不一致。
            if (_periodType.value == type &&
                _selectedYear.value == year &&
                _selectedMonth.value == month
            ) {
                _report.value = result
            }
        }
    }
}