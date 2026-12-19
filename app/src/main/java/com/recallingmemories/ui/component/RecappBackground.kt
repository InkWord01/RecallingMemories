package com.recallingmemories.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush

/**
 * 页面统一氛围背景：在主题背景上叠加极轻的纵向渐变和两处柔光，
 * 不抢内容层级，同时避免大块纯色背景显得空。
 */
@Composable
fun Modifier.recappBackground(): Modifier {
    val background = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    return this.drawBehind {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    background,
                    primary.copy(alpha = 0.035f),
                    background
                )
            )
        )
        drawCircle(
            color = primary.copy(alpha = 0.06f),
            radius = size.width * 0.55f,
            center = Offset(size.width * 0.95f, size.height * 0.10f)
        )
        drawCircle(
            color = tertiary.copy(alpha = 0.05f),
            radius = size.width * 0.45f,
            center = Offset(size.width * 0.02f, size.height * 0.82f)
        )
    }
}