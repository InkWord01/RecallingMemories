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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.ui.theme.AppRadius

/**
 * 天气选择条：点选写入天气 code，再点一次取消。
 * 记录页与记忆详情编辑态共用，保持交互和视觉一致。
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
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        WeatherOptions.all.forEach { option ->
            val selected = normalizedSelected == option.code
            Surface(
                onClick = { onToggle(if (selected) null else option.code) },
                shape = RoundedCornerShape(AppRadius.chip),
                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            ) {
                Text(
                    text = option.displayText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}