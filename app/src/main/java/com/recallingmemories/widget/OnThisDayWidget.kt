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
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.recallingmemories.MainActivity
import com.recallingmemories.domain.usecase.MarkdownFormat
import com.recallingmemories.domain.usecase.WidgetContentPolicy

class OnThisDayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                OnThisDayContent(context)
            }
        }
    }

    @SuppressLint("ResourceType") // Glance padding(Int) 接收 dp 整数，非资源 id
    @Composable
    private fun OnThisDayContent(context: Context) {
        val snapshotStore = WidgetSnapshotStore(context)
        val memories = snapshotStore.getSnapshot()
        val openIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("recallingmemories://on-this-day"),
            context,
            MainActivity::class.java
        )
        val nowMillis = System.currentTimeMillis()
        val todayLabel = WidgetContentPolicy.todayLabel(nowMillis)

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0x991F1B2E)))
                .clickable(actionStartActivity(openIntent))
                .padding(14)
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize()
            ) {
                Text(
                    text = "那年今日 · $todayLabel",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontWeight = FontWeight.Bold
                    )
                )

                if (memories.isNotEmpty()) {
                    val memory = memories.first()
                    val yearsAgo = WidgetContentPolicy.yearsAgo(memory.createdAt, nowMillis)
                    val dateLabel = if (yearsAgo > 0) {
                        "$yearsAgo 年前的今天 · 共 ${memories.size} 条记忆"
                    } else {
                        "今天的记忆 · 共 ${memories.size} 条"
                    }
                    Text(
                        text = dateLabel,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color.White.copy(alpha = 0.72f))
                        ),
                        modifier = GlanceModifier.padding(top = 4)
                    )
                    Text(
                        text = MarkdownFormat.plainText(memory.text).ifEmpty { "无文字内容" },
                        maxLines = 2,
                        style = TextStyle(
                            color = ColorProvider(Color.White)
                        ),
                        modifier = GlanceModifier.padding(top = 6)
                    )

                    WidgetContentPolicy.detailLine(memory)?.let { detail ->
                        Text(
                            text = detail,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(Color.White.copy(alpha = 0.7f))
                            ),
                            modifier = GlanceModifier.padding(top = 4)
                        )
                    }
                } else {
                    Text(
                        text = "${todayLabel} 暂无往年今日的回忆",
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color.White.copy(alpha = 0.6f))
                        ),
                        modifier = GlanceModifier.padding(top = 8)
                    )
                }
            }
        }
    }
}
