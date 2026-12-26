package com.recallingmemories.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.recallingmemories.domain.model.MusicPlatform
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 通知使用权监听服务：只用于触发刷新四家音乐 App 的 MediaSession 元数据，
 * 不读取、不保存任何通知内容。
 */
@AndroidEntryPoint
class NowPlayingService : NotificationListenerService() {
    @Inject
    lateinit var repository: NowPlayingRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        scope.launch { repository.refresh() }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (MusicPlatform.fromPackage(sbn?.packageName) != null) {
            scope.launch { repository.refresh() }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (MusicPlatform.fromPackage(sbn?.packageName) != null) {
            scope.launch { repository.refresh() }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}