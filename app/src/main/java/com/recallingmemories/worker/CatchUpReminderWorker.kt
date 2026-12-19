package com.recallingmemories.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.usecase.ReminderPolicy
import com.recallingmemories.service.NotificationService
import com.recallingmemories.service.NotificationSettingsService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 连续 3 天未记录的补记提醒：每天按每日提醒时间检查一次，
 * 满足条件且当天未提醒过时发送一次，点击打开记录页的今日复盘模板。
 */
@HiltWorker
class CatchUpReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val notificationService: NotificationService,
    private val notificationSettingsService: NotificationSettingsService,
    private val memoryRepository: MemoryRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            if (!notificationSettingsService.catchUpReminderEnabled) return Result.success()

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val entities = memoryRepository.getAll().first()
            val lastRecordDate = entities.maxOfOrNull { it.createdAt }
                ?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            val firstUseDate = notificationSettingsService.getOrInitFirstUseDate(today)
            val lastCatchUpDate = notificationSettingsService.lastCatchUpDate

            if (ReminderPolicy.shouldSendCatchUp(
                    lastRecordDate = lastRecordDate,
                    firstUseDate = firstUseDate,
                    today = today,
                    lastCatchUpDate = lastCatchUpDate
                )
            ) {
                notificationService.showCatchUpNotification(
                    title = "好久没记录了 · 拾忆",
                    body = "已经连续 3 天没有留下记忆，今天花一分钟记下此刻吧。"
                )
                notificationSettingsService.setLastCatchUpDate(today)
            }
            Result.success()
        } catch (e: SecurityException) {
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
