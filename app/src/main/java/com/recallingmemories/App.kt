package com.recallingmemories

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.amap.api.location.AMapLocationClient
import com.amap.api.maps.MapsInitializer
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.NotificationSettingsService
import com.recallingmemories.ui.theme.ThemeManager
import com.recallingmemories.worker.WorkScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var workScheduler: WorkScheduler

    @Inject
    lateinit var notificationSettingsService: NotificationSettingsService

    // 缓存 Configuration，避免每次 getter 访问都重建（原 get() 每次新建 Configuration）。
    override val workManagerConfiguration: Configuration by lazy {
        Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // 高德 SDK 隐私合规：3dmap 的地图与定位能力都要求在任何功能调用前
        // 先 updatePrivacyShow + updatePrivacyAgree，否则定位/地图初始化会直接失败。
        // 应用内已在引导页之外无独立隐私弹窗，故默认同意合规。
        MapsInitializer.updatePrivacyShow(this, true, true)
        MapsInitializer.updatePrivacyAgree(this, true)
        AMapLocationClient.updatePrivacyShow(this, true, true)
        AMapLocationClient.updatePrivacyAgree(this, true)

        AttachmentStore.init(this)
        ThemeManager.init(this)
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
    }
}
