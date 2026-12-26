package com.recallingmemories.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind

/**
 * 页面统一背景：纯纸面色。
 * 纸墨手账不使用彩色光斑、柔光或纵向渐变——层次由纸面、抬升面和发丝线来区分。
 */
@Composable
fun Modifier.recappBackground(): Modifier {
    val background = MaterialTheme.colorScheme.background
    return this.drawBehind {
        drawRect(color = background)
    }
}