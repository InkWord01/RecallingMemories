package com.recallingmemories.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.ui.theme.AppRadius

/**
 * 天气选择条：只用文字标签（不再用 emoji 当图标），矩形状标签 + 发丝线描边；
 * 选中态为强调色容器底 + 强调色文字 + 强调色描边。点选写入 code，再点一次取消。
 * [compact] 为记录页单屏布局的紧凑样式：关闭 Material 默认 48dp 最小占位，8 个天气选项一行排开。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherSelector(
    selectedCode: String?,
    onToggle: (String?) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val normalizedSelected = WeatherOptions.fromCode(selectedCode)?.code
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
    ) {
        WeatherOptions.all.forEach { option ->
            val selected = normalizedSelected == option.code
            val borderColor = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            val backgroundColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                Color.Transparent
            }
            val contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            if (compact) {
                val shape = RoundedCornerShape(AppRadius.chip)
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(shape)
                        .background(backgroundColor)
                        .border(1.dp, borderColor, shape)
                        .clickable { onToggle(if (selected) null else option.code) }
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        color = contentColor,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            } else {
                Surface(
                    onClick = { onToggle(if (selected) null else option.code) },
                    shape = RoundedCornerShape(AppRadius.chip),
                    border = BorderStroke(1.dp, borderColor),
                    color = backgroundColor,
                    contentColor = contentColor
                ) {
                    Text(
                        text = option.label,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }
    }
}