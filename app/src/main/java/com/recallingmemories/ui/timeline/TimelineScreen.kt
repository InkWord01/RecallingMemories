package com.recallingmemories.ui.timeline

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.TimelineDateJumpPolicy
import com.recallingmemories.domain.usecase.RandomReviewPolicy
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.ui.component.EmptyStateView
import com.recallingmemories.ui.component.PhotoThumbnail
import com.recallingmemories.ui.component.MonthSelector
import com.recallingmemories.ui.component.RecordHeader
import com.recallingmemories.ui.component.rememberMarkdownText
import com.recallingmemories.ui.component.recappBackground
import com.recallingmemories.ui.theme.AppRadius
import com.recallingmemories.ui.theme.AppSpacing
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    onMemoryClick: (String) -> Unit = {},
    onSearchClick: () -> Unit = {},
    onShareClick: (String) -> Unit = {},
    onRecordClick: () -> Unit = {},
    onReportClick: (Int, Int) -> Unit = { _, _ -> },
    onMoreNavigate: (String) -> Unit = {},
    viewModel: TimelineViewModel = hiltViewModel()
) {
    val groupedMemories by viewModel.groupedMemories.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val insights by viewModel.insights.collectAsState()
    val allMemories by viewModel.allMemories.collectAsState()
    val selectedYear by viewModel.selectedYear.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val selectedDay by viewModel.selectedDay.collectAsState()
    val selectedMemory by viewModel.selectedMemory.collectAsState()
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var lastRandomMemoryId by rememberSaveable { mutableStateOf<String?>(null) }
    // 待删除确认的记忆 id（来自详情 sheet 的删除按钮）。
    var pendingDeleteMemoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val now = remember {
        val c = Calendar.getInstance()
        c.get(Calendar.YEAR) to (c.get(Calendar.MONTH) + 1)
    }
    val isCurrentMonth = selectedYear == now.first && selectedMonth == now.second
    val latestMemory = allMemories.maxByOrNull { it.createdAt }
    val latestMonth = remember(latestMemory?.id, latestMemory?.createdAt) {
        latestMemory?.let { memory ->
            val c = Calendar.getInstance().apply { time = memory.createdAt }
            c.get(Calendar.YEAR) to (c.get(Calendar.MONTH) + 1)
        }
    }
    val monthEmpty = stats.monthCount == 0
    val filteredDay = selectedDay
    val dayMemories = remember(allMemories, selectedYear, selectedMonth, selectedDay) {
        val day = selectedDay ?: return@remember emptyList()
        allMemories.filter { memory ->
            val c = Calendar.getInstance().apply { time = memory.createdAt }
            c.get(Calendar.YEAR) == selectedYear &&
                c.get(Calendar.MONTH) + 1 == selectedMonth &&
                c.get(Calendar.DAY_OF_MONTH) == day
        }.sortedByDescending { it.createdAt }
    }

    LaunchedEffect(selectedYear, selectedMonth) {
        if (allMemories.isNotEmpty()) listState.scrollToItem(0)
    }

    // 点击日历某天后自动滚到筛选条，立刻看到当天记录。
    LaunchedEffect(selectedDay) {
        if (selectedDay != null && stats.monthCount > 0) {
            listState.animateScrollToItem(3)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .recappBackground()
    ) {
        RecordHeader(
            onSearchClick = onSearchClick,
            onMoreClick = { showMoreMenu = true },
            moreContent = {
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("回忆报告") },
                        onClick = {
                            showMoreMenu = false
                            onReportClick(selectedYear, selectedMonth)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("随机回顾") },
                        onClick = {
                            showMoreMenu = false
                            val randomMemoryId = RandomReviewPolicy.pick(
                                allMemories.map { it.id.toString() },
                                lastRandomMemoryId
                            )
                            if (randomMemoryId != null) {
                                lastRandomMemoryId = randomMemoryId
                                onMemoryClick(randomMemoryId)
                            } else {
                                Toast.makeText(context, "还没有记忆，先记录第一条吧", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("那年今日") },
                        onClick = {
                            showMoreMenu = false
                            onMoreNavigate("on_this_day")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("导出记忆") },
                        onClick = {
                            showMoreMenu = false
                            onMoreNavigate("export")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("人物管理") },
                        onClick = {
                            showMoreMenu = false
                            onMoreNavigate("people_management")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("标签管理") },
                        onClick = {
                            showMoreMenu = false
                            onMoreNavigate("tags")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("数据与备份") },
                        onClick = {
                            showMoreMenu = false
                            onMoreNavigate("cloud_sync")
                        }
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = AppSpacing.lg)
        ) {
            // 月份抬头（衬线大字 + 右侧翻月箭头），下面一行安静的本月统计
            val canGoNext = selectedYear < now.first || (selectedYear == now.first && selectedMonth < now.second)
            MonthSelector(
                year = selectedYear,
                month = selectedMonth,
                canGoNext = canGoNext,
                onGoCurrent = if (isCurrentMonth) null else {
                    { viewModel.setMonth(now.first, now.second) }
                },
                onTitleClick = { showDatePicker = true },
                onPreviousMonth = {
                    if (selectedMonth == 1) {
                        viewModel.setMonth(selectedYear - 1, 12)
                    } else {
                        viewModel.setMonth(selectedYear, selectedMonth - 1)
                    }
                },
                onNextMonth = {
                    if (selectedMonth == 12) {
                        viewModel.setMonth(selectedYear + 1, 1)
                    } else {
                        viewModel.setMonth(selectedYear, selectedMonth + 1)
                    }
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "本月 ${stats.monthCount} 条 · 记录 ${stats.activeDays} 天 · ${stats.tagCount} 种标签",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            if (allMemories.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Edit,
                    title = "还没有留下记忆",
                    message = "把第一个想法、第一张照片、第一个地点留下来。",
                    primaryActionLabel = "记录第一条",
                    onPrimaryAction = onRecordClick,
                    modifier = Modifier.weight(1f)
                )
            } else {
                // 洞察（日历热力 / 情绪趋势 / 活跃统计）+ 时间线统一滚动，避免头重脚轻。
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (monthEmpty) {
                        // 本月无记录：直接给出引导空状态，再展示年度活跃热力，避免多张空卡片堆叠。
                        val jumpTarget = latestMonth?.takeIf { (year, month) ->
                            year != selectedYear || month != selectedMonth
                        }
                        item(key = "month-empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 20.dp, bottom = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (isCurrentMonth) "本月还没有记忆" else "${selectedMonth}月还没有记忆",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "把第一个想法、第一张照片、第一个地点留下来。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Button(
                                    onClick = onRecordClick,
                                    shape = RoundedCornerShape(AppRadius.chip)
                                ) {
                                    Text("记录第一条")
                                }
                                if (jumpTarget != null) {
                                    TextButton(onClick = { viewModel.setMonth(jumpTarget.first, jumpTarget.second) }) {
                                        Text("查看最近记录 · ${jumpTarget.first}年${jumpTarget.second}月")
                                    }
                                }
                            }
                        }
                        item(key = "activity") {
                            Spacer(modifier = Modifier.height(8.dp))
                            ActivityHeatmapCard(
                                year = selectedYear,
                                yearDayCounts = insights.yearDayCounts,
                                currentStreak = insights.currentStreak,
                                longestStreak = insights.longestStreak,
                                yearActiveDays = insights.yearActiveDays,
                                yearTotal = insights.yearTotal
                            )
                        }
                    } else {
                        item(key = "calendar") {
                            MonthCalendarCard(
                                year = selectedYear,
                                month = selectedMonth,
                                dayCounts = insights.dayCounts,
                                selectedDay = filteredDay,
                                onDayClick = { day -> viewModel.selectDay(day) },
                                onReportClick = { onReportClick(selectedYear, selectedMonth) }
                            )
                        }

                        item(key = "mood") {
                            Spacer(modifier = Modifier.height(12.dp))
                            MoodTrendCard(
                                monthSeries = insights.monthMood,
                                weekSeries = insights.weekMood,
                                onPointClick = { point ->
                                    val target = allMemories.firstOrNull { it.id.toString() == point.memoryId }
                                    if (target != null) {
                                        viewModel.selectMemory(target)
                                    } else {
                                        Toast.makeText(context, "对应记录已不存在，可能已被删除", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }

                        item(key = "activity") {
                            Spacer(modifier = Modifier.height(12.dp))
                            ActivityHeatmapCard(
                                year = selectedYear,
                                yearDayCounts = insights.yearDayCounts,
                                currentStreak = insights.currentStreak,
                                longestStreak = insights.longestStreak,
                                yearActiveDays = insights.yearActiveDays,
                                yearTotal = insights.yearTotal
                            )
                        }

                        if (filteredDay != null) {
                            item(key = "day-filter") {
                                Spacer(modifier = Modifier.height(16.dp))
                                DayFilterBanner(
                                    month = selectedMonth,
                                    day = filteredDay,
                                    count = dayMemories.size,
                                    onClear = { viewModel.clearDayFilter() }
                                )
                            }

                            item(key = "day-header") {
                                TimelineGroupHeader(
                                    title = "${selectedMonth}月${filteredDay}日",
                                    count = dayMemories.size
                                )
                            }
                            if (dayMemories.isEmpty()) {
                                item(key = "day-empty") {
                                    Text(
                                        text = "这一天已经没有记录了，点击上方「查看整月」返回。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 16.dp)
                                    )
                                }
                            } else {
                                items(
                                    items = dayMemories,
                                    key = { "day-${it.id}" }
                                ) { memory ->
                                    TimelineRecordCard(
                                        memory = memory,
                                        onClick = { viewModel.selectMemory(memory) }
                                    )
                                }
                            }
                        } else {
                            groupedMemories.forEach { group ->
                                item(key = "header-${group.title}") {
                                    TimelineGroupHeader(
                                        title = group.title,
                                        count = group.items.size
                                    )
                                }

                                items(
                                    items = group.items,
                                    key = { it.id.toString() }
                                ) { memory ->
                                    TimelineRecordCard(
                                        memory = memory,
                                        onClick = { viewModel.selectMemory(memory) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "bottom-spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val today = remember { LocalDate.now() }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = TimelineDateJumpPolicy.toUtcDateMillis(selectedYear, selectedMonth),
            yearRange = TimelineDateJumpPolicy.EARLIEST_YEAR..today.year,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        TimelineDateJumpPolicy.isSelectableDate(utcTimeMillis, today)
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val (year, month) = TimelineDateJumpPolicy.targetMonth(millis, today)
                            viewModel.setMonth(year, month)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("跳转")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消")
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "跳转到指定日期",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                showModeToggle = false
            )
        }
    }

    selectedMemory?.let { memory ->
        TimelineDetailSheet(
            memory = memory,
            onDismiss = { viewModel.selectMemory(null) },
            onShareClick = { memoryId ->
                viewModel.selectMemory(null)
                onShareClick(memoryId)
            },
            onEditClick = { memoryId ->
                // 进入详情页编辑（详情页含编辑/删除）。
                viewModel.selectMemory(null)
                onMemoryClick(memoryId)
            },
            onDeleteClick = { memoryId ->
                pendingDeleteMemoryId = memoryId
            }
        )
    }

    pendingDeleteMemoryId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMemoryId = null },
            title = { Text("删除记忆") },
            text = { Text("确定删除这条记忆吗？附件与人物关联将一并移除，且无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteMemoryId = null
                    viewModel.deleteMemory(id)
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMemoryId = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun DayFilterBanner(
    month: Int,
    day: Int,
    count: Int,
    onClear: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "仅看 ${month}月${day}日 · ${count} 条记录",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClear) {
                Text(
                    text = "查看整月",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun TimelineGroupHeader(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$count 条",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(10.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineRecordCard(
    memory: Memory,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            val timeFormat = SimpleDateFormat("HH:mm", Locale.CHINA)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = timeFormat.format(memory.createdAt),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (memory.isFavorite) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = "已收藏",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                memory.moodTag?.let { mood ->
                    Text(
                        text = mood,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val cover = memory.attachments.firstOrNull {
                it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO
            }
            if (cover != null) {
                val coverFile = remember(cover.path) { AttachmentStore.resolveFile(cover.path) }
                if (coverFile.exists()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    PhotoThumbnail(
                        path = cover.path,
                        thumbnailPath = cover.thumbnailPath,
                        contentDescription = "记忆照片",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }

            if (memory.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = rememberMarkdownText(memory.text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val musicText = memory.music?.let { music ->
                listOf(music.title.trim(), music.artist.trim())
                    .filter { it.isNotEmpty() }
                    .joinToString(" - ")
                    .takeIf { it.isNotEmpty() }
            }
            if (musicText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = "背景音乐",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = musicText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (memory.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    memory.tags.take(3).forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val location = memory.locationName
            val peopleText = if (memory.people.isNotEmpty()) {
                val names = memory.people.take(3).joinToString("、") { it.name }
                if (memory.people.size > 3) "$names 等${memory.people.size}人" else names
            } else {
                null
            }
            if (location != null || peopleText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (location != null) Icons.Outlined.LocationOn else Icons.Outlined.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = listOfNotNull(location, peopleText).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
