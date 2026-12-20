package com.recallingmemories

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.AutoBackupService
import com.recallingmemories.service.BackupService
import com.recallingmemories.domain.model.UpdateCheckState
import com.recallingmemories.service.NotificationService
import com.recallingmemories.service.NotificationSettingsService
import com.recallingmemories.service.UpdateChecker
import com.recallingmemories.service.UpdateSettingsService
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
import java.time.LocalDate
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), Configuration.Provider, ImageLoaderFactory {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var workScheduler: WorkScheduler

    @Inject
    lateinit var notificationSettingsService: NotificationSettingsService

    @Inject
    lateinit var backupService: BackupService

    @Inject
    lateinit var autoBackupService: AutoBackupService

    @Inject
    lateinit var widgetSnapshotPublisher: WidgetSnapshotPublisher

    @Inject
    lateinit var updateChecker: UpdateChecker

    @Inject
    lateinit var updateSettingsService: UpdateSettingsService

    @Inject
    lateinit var notificationService: NotificationService

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _restoreCompleted = MutableStateFlow(false)
    val restoreCompleted: StateFlow<Boolean> = _restoreCompleted.asStateFlow()

    /** 统一 Coil 图片缓存：内存上限 15% RAM、磁盘缓存 64MB，避免大图列表滚动时内存/磁盘无限增长。 */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .build()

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
        // 初始化首次使用日期，供「连续 3 天未记录」补记提醒在没有历史记录时起算。
        notificationSettingsService.getOrInitFirstUseDate(LocalDate.now())
        checkUpdateOnStartIfNeeded()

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

    /** 仅在用户开启「启动时检查更新」时访问 GitHub Releases；失败静默，不阻塞启动。 */
    private fun checkUpdateOnStartIfNeeded() {
        if (!updateSettingsService.checkOnStart) return
        appScope.launch {
            try {
                val state = updateChecker.checkForUpdate()
                if (state is UpdateCheckState.Available) {
                    val info = state.info
                    val code = info.versionCode
                    val shouldNotify = if (code != null) {
                        code > updateSettingsService.lastNotifiedVersionCode
                    } else {
                        info.versionName != updateSettingsService.lastNotifiedVersionName
                    }
                    if (shouldNotify) {
                        notificationService.showUpdateNotification(info.versionName, info.releaseNotes)
                        updateSettingsService.lastNotifiedVersionCode = code ?: updateSettingsService.lastNotifiedVersionCode
                        updateSettingsService.lastNotifiedVersionName = info.versionName
                    }
                }
            } catch (t: Throwable) {
                Log.w("App", "启动时检查更新失败", t)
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
            // 连续多日未记录补记提醒按偏好调度（默认关），与每日提醒共用设定时间。
            if (notificationSettingsService.catchUpReminderEnabled) {
                workScheduler.scheduleCatchUpReminder()
            }
            // 每日自动备份到指定文件夹（默认关，需用户选择目录并设置备份口令）。
            if (autoBackupService.isEnabled && autoBackupService.isConfigured) {
                workScheduler.scheduleAutoBackup()
            }
        } catch (t: Throwable) {
            Log.e("App", "调度后台任务失败", t)
        }
    }
}