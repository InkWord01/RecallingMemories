package com.recallingmemories.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.usecase.RandomReviewPolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 桌面快捷方式 / 快捷设置磁贴「随机回忆」的选条逻辑。 */
@HiltViewModel
class RandomMemoryViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository
) : ViewModel() {

    private var picking = false
    private var lastPickedId: String? = null

    fun openRandom(onResult: (String?) -> Unit) {
        if (picking) return
        picking = true
        viewModelScope.launch {
            val randomId = runCatching {
                val ids = memoryRepository.getAll().first().map { it.id }
                RandomReviewPolicy.pick(ids, lastPickedId)
            }.getOrNull()
            if (randomId != null) lastPickedId = randomId
            picking = false
            onResult(randomId)
        }
    }
}
