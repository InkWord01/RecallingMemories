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

    private val _dailyReminderHour = MutableStateFlow(notificationSettingsService.dailyReminderHour)
    val dailyReminderHour: StateFlow<Int> = _dailyReminderHour.asStateFlow()

    private val _dailyReminderMinute = MutableStateFlow(notificationSettingsService.dailyReminderMinute)
    val dailyReminderMinute: StateFlow<Int> = _dailyReminderMinute.asStateFlow()

    private val _skipWhenRecorded = MutableStateFlow(
        notificationSettingsService.skipDailyReminderWhenRecorded
    )
    val skipWhenRecorded: StateFlow<Boolean> = _skipWhenRecorded.asStateFlow()

    private val _catchUpEnabled = MutableStateFlow(notificationSettingsService.catchUpReminderEnabled)
    val catchUpEnabled: StateFlow<Boolean> = _catchUpEnabled.asStateFlow()

    fun setOnThisDay(enabled: Boolean) {
        notificationSettingsService.setOnThisDay(enabled)
        _onThisDayEnabled.value = enabled
        if (enabled) workScheduler.scheduleDailyCheck() else workScheduler.cancelDailyCheck()
    }

    fun setDailyReminder(enabled: Boolean) {
        notificationSettingsService.setDailyReminder(enabled)
        _dailyReminderEnabled.value = enabled
        if (enabled) workScheduler.scheduleDailyReminder() else workScheduler.cancelDailyReminder()
    }

    fun setWeeklyDigest(enabled: Boolean) {
        notificationSettingsService.setWeeklyDigest(enabled)
        _weeklyDigestEnabled.value = enabled
        if (enabled) workScheduler.scheduleWeeklyDigest() else workScheduler.cancelWeeklyDigest()
    }

    /** 修改每日提醒时间：持久化并在提醒开启时立刻按新时间重排调度。 */
    fun setDailyReminderTime(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        notificationSettingsService.setDailyReminderTime(safeHour, safeMinute)
        _dailyReminderHour.value = safeHour
        _dailyReminderMinute.value = safeMinute
        if (_dailyReminderEnabled.value) {
            workScheduler.scheduleDailyReminder()
        }
        if (_catchUpEnabled.value) {
            workScheduler.scheduleCatchUpReminder()
        }
    }

    fun setSkipWhenRecorded(enabled: Boolean) {
        notificationSettingsService.setSkipDailyReminderWhenRecorded(enabled)
        _skipWhenRecorded.value = enabled
    }

    fun setCatchUpEnabled(enabled: Boolean) {
        notificationSettingsService.setCatchUpReminder(enabled)
        _catchUpEnabled.value = enabled
        if (enabled) workScheduler.scheduleCatchUpReminder() else workScheduler.cancelCatchUpReminder()
    }

    fun markPermissionRequested() {
        notificationSettingsService.markPermissionRequested()
    }

    fun wasPermissionRequested(): Boolean = notificationSettingsService.permissionRequestedBefore
}
