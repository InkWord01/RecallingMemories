package com.recallingmemories.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.model.DailyPromptProvider
import com.recallingmemories.domain.usecase.ReminderPolicy
import com.recallingmemories.service.NotificationService
import com.recallingmemories.service.NotificationSettingsService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/**
 * 每日记录提醒：按用户设置的时/分提醒记录当下。
 * 支持「当天已记录则跳过」；开关/时间偏好由 NotificationSettingsService 持久化。
 */
@HiltWorker
class DailyReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val notificationService: NotificationService,
    private val notificationSettingsService: NotificationSettingsService,
    private val memoryRepository: MemoryRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            if (!notificationSettingsService.dailyReminderEnabled) return Result.success()

            if (notificationSettingsService.skipDailyReminderWhenRecorded) {
                val today = LocalDate.now(ZoneId.systemDefault())
                val timestamps = memoryRepository.getAll().first().map { it.createdAt }
                if (ReminderPolicy.shouldSkipDailyReminder(
                        hasRecordedToday = ReminderPolicy.hasRecordedOnDate(timestamps, today),
                        skipWhenRecorded = true
                    )
                ) {
                    return Result.success()
                }
            }

            // 通知文案带上当天问题，点击后记录页自动带入「今日复盘」模板。
            val prompt = DailyPromptProvider.promptForDate(LocalDate.now())
            notificationService.showReminderNotification(
                title = "今日一问 · 拾忆",
                body = prompt.question,
                templateId = DailyPromptProvider.TEMPLATE_DAILY_REVIEW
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
