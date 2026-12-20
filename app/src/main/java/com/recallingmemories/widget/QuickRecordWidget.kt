package com.recallingmemories.widget

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.recallingmemories.MainActivity
import com.recallingmemories.domain.usecase.WidgetContentPolicy

/**
 * 快速记录 Widget：顶部随时「记一笔」，下方展示最近一条记忆并可直接进入详情。
 */
class QuickRecordWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                QuickRecordContent(context)
            }
        }
    }

    @SuppressLint("ResourceType") // Glance padding(Int) 接收 dp 整数，非资源 id
    @Composable
    private fun QuickRecordContent(context: Context) {
        val snapshotStore = WidgetSnapshotStore(context)
        val latest = WidgetContentPolicy.latest(snapshotStore.getRecentMemories())
        val recordIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("recallingmemories://record"),
            context,
            MainActivity::class.java
        )
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xE61F1B2E)))
                .padding(12)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity(recordIntent))
                ) {
                    Text(
                        text = "＋ 快速记录",
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                if (latest != null) {
                    val detailIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("recallingmemories://memory/${latest.id}"),
                        context,
                        MainActivity::class.java
                    )
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(top = 6)
                            .clickable(actionStartActivity(detailIntent))
                    ) {
                        Column {
                            Text(
                                text = latest.text.ifBlank { "一条没有文字的记忆" },
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(Color.White.copy(alpha = 0.86f))
                                )
                            )
                            Text(
                                text = WidgetContentPolicy.latestMeta(latest),
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(Color.White.copy(alpha = 0.55f))
                                ),
                                modifier = GlanceModifier.padding(top = 2)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "还没有记忆，记下此刻",
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color.White.copy(alpha = 0.6f))
                        ),
                        modifier = GlanceModifier.padding(top = 6)
                    )
                }
            }
        }
    }
}
