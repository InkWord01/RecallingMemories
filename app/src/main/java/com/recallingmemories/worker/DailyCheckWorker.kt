package com.recallingmemories.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.data.repository.PersonRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.usecase.BirthdayPerson
import com.recallingmemories.domain.usecase.BirthdayPolicy
import com.recallingmemories.domain.usecase.OnThisDayUseCase
import com.recallingmemories.service.NotificationService
import com.recallingmemories.service.WidgetSnapshotPublisher
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId

@HiltWorker
class DailyCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val memoryRepository: MemoryRepository,
    private val personRepository: PersonRepository,
    private val onThisDayUseCase: OnThisDayUseCase,
    private val notificationService: NotificationService,
    private val widgetSnapshotPublisher: WidgetSnapshotPublisher
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            // 先刷新桌面小组件快照（失败不影响通知主流程）。
            try {
                widgetSnapshotPublisher.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            checkOnThisDayMemories()
            checkTodayBirthdays()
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
            val body = if (yearsAgo > 0) {
                "你在 $yearsAgo 年前的今天记录了一段回忆"
            } else {
                "你在今天记录了一段回忆"
            }

            notificationService.showOnThisDayNotification(
                memoryId = latestMemory.id.toString(),
                title = "那年今日",
                body = body
            )
        }
    }

    private suspend fun checkTodayBirthdays() {
        val people = personRepository.getAll().first()
        val celebrants = BirthdayPolicy.todayCelebrants(
            people.map { BirthdayPerson(it.id, it.name, it.birthday) },
            LocalDate.now()
        )
        val body = BirthdayPolicy.notificationBody(celebrants) ?: return
        notificationService.showBirthdayNotification(
            title = "生日提醒",
            body = body
        )
    }

    private fun calculateYearsAgo(memoryTime: Long): Int {
        val zone = ZoneId.systemDefault()
        val memoryDate = Instant.ofEpochMilli(memoryTime).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).toLocalDate()
        return Period.between(memoryDate, today).years.coerceAtLeast(0)
    }
}