package com.recallingmemories.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.recallingmemories.MainActivity
import com.recallingmemories.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_ID = "on_this_day"
        const val REMINDER_CHANNEL_ID = "daily_reminder"
        const val WEEKLY_CHANNEL_ID = "weekly_digest"
        const val CATCH_UP_CHANNEL_ID = "catch_up_reminder"
        const val UPDATE_CHANNEL_ID = "app_update"
        const val BIRTHDAY_CHANNEL_ID = "birthday_reminder"
        const val NOTIFICATION_ID = 1001
        const val REMINDER_NOTIFICATION_ID = 1002
        const val WEEKLY_DIGEST_NOTIFICATION_ID = 1003
        const val CATCH_UP_NOTIFICATION_ID = 1004
        const val UPDATE_NOTIFICATION_ID = 1005
        const val BIRTHDAY_NOTIFICATION_ID = 1006
        const val ACTION_VIEW_MEMORY = "com.recallingmemories.VIEW_MEMORY"
        const val EXTRA_MEMORY_ID = "memory_id"
    }

    fun createNotificationChannel() {
        createNotificationChannels()
    }

    /** 为本地通知分别创建渠道，便于用户在系统设置中按类型独立控制。 */
    fun createNotificationChannels() {
        ensureChannel(CHANNEL_ID, "那年今日", "提醒你查看历史记忆")
        ensureChannel(REMINDER_CHANNEL_ID, "每日记录提醒", "每晚提醒你记录此刻")
        ensureChannel(WEEKLY_CHANNEL_ID, "每周回顾", "每周提醒回顾本周记忆")
        ensureChannel(CATCH_UP_CHANNEL_ID, "补记提醒", "连续多日未记录时提醒你补记")
        ensureChannel(UPDATE_CHANNEL_ID, "应用更新", "发现新版本时提醒你查看")
        ensureChannel(BIRTHDAY_CHANNEL_ID, "生日提醒", "提醒你为今天过生日的人送上祝福")
    }

    private fun ensureChannel(id: String, name: String, description: String) {
        val channel = NotificationChannel(
            id,
            name,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            this.description = description
        }
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }

    fun showOnThisDayNotification(memoryId: String, title: String, body: String) {
        ensureChannel(CHANNEL_ID, "那年今日", "提醒你查看历史记忆")

        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = ACTION_VIEW_MEMORY
            putExtra(EXTRA_MEMORY_ID, memoryId)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    /**
     * 每日记录提醒：点击后打开记录页（deep link recallingmemories://record），
     * 可携带 template 参数让记录页自动带入对应模板；用独立通知 id 与渠道。
     */
    fun showReminderNotification(title: String, body: String, templateId: String? = null) {
        ensureChannel(REMINDER_CHANNEL_ID, "每日记录提醒", "每晚提醒你记录此刻")

        val data = Uri.Builder()
            .scheme("recallingmemories")
            .authority("record")
            .apply {
                if (!templateId.isNullOrBlank()) appendQueryParameter("template", templateId)
            }
            .build()
        val intent = Intent(
            Intent.ACTION_VIEW,
            data,
            context,
            MainActivity::class.java
        )
        val pendingIntent = PendingIntent.getActivity(
            context, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.notify(REMINDER_NOTIFICATION_ID, notification)
    }

    /**
     * 每周回顾提醒：点击后打开那年今日页（deep link recallingmemories://on-this-day）。
     * 用独立通知 id 与渠道。
     */
    fun showWeeklyDigestNotification(title: String, body: String) {
        ensureChannel(WEEKLY_CHANNEL_ID, "每周回顾", "每周提醒回顾本周记忆")

        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("recallingmemories://on-this-day"),
            context,
            MainActivity::class.java
        )
        val pendingIntent = PendingIntent.getActivity(
            context, 2, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, WEEKLY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.notify(WEEKLY_DIGEST_NOTIFICATION_ID, notification)
    }
    /**
     * 连续 3 天未记录的补记提醒：点击后打开记录页并带入「今日复盘」模板。
     * 使用独立通知 id 与渠道，避免覆盖每日提醒。
     */
    fun showCatchUpNotification(title: String, body: String) {
        ensureChannel(CATCH_UP_CHANNEL_ID, "补记提醒", "连续多日未记录时提醒你补记")

        val data = Uri.Builder()
            .scheme("recallingmemories")
            .authority("record")
            .appendQueryParameter("template", com.recallingmemories.domain.model.DailyPromptProvider.TEMPLATE_DAILY_REVIEW)
            .build()
        val intent = Intent(Intent.ACTION_VIEW, data, context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 3, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CATCH_UP_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.notify(CATCH_UP_NOTIFICATION_ID, notification)
    }

    /**
     * 启动时检查发现新版本：点击打开「关于拾忆」页查看更新说明与下载入口。
     * 仅在用户开启「启动时检查更新」后才会调用，且同一版本只提醒一次。
     */
    fun showUpdateNotification(versionName: String, releaseNotes: String = "") {
        ensureChannel(UPDATE_CHANNEL_ID, "应用更新", "发现新版本时提醒你查看")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("recallingmemories://about"),
            context,
            MainActivity::class.java
        )
        val pendingIntent = PendingIntent.getActivity(
            context, 4, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val summary = releaseNotes.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("Build", ignoreCase = true) }
            ?: "发现新版本 v$versionName，点此查看更新说明"
        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("发现新版本 v$versionName")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.notify(UPDATE_NOTIFICATION_ID, notification)
    }

    /**
     * 人物生日提醒：点击后打开人物管理列表（deep link recallingmemories://people）。
     * 使用独立通知 id 与渠道，可与那年今日通知同时展示。
     */
    fun showBirthdayNotification(title: String, body: String) {
        ensureChannel(BIRTHDAY_CHANNEL_ID, "生日提醒", "提醒你为今天过生日的人送上祝福")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("recallingmemories://people"),
            context,
            MainActivity::class.java
        )
        val pendingIntent = PendingIntent.getActivity(
            context, 5, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, BIRTHDAY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.notify(BIRTHDAY_NOTIFICATION_ID, notification)
    }
}


class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NotificationService.ACTION_VIEW_MEMORY) {
            val memoryId = intent.getStringExtra(NotificationService.EXTRA_MEMORY_ID)
            // 仅跳到本应用 MainActivity；memoryId 为空时打开首页，避免构造非法深链。
            val launchIntent = if (memoryId.isNullOrBlank()) {
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            } else {
                val data = Uri.Builder()
                    .scheme("recallingmemories")
                    .authority("memory")
                    .appendPath(memoryId)
                    .build()
                Intent(Intent.ACTION_VIEW, data, context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            }
            runCatching { context.startActivity(launchIntent) }
        }
    }
}