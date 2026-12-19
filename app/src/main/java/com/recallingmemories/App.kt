package com.recallingmemories

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.BackupService
import com.recallingmemories.service.NotificationSettingsService
import com.recallingmemories.service.WidgetSnapshotPublisher
import com.recallingmemories.ui.theme.ThemeManager
import com.recallingmemories.worker.WorkScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var workScheduler: WorkScheduler

    @Inject
    lateinit var notificationSettingsService: NotificationSettingsService

    @Inject
    lateinit var backupService: BackupService

    @Inject
    lateinit var widgetSnapshotPublisher: WidgetSnapshotPublisher

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _restoreCompleted = MutableStateFlow(false)
    val restoreCompleted: StateFlow<Boolean> = _restoreCompleted.asStateFlow()

    // 缓存 Configuration，避免每次 getter 访问都重建（原 get() 每次新建 Configuration）。
    override val workManagerConfiguration: Configuration by lazy {
        Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // 必须先初始化附件目录，后续备份恢复/附件操作才能拿到根目录。
        AttachmentStore.init(this)
        ThemeManager.init(this)

        // 待恢复备份的替换涉及数据库/附件文件复制与校验，放到 IO 线程执行；
        // MainActivity 通过 SplashScreen 等待 restoreCompleted 后再渲染内容，
        // 避免 Room 在恢复完成前被打开，也避免阻塞主线程导致 ANR。
        appScope.launch {
            try {
                backupService.applyPendingRestoreIfAny()
            } catch (t: Throwable) {
                Log.e("App", "处理待恢复备份异常", t)
            } finally {
                _restoreCompleted.value = true
                scheduleWorkersSafely()
                // 启动后按「那年今日」规则刷新桌面小组件快照（恢复备份后也同步更新）。
                appScope.launch {
                    try {
                        widgetSnapshotPublisher.refresh()
                    } catch (t: Throwable) {
                        Log.w("App", "刷新小组件快照失败", t)
                    }
                }
            }
        }
    }

    private fun scheduleWorkersSafely() {
        try {
            // 仅当用户开启了「那年今日提醒」（默认开）才调度每日检查；关掉时不再静默重新调度。
            if (notificationSettingsService.onThisDayEnabled) {
                workScheduler.scheduleDailyCheck()
            }
            // 每日记录提醒按偏好调度（默认关）。
            if (notificationSettingsService.dailyReminderEnabled) {
                workScheduler.scheduleDailyReminder()
            }
            // 每周回顾按偏好调度（默认关）。
            if (notificationSettingsService.weeklyDigestEnabled) {
                workScheduler.scheduleWeeklyDigest()
            }
        } catch (t: Throwable) {
            Log.e("App", "调度后台任务失败", t)
        }
    }
}