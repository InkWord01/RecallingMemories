package com.recallingmemories.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val DAILY_CHECK_WORK = "daily_check_work"
        private const val DAILY_REMINDER_WORK = "daily_reminder_work"
        private const val WEEKLY_DIGEST_WORK = "weekly_digest_work"
        /** 每日记录提醒的触发小时（21 点）。 */
        private const val REMINDER_HOUR = 21
    }

    fun scheduleDailyCheck() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        val dailyCheckWork = PeriodicWorkRequestBuilder<DailyCheckWorker>(
            1, TimeUnit.DAYS
        )
            .setConstraints(constraints)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_CHECK_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            dailyCheckWork
        )
    }

    fun cancelDailyCheck() {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_CHECK_WORK)
    }

    /**
     * 调度每日记录提醒（约 21 点）。PeriodicWork 最短 15 分钟、不保证精确时刻，
     * 这里把首次延迟到下一个 21 点，之后每 24 小时一次，近似即可。
     */
    fun scheduleDailyReminder() {
        val initialDelay = millisUntilNextHour(REMINDER_HOUR)

        val reminderWork = PeriodicWorkRequestBuilder<DailyReminderWorker>(
            1, TimeUnit.DAYS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            reminderWork
        )
    }

    fun cancelDailyReminder() {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_REMINDER_WORK)
    }

    /**
     * 调度每周回顾（每周日）。PeriodicWork 不保证精确，首次延迟到下一个周日，
     * 之后每 7 天一次。
     */
    fun scheduleWeeklyDigest() {
        val initialDelay = millisUntilNextSunday()

        val weeklyWork = PeriodicWorkRequestBuilder<WeeklyDigestWorker>(
            7, TimeUnit.DAYS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WEEKLY_DIGEST_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            weeklyWork
        )
    }

    fun cancelWeeklyDigest() {
        WorkManager.getInstance(context).cancelUniqueWork(WEEKLY_DIGEST_WORK)
    }

    /** 计算距离下一个周日 10 点的毫秒数。 */
    private fun millisUntilNextSunday(): Long {
        val now = java.util.Calendar.getInstance()
        val target = (now.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.SUNDAY)
            set(java.util.Calendar.HOUR_OF_DAY, 10)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(java.util.Calendar.WEEK_OF_YEAR, 1)
            }
        }
        return target.timeInMillis - now.timeInMillis
    }

    /** 计算距离下一个 [hour] 点的毫秒数（若已过则到次日该点）。 */
    private fun millisUntilNextHour(hour: Int): Long {
        val now = java.util.Calendar.getInstance()
        val target = (now.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(java.util.Calendar.DAY_OF_MONTH, 1)
            }
        }
        return target.timeInMillis - now.timeInMillis
    }
}