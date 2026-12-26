package com.recallingmemories.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 足迹页空状态插画：一条虚线墨迹串起几个足迹点，终点是强调色圆点（时间刻度签名元素的延伸）。
 * 静态绘制，不做呼吸/漂浮循环动画。
 */
@Composable
fun AnimatedMapIllustration(
    modifier: Modifier = Modifier
) {
    val trailColor = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier = modifier.size(width = 220.dp, height = 96.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.06f, h * 0.76f)
            cubicTo(w * 0.24f, h * 0.14f, w * 0.44f, h * 0.92f, w * 0.60f, h * 0.46f)
            cubicTo(w * 0.70f, h * 0.18f, w * 0.82f, h * 0.44f, w * 0.94f, h * 0.24f)
        }
        drawPath(
            path = path,
            color = trailColor,
            style = Stroke(
                width = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(5.dp.toPx(), 5.dp.toPx()),
                    0f
                )
            )
        )
        drawCircle(color = muted, radius = 3.dp.toPx(), center = Offset(w * 0.06f, h * 0.76f))
        drawCircle(color = muted, radius = 3.dp.toPx(), center = Offset(w * 0.60f, h * 0.46f))
        drawCircle(
            color = accent.copy(alpha = 0.18f),
            radius = 9.dp.toPx(),
            center = Offset(w * 0.94f, h * 0.24f)
        )
        drawCircle(color = accent, radius = 4.dp.toPx(), center = Offset(w * 0.94f, h * 0.24f))
    }
}