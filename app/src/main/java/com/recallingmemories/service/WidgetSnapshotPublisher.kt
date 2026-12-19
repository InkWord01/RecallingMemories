package com.recallingmemories.service

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.recallingmemories.data.db.MemoryDao
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.OnThisDayUseCase
import com.recallingmemories.widget.OnThisDayWidgetReceiver
import com.recallingmemories.widget.QuickRecordWidgetReceiver
import com.recallingmemories.widget.WidgetSnapshotStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetSnapshotPublisher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val memoryDao: MemoryDao,
    private val onThisDayUseCase: OnThisDayUseCase
) {
    // WidgetSnapshotStore 不走 Hilt（Glance widget 需直接 new），这里同步直接构造。
    private val widgetSnapshotStore = WidgetSnapshotStore(context)

    /** 读取最新记忆并按「那年今日」规则过滤后发布快照，再通知两个小组件刷新。 */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        val entities = memoryDao.getAllWithRelations().first()
        val memories = entities.map { MemoryMapper.toDomain(it) }
        val todayMemories = onThisDayUseCase(memories)
        widgetSnapshotStore.publishSnapshot(
            onThisDay = todayMemories,
            latest = memories.sortedByDescending { it.createdAt }
        )
        updateWidgets()
    }

    fun publish(memories: List<Memory>) {
        widgetSnapshotStore.publishSnapshot(memories)
        updateWidgets()
    }

    fun publish(onThisDay: List<Memory>, latest: List<Memory>) {
        widgetSnapshotStore.publishSnapshot(onThisDay = onThisDay, latest = latest)
        updateWidgets()
    }

    private fun updateWidgets() {
        val appWidgetManager = AppWidgetManager.getInstance(context)

        val quickRecordComponent = ComponentName(context, QuickRecordWidgetReceiver::class.java)
        val quickRecordIds = appWidgetManager.getAppWidgetIds(quickRecordComponent)
        if (quickRecordIds.isNotEmpty()) {
            val intent = Intent(context, QuickRecordWidgetReceiver::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, quickRecordIds)
            }
            context.sendBroadcast(intent)
        }

        val onThisDayComponent = ComponentName(context, OnThisDayWidgetReceiver::class.java)
        val onThisDayIds = appWidgetManager.getAppWidgetIds(onThisDayComponent)
        if (onThisDayIds.isNotEmpty()) {
            val intent = Intent(context, OnThisDayWidgetReceiver::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, onThisDayIds)
            }
            context.sendBroadcast(intent)
        }
    }
}