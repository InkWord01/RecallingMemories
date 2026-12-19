package com.recallingmemories.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.domain.model.UpdateCheckState
import com.recallingmemories.service.UpdateChecker
import com.recallingmemories.service.UpdateSettingsService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AboutViewModel @Inject constructor(
    private val updateChecker: UpdateChecker,
    private val updateSettingsService: UpdateSettingsService
) : ViewModel() {

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val _checkOnStart = MutableStateFlow(updateSettingsService.checkOnStart)
    val checkOnStart: StateFlow<Boolean> = _checkOnStart.asStateFlow()

    fun checkForUpdate() {
        if (_updateState.value is UpdateCheckState.Checking) return
        _updateState.value = UpdateCheckState.Checking
        viewModelScope.launch {
            _updateState.value = updateChecker.checkForUpdate()
        }
    }

    fun setCheckOnStart(enabled: Boolean) {
        updateSettingsService.checkOnStart = enabled
        _checkOnStart.value = enabled
    }
}
