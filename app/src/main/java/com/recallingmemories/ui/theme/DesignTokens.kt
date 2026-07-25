package com.recallingmemories.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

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
    val chip = 50.dp
    val card = 20.dp
    val largeCard = 28.dp
    val sheet = 28.dp
    val navBar = 12.dp
}

object AppElevation {
    val card = 1.dp
    val raised = 3.dp
}

object AppIconSize {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val xl = 32.dp
}

object AppMotion {
    const val fast = 150
    const val normal = 250
    const val slow = 350
}

val RecappShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(AppRadius.card),
    extraLarge = RoundedCornerShape(AppRadius.largeCard)
)
