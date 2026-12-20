package com.recallingmemories.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.domain.usecase.StorageBreakdown
import com.recallingmemories.domain.usecase.StoragePolicy
import com.recallingmemories.service.StorageService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StorageUiState(
    val loading: Boolean = true,
    val usage: StorageBreakdown = StorageBreakdown(),
    val cleaning: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class StorageSettingsViewModel @Inject constructor(
    private val storageService: StorageService
) : ViewModel() {

    private val _state = MutableStateFlow(StorageUiState())
    val state: StateFlow<StorageUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val usage = runCatching { storageService.scan() }.getOrDefault(StorageBreakdown())
            _state.value = _state.value.copy(loading = false, usage = usage)
        }
    }

    fun clearTempCache() = runClean { storageService.clearTempCache() }

    fun clearExports() = runClean { storageService.clearExports() }

    fun clearOrphanThumbnails() = runClean { storageService.clearOrphanThumbnails() }

    private fun runClean(action: suspend () -> Long) {
        if (_state.value.cleaning) return
        _state.value = _state.value.copy(cleaning = true, message = null)
        viewModelScope.launch {
            val result = runCatching { action() }
            val usage = runCatching { storageService.scan() }.getOrDefault(_state.value.usage)
            val message = result.fold(
                onSuccess = { freed ->
                    if (freed > 0L) "已释放 ${StoragePolicy.formatBytes(freed)}" else "没有可清理的内容"
                },
                onFailure = { "清理失败，请稍后重试" }
            )
            _state.value = _state.value.copy(
                loading = false,
                usage = usage,
                cleaning = false,
                message = message
            )
        }
    }

    fun consumeMessage() {
        _state.value = _state.value.copy(message = null)
    }
}