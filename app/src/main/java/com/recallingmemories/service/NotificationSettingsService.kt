package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 通知偏好持久化：开关、每日提醒时间、已记录跳过、补记提醒与权限申请标记。
 * 所有状态写入 SharedPreferences，重启后由 App 与 WorkScheduler 按此恢复调度。
 */
@Singleton
class NotificationSettingsService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("recalling_memories_prefs", Context.MODE_PRIVATE)
    }

    val onThisDayEnabled: Boolean
        get() = prefs.getBoolean(KEY_ON_THIS_DAY, true)

    val dailyReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_DAILY, false)

    val weeklyDigestEnabled: Boolean
        get() = prefs.getBoolean(KEY_WEEKLY, false)

    /** 每日提醒小时（24 小时制），默认 21 点。 */
    val dailyReminderHour: Int
        get() = prefs.getInt(KEY_DAILY_HOUR, DEFAULT_DAILY_HOUR).coerceIn(0, 23)

    /** 每日提醒分钟，默认 0 分。 */
    val dailyReminderMinute: Int
        get() = prefs.getInt(KEY_DAILY_MINUTE, DEFAULT_DAILY_MINUTE).coerceIn(0, 59)

    /** 当天已写过记忆时跳过每日提醒，默认开启。 */
    val skipDailyReminderWhenRecorded: Boolean
        get() = prefs.getBoolean(KEY_SKIP_WHEN_RECORDED, true)

    /** 连续 3 天未记录补记提醒，默认关闭。 */
    val catchUpReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_CATCH_UP, false)

    fun setOnThisDay(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ON_THIS_DAY, enabled).apply()
    }

    fun setDailyReminder(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY, enabled).apply()
    }

    fun setWeeklyDigest(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WEEKLY, enabled).apply()
    }

    fun setDailyReminderTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_DAILY_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_DAILY_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun setSkipDailyReminderWhenRecorded(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SKIP_WHEN_RECORDED, enabled).apply()
    }

    fun setCatchUpReminder(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CATCH_UP, enabled).apply()
    }

    /** 记录是否已经主动弹出过系统通知权限申请框，用于区分「可申请」与「永久拒绝」。 */
    val permissionRequestedBefore: Boolean
        get() = prefs.getBoolean(KEY_PERMISSION_REQUESTED, false)

    fun markPermissionRequested() {
        prefs.edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
    }

    /** 首次使用日期：无记录时补记提醒的起算点，首次读取时写入当天。 */
    fun getOrInitFirstUseDate(today: LocalDate): LocalDate {
        val stored = prefs.getString(KEY_FIRST_USE_DATE, null)
        if (!stored.isNullOrBlank()) {
            runCatching { return LocalDate.parse(stored) }
        }
        prefs.edit().putString(KEY_FIRST_USE_DATE, today.toString()).apply()
        return today
    }

    val lastCatchUpDate: LocalDate?
        get() = prefs.getString(KEY_LAST_CATCH_UP_DATE, null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun setLastCatchUpDate(date: LocalDate) {
        prefs.edit().putString(KEY_LAST_CATCH_UP_DATE, date.toString()).apply()
    }

    companion object {
        const val DEFAULT_DAILY_HOUR = 21
        const val DEFAULT_DAILY_MINUTE = 0
        private const val KEY_ON_THIS_DAY = "notif_on_this_day"
        private const val KEY_DAILY = "notif_daily_reminder"
        private const val KEY_WEEKLY = "notif_weekly_digest"
        private const val KEY_DAILY_HOUR = "notif_daily_hour"
        private const val KEY_DAILY_MINUTE = "notif_daily_minute"
        private const val KEY_SKIP_WHEN_RECORDED = "notif_skip_when_recorded"
        private const val KEY_CATCH_UP = "notif_catch_up"
        private const val KEY_PERMISSION_REQUESTED = "notif_permission_requested"
        private const val KEY_FIRST_USE_DATE = "notif_first_use_date"
        private const val KEY_LAST_CATCH_UP_DATE = "notif_last_catch_up_date"
    }
}
