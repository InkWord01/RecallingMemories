package com.recallingmemories.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.usecase.OnThisDayUseCase
import com.recallingmemories.service.NotificationService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class DailyCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val memoryRepository: MemoryRepository,
    private val onThisDayUseCase: OnThisDayUseCase,
    private val notificationService: NotificationService
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            checkOnThisDayMemories()
            Result.success()
        } catch (e: SecurityException) {
            // 通知权限被拒（API 33+ 未授 POST_NOTIFICATIONS）属不可重试的永久失败，
            // 不要 Result.retry()，否则 WorkManager 会无限重试。
            Result.success()
        } catch (e: Exception) {
            // 仅对可能的瞬时异常重试；重试上限由 WorkManager 默认策略兜底。
            Result.retry()
        }
    }

    private suspend fun checkOnThisDayMemories() {
        // 只取一次最新数据后即返回，避免 collect 永久挂起导致 Worker 超时。
        val entityList = memoryRepository.getAllWithRelations().first()
        val memories = entityList.map { MemoryMapper.toDomain(it) }
        val matches = onThisDayUseCase(memories)

        if (matches.isNotEmpty()) {
            val latestMemory = matches.first()
            val yearsAgo = calculateYearsAgo(latestMemory.createdAt.time)

            notificationService.showOnThisDayNotification(
                memoryId = latestMemory.id.toString(),
                title = "那年今日",
                body = "你在 $yearsAgo 年前的今天记录了一段回忆"
            )
        }
    }

    private fun calculateYearsAgo(memoryTime: Long): Int {
        val now = System.currentTimeMillis()
        val diffMillis = now - memoryTime
        val diffYears = diffMillis / (365.25 * 24 * 60 * 60 * 1000)
        return diffYears.toInt()
    }
}