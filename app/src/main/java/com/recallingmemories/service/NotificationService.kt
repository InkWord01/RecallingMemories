package com.recallingmemories.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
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
        const val NOTIFICATION_ID = 1001
        const val REMINDER_NOTIFICATION_ID = 1002
        const val WEEKLY_DIGEST_NOTIFICATION_ID = 1003
        const val ACTION_VIEW_MEMORY = "com.recallingmemories.VIEW_MEMORY"
        const val EXTRA_MEMORY_ID = "memory_id"
    }

    fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "那年今日",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "提醒你查看历史记忆"
        }

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }

    fun showOnThisDayNotification(memoryId: String, title: String, body: String) {
        createNotificationChannel()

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
     * 每日记录提醒：点击后打开记录页（deep link recallingmemories://record）。
     * 用独立通知 id，避免与那年今日通知互相覆盖。
     */
    fun showReminderNotification(title: String, body: String) {
        createNotificationChannel()

        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = android.net.Uri.parse("recallingmemories://record")
            setPackage(context.packageName)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 1, intent,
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
        notificationManager.notify(REMINDER_NOTIFICATION_ID, notification)
    }

    /**
     * 每周回顾提醒：点击后打开时光页（deep link recallingmemories://on-this-day）。
     * 用独立通知 id。
     */
    fun showWeeklyDigestNotification(title: String, body: String) {
        createNotificationChannel()

        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = android.net.Uri.parse("recallingmemories://on-this-day")
            setPackage(context.packageName)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 2, intent,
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
        notificationManager.notify(WEEKLY_DIGEST_NOTIFICATION_ID, notification)
    }
}

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NotificationService.ACTION_VIEW_MEMORY) {
            val memoryId = intent.getStringExtra(NotificationService.EXTRA_MEMORY_ID)
            // 点击通知跳转到对应记忆详情。通过 deep link recallingmemories://memory/{id}
            // 走 AppNavGraph 的路由（目前 AppNavGraph 尚未解析 intent，这里直接拉起 MainActivity
            // 并带上 deep link data，待导航层接入后即可直达详情）。
            val launchIntent = Intent(Intent.ACTION_VIEW).apply {
                data = android.net.Uri.parse("recallingmemories://memory/${memoryId.orEmpty()}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(launchIntent) }
        }
    }
}
