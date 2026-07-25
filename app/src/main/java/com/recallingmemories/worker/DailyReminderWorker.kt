package com.recallingmemories.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recallingmemories.service.NotificationService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * 每日记录提醒：在固定时段提醒用户记录当下。
 * 由 [com.recallingmemories.worker.WorkScheduler.scheduleDailyReminder] 周期调度，
 * 开关由 NotificationSettingsViewModel 持久化偏好控制。
 */
@HiltWorker
class DailyReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val notificationService: NotificationService
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            notificationService.showReminderNotification(
                title = "拾忆提醒",
                body = "今天有什么想记录的吗？打开拾忆，留住此刻的想法。"
            )
            Result.success()
        } catch (e: SecurityException) {
            // 通知权限被拒属不可重试的永久失败，不要无限 retry。
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
