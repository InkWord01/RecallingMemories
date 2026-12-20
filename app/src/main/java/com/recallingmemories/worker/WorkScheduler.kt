package com.recallingmemories.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.recallingmemories.domain.usecase.ReminderPolicy
import com.recallingmemories.service.AutoBackupService
import com.recallingmemories.service.NotificationSettingsService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationSettingsService: NotificationSettingsService,
    private val autoBackupService: AutoBackupService
) {
    companion object {
        private const val DAILY_CHECK_WORK = "daily_check_work"
        private const val DAILY_REMINDER_WORK = "daily_reminder_work"
        private const val WEEKLY_DIGEST_WORK = "weekly_digest_work"
        private const val CATCH_UP_REMINDER_WORK = "catch_up_reminder_work"
        private const val AUTO_BACKUP_WORK = "auto_backup_work"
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
     * 调度每日记录提醒：按用户自定义的时/分计算下次触发延迟。
     * PeriodicWork 最短 15 分钟、不保证精确时刻；使用 CANCEL_AND_REENQUEUE
     * 确保修改时间后立即按新时间重排，重启/下次启动也按持久化时间恢复。
     */
    fun scheduleDailyReminder() {
        val hour = notificationSettingsService.dailyReminderHour
        val minute = notificationSettingsService.dailyReminderMinute
        val initialDelay = ReminderPolicy.millisUntilNext(
            nowMillis = System.currentTimeMillis(),
            hour = hour,
            minute = minute
        )

        val reminderWork = PeriodicWorkRequestBuilder<DailyReminderWorker>(
            1, TimeUnit.DAYS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            reminderWork
        )
    }

    fun cancelDailyReminder() {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_REMINDER_WORK)
    }

    /**
     * 调度连续未记录补记提醒：每天在每日提醒设定时间检查一次，
     * 是否真正发送由 CatchUpReminderWorker 根据最近记录日期与当日去重决定。
     */
    fun scheduleCatchUpReminder() {
        val initialDelay = ReminderPolicy.millisUntilNext(
            nowMillis = System.currentTimeMillis(),
            hour = notificationSettingsService.dailyReminderHour,
            minute = notificationSettingsService.dailyReminderMinute
        )
        val catchUpWork = PeriodicWorkRequestBuilder<CatchUpReminderWorker>(
            1, TimeUnit.DAYS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            CATCH_UP_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            catchUpWork
        )
    }

    fun cancelCatchUpReminder() {
        WorkManager.getInstance(context).cancelUniqueWork(CATCH_UP_REMINDER_WORK)
    }

    /**
     * 每日自动备份到用户选择的文件夹。首次约 1 小时后执行，之后每 24 小时一次；
     * 用户刚开启时用 CANCEL_AND_REENQUEUE 立即重排，App 启动恢复时保持已有队列不动。
     */
    fun scheduleAutoBackup(forceReschedule: Boolean = false) {
        if (!autoBackupService.isEnabled || !autoBackupService.isConfigured) {
            cancelAutoBackup()
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()
        val work = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            1, TimeUnit.DAYS
        )
            .setConstraints(constraints)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            AUTO_BACKUP_WORK,
            if (forceReschedule) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
            else ExistingPeriodicWorkPolicy.KEEP,
            work
        )
    }

    fun cancelAutoBackup() {
        WorkManager.getInstance(context).cancelUniqueWork(AUTO_BACKUP_WORK)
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
            ExistingPeriodicWorkPolicy.KEEP,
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
}
