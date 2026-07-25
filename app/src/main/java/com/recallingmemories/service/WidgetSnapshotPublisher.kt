package com.recallingmemories.service

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.widget.QuickRecordWidgetReceiver
import com.recallingmemories.widget.OnThisDayWidgetReceiver
import com.recallingmemories.widget.WidgetSnapshotStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetSnapshotPublisher @Inject constructor(
    @ApplicationContext private val context: Context
) {
    // WidgetSnapshotStore 不再走 Hilt（Glance widget 需直接 new），这里同步直接构造。
    private val widgetSnapshotStore = WidgetSnapshotStore(context)
    fun publish(memories: List<Memory>) {
        widgetSnapshotStore.publishSnapshot(memories)
        updateWidgets()
    }

    private fun updateWidgets() {
        val appWidgetManager = AppWidgetManager.getInstance(context)

        // Update QuickRecordWidget
        val quickRecordComponent = ComponentName(context, QuickRecordWidgetReceiver::class.java)
        val quickRecordIds = appWidgetManager.getAppWidgetIds(quickRecordComponent)
        if (quickRecordIds.isNotEmpty()) {
            val intent = android.content.Intent(context, QuickRecordWidgetReceiver::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, quickRecordIds)
            }
            context.sendBroadcast(intent)
        }

        // Update OnThisDayWidget
        val onThisDayComponent = ComponentName(context, OnThisDayWidgetReceiver::class.java)
        val onThisDayIds = appWidgetManager.getAppWidgetIds(onThisDayComponent)
        if (onThisDayIds.isNotEmpty()) {
            val intent = android.content.Intent(context, OnThisDayWidgetReceiver::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, onThisDayIds)
            }
            context.sendBroadcast(intent)
        }
    }
}
