package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 通知偏好持久化。原 NotificationSettingsScreen 的三个开关仅存内存，离开页面即丢；
 * 这里用 SharedPreferences 持久化，并供 WorkScheduler/App 据此决定是否调度那年今日检查。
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

    fun setOnThisDay(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ON_THIS_DAY, enabled).apply()
    }

    fun setDailyReminder(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY, enabled).apply()
    }

    fun setWeeklyDigest(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WEEKLY, enabled).apply()
    }

    companion object {
        private const val KEY_ON_THIS_DAY = "notif_on_this_day"
        private const val KEY_DAILY = "notif_daily_reminder"
        private const val KEY_WEEKLY = "notif_weekly_digest"
    }
}
