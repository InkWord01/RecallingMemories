package com.recallingmemories.widget

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.recallingmemories.MainActivity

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

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity(openIntent))
                .padding(16)
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize()
            ) {
                Text(
                    text = "那年今日",
                    style = TextStyle(
                        color = ColorProvider(androidx.compose.ui.graphics.Color.White),
                        fontWeight = FontWeight.Bold
                    )
                )

                if (memories.isNotEmpty()) {
                    val memory = memories.first()
                    Text(
                        text = memory.text.ifEmpty { "无文字内容" },
                        style = TextStyle(
                            color = ColorProvider(androidx.compose.ui.graphics.Color.White)
                        ),
                        modifier = GlanceModifier.padding(top = 8)
                    )

                    memory.locationName?.let { location ->
                        Text(
                            text = location,
                            style = TextStyle(
                                color = ColorProvider(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f))
                            ),
                            modifier = GlanceModifier.padding(top = 4)
                        )
                    }
                } else {
                    Text(
                        text = "暂无匹配的记忆",
                        style = TextStyle(
                            color = ColorProvider(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.5f))
                        ),
                        modifier = GlanceModifier.padding(top = 8)
                    )
                }
            }
        }
    }
}