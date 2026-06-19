package com.recallingmemories.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.recallingmemories.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_ID = "on_this_day"
        const val NOTIFICATION_ID = 1001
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

    fun scheduleDailyCheck(hour: Int = 9) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, DailyCheckReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        alarmManager.setRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }
}

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NotificationService.ACTION_VIEW_MEMORY) {
            val memoryId = intent.getStringExtra(NotificationService.EXTRA_MEMORY_ID)
            // Handle notification tap - navigate to memory detail
            // This will be handled by the app's deep link mechanism
        }
    }
}

class DailyCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                checkOnThisDayMemories(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun checkOnThisDayMemories(context: Context) {
        try {
            val appContext = context.applicationContext
            val notificationService = NotificationService(appContext)

            // Use WorkManager or direct database access for this check
            // For simplicity, we'll use a lightweight approach
            val prefs = appContext.getSharedPreferences("recalling_memories_prefs", Context.MODE_PRIVATE)
            val lastCheck = prefs.getLong("last_on_this_day_check", 0)
            val now = System.currentTimeMillis()
            val oneDayMillis = 24 * 60 * 60 * 1000L

            // Only check once per day
            if (now - lastCheck < oneDayMillis) return

            prefs.edit().putLong("last_on_this_day_check", now).apply()

            // Show a reminder notification
            notificationService.showOnThisDayNotification(
                memoryId = "",
                title = "拾忆提醒",
                body = "今天有什么想记录的吗？打开拾忆，留住此刻的想法。"
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
