package com.recallingmemories.ui.settings

import androidx.lifecycle.ViewModel
import com.recallingmemories.service.NotificationSettingsService
import com.recallingmemories.worker.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(
    private val notificationSettingsService: NotificationSettingsService,
    private val workScheduler: WorkScheduler
) : ViewModel() {

    private val _onThisDayEnabled = MutableStateFlow(notificationSettingsService.onThisDayEnabled)
    val onThisDayEnabled: StateFlow<Boolean> = _onThisDayEnabled.asStateFlow()

    private val _dailyReminderEnabled = MutableStateFlow(notificationSettingsService.dailyReminderEnabled)
    val dailyReminderEnabled: StateFlow<Boolean> = _dailyReminderEnabled.asStateFlow()

    private val _weeklyDigestEnabled = MutableStateFlow(notificationSettingsService.weeklyDigestEnabled)
    val weeklyDigestEnabled: StateFlow<Boolean> = _weeklyDigestEnabled.asStateFlow()

    fun setOnThisDay(enabled: Boolean) {
        notificationSettingsService.setOnThisDay(enabled)
        _onThisDayEnabled.value = enabled
        // 那年今日提醒由 WorkManager 每日周期任务承担：开则调度，关则取消。
        if (enabled) workScheduler.scheduleDailyCheck() else workScheduler.cancelDailyCheck()
    }

    fun setDailyReminder(enabled: Boolean) {
        notificationSettingsService.setDailyReminder(enabled)
        _dailyReminderEnabled.value = enabled
        // 每日记录提醒尚未实现具体调度，先持久化偏好，后续接入。
    }

    fun setWeeklyDigest(enabled: Boolean) {
        notificationSettingsService.setWeeklyDigest(enabled)
        _weeklyDigestEnabled.value = enabled
        // 每周回顾尚未实现具体调度，先持久化偏好，后续接入。
    }
}
