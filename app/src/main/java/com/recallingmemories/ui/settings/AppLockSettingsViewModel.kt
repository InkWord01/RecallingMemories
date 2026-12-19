package com.recallingmemories.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.service.AppLockConfig
import com.recallingmemories.service.AppLockService
import com.recallingmemories.service.PasswordVerifyResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppLockSettingsViewModel @Inject constructor(
    private val appLockService: AppLockService
) : ViewModel() {

    val config: StateFlow<AppLockConfig> = appLockService.config
    val biometricAvailable: Boolean = appLockService.isBiometricAvailable()

    fun enableAppLock(password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(appLockService.enable(password))
        }
    }

    fun verifyPassword(password: String, onResult: (PasswordVerifyResult) -> Unit) {
        viewModelScope.launch {
            onResult(appLockService.verifyPassword(password))
        }
    }

    fun disableAppLock() {
        appLockService.disable()
    }

    fun changePassword(newPassword: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(appLockService.changePassword(newPassword))
        }
    }

    fun setBiometricEnabled(enabled: Boolean): Boolean =
        appLockService.setBiometricEnabled(enabled)

    fun setAutoLockDelay(delayMs: Long): Boolean =
        appLockService.setAutoLockDelay(delayMs)

    fun setHideRecentPreview(enabled: Boolean): Boolean =
        appLockService.setHideRecentPreview(enabled)
}