package com.recallingmemories.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** 「我的」页汇总数据：收藏记忆数量，供「我的收藏」入口展示。 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    memoryRepository: MemoryRepository
) : ViewModel() {

    val favoriteCount: StateFlow<Int> = memoryRepository.getAll()
        .map { list -> list.count { it.isFavorite } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}