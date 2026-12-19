package com.recallingmemories.ui.timeline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.domain.usecase.MoodTrendPoint
import com.recallingmemories.domain.usecase.MoodTrendSeries
import com.recallingmemories.ui.theme.AppRadius
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * 时光页月历热力：用圆点大小与格子底色深浅表示当天记录数量，点击有记录的日期筛选时间线。
 */
@Composable
fun MonthCalendarCard(
    year: Int,
    month: Int,
    dayCounts: Map<Int, Int>,
    selectedDay: Int?,
    onDayClick: (Int) -> Unit,
    onReportClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val firstDay = remember(year, month) { LocalDate.of(year, month, 1) }
    val leading = firstDay.dayOfWeek.value - 1
    val daysInMonth = firstDay.lengthOfMonth()
    val today = LocalDate.now()
    val activeDays = dayCounts.count { it.value > 0 }

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "日历热力",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (activeDays > 0) {
                            "本月 ${activeDays} 天有记录 · 点击日期筛选"
                        } else {
                            "本月还没有记录"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onReportClick != null) {
                    TextButton(
                        onClick = onReportClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "报告",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                CollapseButton(expanded = expanded, onToggle = { expanded = !expanded })
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                val totalCells = ((leading + daysInMonth + 6) / 7) * 7
                for (rowStart in 0 until totalCells step 7) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0..6) {
                            val day = rowStart + col - leading + 1
                            if (day in 1..daysInMonth) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(2.dp)
                                ) {
                                    CalendarDayCell(
                                        month = month,
                                        day = day,
                                        count = dayCounts[day] ?: 0,
                                        selected = selectedDay == day,
                                        isToday = today.year == year &&
                                            today.monthValue == month &&
                                            today.dayOfMonth == day,
                                        onClick = { onDayClick(day) }
                                    )
                                }
                            } else {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedDay != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "已筛选 ${month}月${selectedDay}日，下方时间线仅显示当天记录；再次点击该日期可取消。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    month: Int,
    day: Int,
    count: Int,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val hasRecord = count > 0
    val containerColor = when {
        selected -> primary.copy(alpha = 0.24f)
        count >= 4 -> primary.copy(alpha = 0.18f)
        count == 3 -> primary.copy(alpha = 0.14f)
        count == 2 -> primary.copy(alpha = 0.09f)
        count == 1 -> primary.copy(alpha = 0.05f)
        else -> Color.Transparent
    }
    val border = when {
        selected -> BorderStroke(1.5.dp, primary)
        isToday -> BorderStroke(1.dp, primary.copy(alpha = 0.45f))
        else -> null
    }
    val textColor = when {
        selected || isToday -> primary
        hasRecord -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val dotSize = when {
        count >= 4 -> 7.dp
        count == 3 -> 6.dp
        count == 2 -> 5.dp
        else -> 4.dp
    }

    val dayDescription = "$month 月 $day 日，" + if (hasRecord) "$count 条记忆" else "无记录" +
        if (selected) "，已筛选" else ""
    Surface(
        onClick = onClick,
        enabled = hasRecord,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = dayDescription },
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$day",
                fontSize = 13.sp,
                fontWeight = if (selected || isToday || count >= 2) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (hasRecord) {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = if (selected) 1f else 0.72f))
                )
            } else {
                Spacer(modifier = Modifier.size(4.dp))
            }
        }
    }
}

/**
 * 情绪趋势卡片：支持「按月 / 按周」两种聚合，用 Canvas 绘制折线/柱状图，点击节点打开对应记录。
 */
@Composable
fun MoodTrendCard(
    monthSeries: MoodTrendSeries,
    weekSeries: MoodTrendSeries,
    onPointClick: (MoodTrendPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var weekMode by rememberSaveable { mutableStateOf(false) }
    val series = if (weekMode) weekSeries else monthSeries

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "情绪趋势",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    series.averageScore?.let { average ->
                        Text(
                            text = "${if (weekMode) "按周" else "按月"}均值 $average · ${series.totalCount} 条带心情记录",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } ?: Text(
                        text = "记录时选择心情，就能看到情绪变化",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CollapseButton(expanded = expanded, onToggle = { expanded = !expanded })
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RangeChip(
                        text = "按月",
                        selected = !weekMode,
                        onClick = { weekMode = false }
                    )
                    RangeChip(
                        text = "按周",
                        selected = weekMode,
                        onClick = { weekMode = true }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (series.points.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "本月还没有带心情的记录\n记录时选一个心情，这里就会出现趋势",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                    }
                } else {
                    MoodTrendChart(
                        points = series.points,
                        axisCount = series.axisCount,
                        barMode = weekMode,
                        onPointClick = onPointClick
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (weekMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            for (slot in 0 until series.axisCount) {
                                Text(
                                    text = "第${slot + 1}周",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val days = series.axisCount.coerceAtLeast(1)
                            listOf("1日", "${(days + 1) / 2}日", "${days}日").forEach { label ->
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "点击${if (weekMode) "柱条" else "圆点"}查看对应记录（按${if (weekMode) "周" else "日"}均值）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodTrendChart(
    points: List<MoodTrendPoint>,
    axisCount: Int,
    barMode: Boolean,
    onPointClick: (MoodTrendPoint) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val baselineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)

    val chartDescription = if (barMode) {
        "情绪趋势柱状图，按周汇总，共 ${points.size} 个数据点"
    } else {
        "情绪趋势折线图，按天汇总，共 ${points.size} 个数据点"
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = chartDescription }
            .pointerInput(points, axisCount, barMode) {
                val padPx = 10.dp.toPx()
                val chartWidth = size.width.toFloat()
                detectTapGestures { tap ->
                    if (points.isEmpty() || axisCount <= 0) return@detectTapGestures
                    val plotWidth = (chartWidth - padPx * 2f).coerceAtLeast(1f)
                    val slotWidth = plotWidth / axisCount
                    val nearest = points.minByOrNull { point ->
                        abs(padPx + (point.slot + 0.5f) * slotWidth - tap.x)
                    } ?: return@detectTapGestures
                    val centerX = padPx + (nearest.slot + 0.5f) * slotWidth
                    val threshold = maxOf(slotWidth * 0.75f, 12.dp.toPx())
                    if (abs(centerX - tap.x) <= threshold) {
                        onPointClick(nearest)
                    }
                }
            }
    ) {
        val width = size.width
        val height = size.height
        val padH = 10.dp.toPx()
        val padTop = 12.dp.toPx()
        val padBottom = 8.dp.toPx()
        val plotWidth = (width - padH * 2f).coerceAtLeast(1f)
        val plotHeight = (height - padTop - padBottom).coerceAtLeast(1f)
        val safeAxisCount = axisCount.coerceAtLeast(1)
        val slotWidth = plotWidth / safeAxisCount
        val baseY = padTop + plotHeight

        listOf(25, 50, 75).forEach { value ->
            val y = padTop + plotHeight * (1f - value / 100f)
            drawLine(
                color = gridColor,
                start = Offset(padH, y),
                end = Offset(width - padH, y),
                strokeWidth = 1.dp.toPx()
            )
        }
        drawLine(
            color = baselineColor,
            start = Offset(padH, baseY),
            end = Offset(width - padH, baseY),
            strokeWidth = 1.dp.toPx()
        )

        if (barMode) {
            val barWidth = (slotWidth * 0.42f).coerceIn(10.dp.toPx(), 28.dp.toPx())
            points.forEach { point ->
                val centerX = padH + (point.slot + 0.5f) * slotWidth
                val barHeight = (plotHeight * (point.score.coerceIn(0, 100) / 100f))
                    .coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = primary.copy(alpha = 0.72f),
                    topLeft = Offset(centerX - barWidth / 2f, baseY - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        } else {
            val coords = points.sortedBy { it.slot }.map { point ->
                Offset(
                    x = padH + (point.slot + 0.5f) * slotWidth,
                    y = padTop + plotHeight * (1f - point.score.coerceIn(0, 100) / 100f)
                )
            }
            if (coords.size >= 2) {
                val path = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    coords.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = path,
                    color = primary,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
            coords.forEach { center ->
                drawCircle(
                    color = primary.copy(alpha = 0.22f),
                    radius = 6.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = primary,
                    radius = 3.2.dp.toPx(),
                    center = center
                )
            }
        }
    }
}

/**
 * 活跃统计：当前连续 / 最长连续天数 + 年度贡献格热力图（按周排列，可横向滑动查看全年）。
 */
@Composable
fun ActivityHeatmapCard(
    year: Int,
    yearDayCounts: Map<Long, Int>,
    currentStreak: Int,
    longestStreak: Int,
    yearActiveDays: Int,
    yearTotal: Int,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val weeks = remember(year) { buildYearWeeks(year) }
    val primary = MaterialTheme.colorScheme.primary
    val heatColors = remember(primary) {
        listOf(
            primary.copy(alpha = 0.10f),
            primary.copy(alpha = 0.28f),
            primary.copy(alpha = 0.48f),
            primary.copy(alpha = 0.70f),
            primary.copy(alpha = 0.92f)
        )
    }
    val emptyHeatColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f)
    val cellSize = 12.dp
    val cellGap = 3.dp
    val weekWidth = cellSize + cellGap

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "活跃统计",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${year} 年 · ${yearActiveDays} 天有记录 / 共 ${yearTotal} 条",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CollapseButton(expanded = expanded, onToggle = { expanded = !expanded })
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StreakBox(
                        label = "当前连续",
                        days = currentStreak,
                        modifier = Modifier.weight(1f)
                    )
                    StreakBox(
                        label = "最长连续",
                        days = longestStreak,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Row {
                        weeks.forEach { week ->
                            Box(modifier = Modifier.width(weekWidth)) {
                                val monthStart = week.firstOrNull { it != null && it.dayOfMonth == 1 }
                                if (monthStart != null) {
                                    Text(
                                        text = "${monthStart.monthValue}月",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                        weeks.forEach { week ->
                            Column(verticalArrangement = Arrangement.spacedBy(cellGap)) {
                                for (index in 0..6) {
                                    val date = week.getOrNull(index)
                                    val count = date?.let { yearDayCounts[it.toEpochDay()] } ?: 0
                                    val color = if (date == null) {
                                        Color.Transparent
                                    } else {
                                        val level = when {
                                            count <= 0 -> 0
                                            count == 1 -> 1
                                            count == 2 -> 2
                                            count <= 4 -> 3
                                            else -> 4
                                        }
                                        if (level == 0) emptyHeatColor else heatColors[level]
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(cellSize)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "少",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        heatColors.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .padding(end = 3.dp)
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(color)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "多 · 可左右滑动查看全年",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakBox(
    label: String,
    days: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$days 天",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RangeChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(AppRadius.chip),
        color = if (selected) primary.copy(alpha = 0.18f) else Color.Transparent,
        contentColor = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, if (selected) primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun CollapseButton(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(AppRadius.chip),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (expanded) "收起" else "展开",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "收起" else "展开",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun buildYearWeeks(year: Int): List<List<LocalDate?>> {
    val firstDay = LocalDate.of(year, 1, 1)
    val lastDay = LocalDate.of(year, 12, 31)
    val gridStart = firstDay.minusDays((firstDay.dayOfWeek.value - 1).toLong())
    val totalDays = ChronoUnit.DAYS.between(gridStart, lastDay).toInt() + 1
    val weekCount = (totalDays + 6) / 7
    return (0 until weekCount).map { week ->
        (0..6).map { dayOfWeek ->
            val date = gridStart.plusDays((week * 7 + dayOfWeek).toLong())
            if (date.year == year) date else null
        }
    }
}