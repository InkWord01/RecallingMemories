package com.recallingmemories.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recallingmemories.service.AutoBackupService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** 每日自动备份 Worker：仅在用户开启且已配置文件夹与口令时执行。 */
@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val autoBackupService: AutoBackupService
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!autoBackupService.isEnabled) return Result.success()
        if (!autoBackupService.isConfigured) return Result.success()
        val outcome = autoBackupService.backupNow()
        return if (outcome.success || !outcome.retryable) Result.success() else Result.retry()
    }
}