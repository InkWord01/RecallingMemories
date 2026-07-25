package com.recallingmemories.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recallingmemories.service.NotificationService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * 每周回顾提醒：每周日提醒用户回顾本周记忆。
 * 由 [com.recallingmemories.worker.WorkScheduler.scheduleWeeklyDigest] 周期调度，
 * 开关由 NotificationSettingsViewModel 持久化偏好控制。
 */
@HiltWorker
class WeeklyDigestWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val notificationService: NotificationService
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            notificationService.showWeeklyDigestNotification(
                title = "本周回顾",
                body = "这周有哪些值得留下的瞬间？打开拾忆回顾一下吧。"
            )
            Result.success()
        } catch (e: SecurityException) {
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
