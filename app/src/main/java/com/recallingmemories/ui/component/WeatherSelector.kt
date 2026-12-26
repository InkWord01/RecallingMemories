package com.recallingmemories.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.ui.theme.AppRadius

/**
 * 天气选择条：只用文字标签（不再用 emoji 当图标），矩形状标签 + 发丝线描边；
 * 选中态为强调色容器底 + 强调色文字 + 强调色描边。点选写入 code，再点一次取消。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherSelector(
    selectedCode: String?,
    onToggle: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val normalizedSelected = WeatherOptions.fromCode(selectedCode)?.code
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WeatherOptions.all.forEach { option ->
            val selected = normalizedSelected == option.code
            Surface(
                onClick = { onToggle(if (selected) null else option.code) },
                shape = RoundedCornerShape(AppRadius.chip),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    Color.Transparent
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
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