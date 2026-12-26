package com.recallingmemories.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.ui.theme.AppRadius
import kotlin.math.roundToInt

private fun moodLabelFor(score: Float): String = when {
    score < 20 -> "低落"
    score < 40 -> "忧郁"
    score < 60 -> "平静"
    score < 80 -> "舒畅"
    else -> "愉悦"
}

/**
 * 心情指数：单色滑杆（墨灰轨道 + 强调色进度 + 纸面圆钮），去掉红→紫→蓝→绿的彩虹渐变。
 * 左上显示当前心情词，右上显示分值（等宽数字）。
 * [compact] 为记录页单屏布局使用的单行滑杆：左侧心情词、中间细轨道、右侧分值。
 */
@Composable
fun MoodSlider(
    moodScore: Float,
    onMoodChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val normalizedScore = moodScore.coerceIn(0f, 100f)
    val moodLabel = moodLabelFor(normalizedScore)

    if (compact) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = moodLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(30.dp)
            )
            MoodSliderTrack(
                normalizedScore = normalizedScore,
                moodLabel = moodLabel,
                onMoodChanged = onMoodChanged,
                trackHeight = 36.dp,
                thumbSize = 18.dp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${normalizedScore.roundToInt()}",
                fontFamily = FontFamily.Serif,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.width(30.dp)
            )
        }
        return
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = moodLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${normalizedScore.roundToInt()}",
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            MoodSliderTrack(
                normalizedScore = normalizedScore,
                moodLabel = moodLabel,
                onMoodChanged = onMoodChanged,
                trackHeight = 44.dp,
                thumbSize = 20.dp,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "低落",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "平静",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "愉悦",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 可点击定位、可按住拖动的单色滑杆轨道；普通版与紧凑版共用同一套触控与无障碍语义。
 */
@Composable
private fun MoodSliderTrack(
    normalizedScore: Float,
    moodLabel: String,
    onMoodChanged: (Float) -> Unit,
    trackHeight: Dp,
    thumbSize: Dp,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .height(trackHeight)
            .semantics {
                contentDescription = "心情指数，$moodLabel，${normalizedScore.roundToInt()} 分"
                progressBarRangeInfo = ProgressBarRangeInfo(normalizedScore, 0f..100f)
            }
            .pointerInput(Unit) {
                fun updateFromX(x: Float, width: Int) {
                    if (width > 0) {
                        onMoodChanged(((x / width).coerceIn(0f, 1f)) * 100f)
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width
                    updateFromX(down.position.x, width)
                    down.consume()
                    drag(down.id) { change ->
                        updateFromX(change.position.x, width)
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = normalizedScore / 100f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.primary)
        )

        val thumbOffset = (maxWidth - thumbSize) * (normalizedScore / 100f)
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}