package com.recallingmemories.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.usecase.ProfileMemorySummary
import com.recallingmemories.domain.usecase.ProfileSummaryPolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** 「我的」页汇总数据：回忆概览统计与收藏数量。 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    memoryRepository: MemoryRepository
) : ViewModel() {

    val summary: StateFlow<ProfileMemorySummary> = memoryRepository.getAll()
        .map { rows ->
            ProfileSummaryPolicy.calculate(rows.map { MemoryMapper.toDomain(it) })
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ProfileMemorySummary()
        )
}