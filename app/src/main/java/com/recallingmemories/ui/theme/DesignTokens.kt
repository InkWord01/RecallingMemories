package com.recallingmemories.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * 纸墨手账的尺度：4px 栅格；圆角按控件/卡片/面板分级（8 / 14 / 18），不再所有东西都是全圆角胶囊。
 */
object AppSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 40.dp
}

object AppRadius {
    val chip = 8.dp
    val card = 14.dp
    val largeCard = 18.dp
    val sheet = 20.dp
    val navBar = 10.dp
}

object AppElevation {
    // 纸面不靠阴影分层：用面色与发丝线区分层次。
    val card = 0.dp
    val raised = 0.dp
}

object AppIconSize {
    val sm = 14.dp
    val md = 18.dp
    val lg = 20.dp
    val xl = 28.dp
}

object AppMotion {
    const val fast = 150
    const val normal = 250
    const val slow = 350
}

val RecappShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(AppRadius.card),
    extraLarge = RoundedCornerShape(AppRadius.largeCard)
)