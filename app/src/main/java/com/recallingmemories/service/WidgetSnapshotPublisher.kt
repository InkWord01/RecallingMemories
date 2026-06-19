package com.recallingmemories.service

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.widget.OnThisDayWidget
import com.recallingmemories.widget.QuickRecordWidget
import com.recallingmemories.widget.WidgetSnapshotStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetSnapshotPublisher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val widgetSnapshotStore: WidgetSnapshotStore
) {
    fun publish(memories: List<Memory>) {
        widgetSnapshotStore.publishSnapshot(memories)
        updateWidgets()
    }

    private fun updateWidgets() {
        val appWidgetManager = AppWidgetManager.getInstance(context)

        // Update QuickRecordWidget
        val quickRecordComponent = ComponentName(context, QuickRecordWidget::class.java)
        val quickRecordIds = appWidgetManager.getAppWidgetIds(quickRecordComponent)
        if (quickRecordIds.isNotEmpty()) {
            val intent = android.content.Intent(context, QuickRecordWidget::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, quickRecordIds)
            }
            context.sendBroadcast(intent)
        }

        // Update OnThisDayWidget
        val onThisDayComponent = ComponentName(context, OnThisDayWidget::class.java)
        val onThisDayIds = appWidgetManager.getAppWidgetIds(onThisDayComponent)
        if (onThisDayIds.isNotEmpty()) {
            val intent = android.content.Intent(context, OnThisDayWidget::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, onThisDayIds)
            }
            context.sendBroadcast(intent)
        }
    }
}
