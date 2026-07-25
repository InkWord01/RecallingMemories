package com.recallingmemories.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import com.recallingmemories.ui.theme.NightGoldInfo

@Composable
fun AnimatedMapIllustration(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "map")

    val ringScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringScale"
    )

    val pinOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pinOffset"
    )

    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Box(
        modifier = modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        // Background glow
        Box(
            modifier = Modifier
                .size(180.dp)
                .scale(ringScale)
                .alpha(0.5f)
                .clip(CircleShape)
                .background(NightGoldInfo.copy(alpha = 0.08f))
        )

        // Concentric rings
        listOf(80, 130, 180, 220).forEachIndexed { index, size ->
            Box(
                modifier = Modifier
                    .size(size.dp)
                    .scale(ringScale)
                    .alpha(0.3f + index * 0.1f)
                    .clip(CircleShape)
                    .background(NightGoldInfo.copy(alpha = 0.04f))
            )
        }

        // Scattered dots
        Box(
            modifier = Modifier
                .offset(x = (-55).dp, y = (-33).dp)
                .size(4.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
        )
        Box(
            modifier = Modifier
                .offset(x = 48.dp, y = 18.dp)
                .size(3.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(NightGoldInfo.copy(alpha = 0.12f))
        )
        Box(
            modifier = Modifier
                .offset(x = (-20).dp, y = 50.dp)
                .size(5.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f))
        )
        Box(
            modifier = Modifier
                .offset(x = 30.dp, y = (-40).dp)
                .size(3.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
        )
        Box(
            modifier = Modifier
                .offset(x = 38.dp, y = 55.dp)
                .size(4.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f))
        )

        // Center icon
        Box(
            modifier = Modifier
                .offset(y = pinOffset.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .alpha(0.9f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = NightGoldInfo,
                modifier = Modifier.size(20.dp)
            )
        }

        // Shadow
        Box(
            modifier = Modifier
                .offset(y = (pinOffset + 30).dp)
                .size(24.dp)
                .alpha(0.5f)
                .clip(CircleShape)
                .background(NightGoldInfo.copy(alpha = 0.1f))
        )
    }
}
