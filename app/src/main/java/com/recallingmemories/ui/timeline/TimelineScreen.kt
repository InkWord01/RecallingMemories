package com.recallingmemories.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.ui.component.EmptyStateView
import com.recallingmemories.ui.component.MonthSelector
import com.recallingmemories.ui.component.RecordHeader
import com.recallingmemories.ui.component.StatChip
import com.recallingmemories.ui.theme.AppRadius
import com.recallingmemories.ui.theme.AppSpacing
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    onMemoryClick: (String) -> Unit = {},
    onSearchClick: () -> Unit = {},
    onShareClick: (String) -> Unit = {},
    onRecordClick: () -> Unit = {},
    onMoreNavigate: (String) -> Unit = {},
    viewModel: TimelineViewModel = hiltViewModel()
) {
    val groupedMemories by viewModel.groupedMemories.collectAsState()
    val selectedYear by viewModel.selectedYear.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val selectedMemory by viewModel.selectedMemory.collectAsState()
    var showMoreMenu by remember { mutableStateOf(false) }
    // 待删除确认的记忆 id（来自详情 sheet 的删除按钮）。
    var pendingDeleteMemoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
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
                        text = { Text("云同步设置") },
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
            // 统计栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip(
                    number = "${groupedMemories.sumOf { it.items.size }}",
                    label = "本月记录",
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    number = "${groupedMemories.size}",
                    label = "记录天数",
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    number = "${groupedMemories.flatMap { it.items }.flatMap { it.tags }.distinct().size}",
                    label = "标签种类",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 月份选择器
            val now = remember {
                val c = java.util.Calendar.getInstance()
                c.get(java.util.Calendar.YEAR) to (c.get(java.util.Calendar.MONTH) + 1)
            }
            val canGoNext = selectedYear < now.first || (selectedYear == now.first && selectedMonth < now.second)
            MonthSelector(
                year = selectedYear,
                month = selectedMonth,
                canGoNext = canGoNext,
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

            Spacer(modifier = Modifier.height(24.dp))

            if (groupedMemories.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Edit,
                    title = "本月还没有记忆",
                    message = "把第一个想法、第一张照片、第一个地点留下来。",
                    primaryActionLabel = "记录第一条",
                    onPrimaryAction = onRecordClick,
                    modifier = Modifier.weight(1f)
                )
            } else {
                // 时间线
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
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

                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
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
private fun TimelineGroupHeader(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(15.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$count 条",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(100.dp)
                )
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineRecordCard(
    memory: Memory,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 7.dp)
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            val timeFormat = SimpleDateFormat("HH:mm", Locale.CHINA)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeFormat.format(memory.createdAt),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (memory.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = memory.text,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (memory.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    memory.tags.take(3).forEach { tag ->
                        Text(
                            text = tag,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(100.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                memory.locationName?.let { location ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = location,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                memory.moodTag?.let { mood ->
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mood.first().toString(),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
