package com.recallingmemories.ui.export

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.domain.usecase.ExportDateRangePreset
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(
    onBackClick: () -> Unit = {},
    viewModel: ExportViewModel = hiltViewModel()
) {
    val isExporting by viewModel.isExporting.collectAsState()
    val exportProgress by viewModel.exportProgress.collectAsState()
    val exportResult by viewModel.exportResult.collectAsState()
    val startDate by viewModel.startDate.collectAsState()
    val endDate by viewModel.endDate.collectAsState()
    val contentOptions by viewModel.contentOptions.collectAsState()
    val exportPreview by viewModel.exportPreview.collectAsState()
    val invalidDateRange = startDate?.let { start -> endDate?.let { end -> start > end } } == true
    val previewDetails = remember(exportPreview, contentOptions) {
        val preview = exportPreview ?: return@remember ""
        buildList {
            if (contentOptions.favoritesOnly) add("收藏 ${preview.favoriteCount} 条")
            if (contentOptions.includePhotos) add("照片/视频 ${preview.visualCount} 个")
            if (contentOptions.includeAudio) add("语音 ${preview.audioCount} 段")
            if (contentOptions.includePeople) add("含人物 ${preview.peopleMemoryCount} 条")
            if (contentOptions.includeLocation) add("含地点 ${preview.locationMemoryCount} 条")
        }.joinToString(" · ").ifEmpty { "仅文字、日期、心情与标签" }
    }
    val context = LocalContext.current
    val dateFmt = remember { java.text.SimpleDateFormat("yyyy/M/d", Locale.CHINA) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var pendingDeletePath by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("数据导出") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "导出您的记忆",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "PDF 自动生成封面、目录、照片网格与页码",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 日期范围筛选（可选）：默认全量，选了起止则只导出该闭区间内的记忆。
            SectionLabel("导出范围")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = startDate?.let { "起：${dateFmt.format(java.util.Date(it))}" } ?: "起始时间"
                    )
                }
                OutlinedButton(
                    onClick = { showEndPicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = endDate?.let { "止：${dateFmt.format(java.util.Date(it))}" } ?: "结束时间"
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                TextButton(onClick = { viewModel.setDateRangePreset(ExportDateRangePreset.THIS_MONTH) }) {
                    Text("本月", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { viewModel.setDateRangePreset(ExportDateRangePreset.THIS_YEAR) }) {
                    Text("今年", style = MaterialTheme.typography.labelMedium)
                }
                if (startDate != null || endDate != null) {
                    TextButton(onClick = { viewModel.clearDateRange() }) {
                        Text("清除范围（导出全部）", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            SectionLabel("导出内容")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                ContentOptionChip(
                    label = "照片/视频",
                    checked = contentOptions.includePhotos,
                    onToggle = {
                        viewModel.setContentOptions(
                            contentOptions.copy(includePhotos = !contentOptions.includePhotos)
                        )
                    }
                )
                ContentOptionChip(
                    label = "语音",
                    checked = contentOptions.includeAudio,
                    onToggle = {
                        viewModel.setContentOptions(
                            contentOptions.copy(includeAudio = !contentOptions.includeAudio)
                        )
                    }
                )
                ContentOptionChip(
                    label = "地点",
                    checked = contentOptions.includeLocation,
                    onToggle = {
                        viewModel.setContentOptions(
                            contentOptions.copy(includeLocation = !contentOptions.includeLocation)
                        )
                    }
                )
                ContentOptionChip(
                    label = "人物",
                    checked = contentOptions.includePeople,
                    onToggle = {
                        viewModel.setContentOptions(
                            contentOptions.copy(includePeople = !contentOptions.includePeople)
                        )
                    }
                )
                ContentOptionChip(
                    label = "仅收藏",
                    checked = contentOptions.favoritesOnly,
                    onToggle = {
                        viewModel.setContentOptions(
                            contentOptions.copy(favoritesOnly = !contentOptions.favoritesOnly)
                        )
                    }
                )
            }
            Text(
                text = "当前${if (contentOptions.favoritesOnly) "仅导出收藏记忆" else "导出全部记忆"}，包含：${contentOptions.enabledSummary}（未勾选的内容不会出现在任何导出格式中）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            val preview = exportPreview
            val canExport = !isExporting && preview != null && preview.memoryCount > 0
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        text = when {
                            invalidDateRange -> "起始日期晚于结束日期，请调整导出范围"
                            preview == null -> "正在统计可导出的记忆…"
                            preview.memoryCount == 0 -> "当前筛选条件下没有可导出的记忆"
                            else -> buildString {
                                append("将导出 ${preview.memoryCount} 条记忆")
                                if (!contentOptions.favoritesOnly && preview.favoriteCount > 0) {
                                    append("（其中收藏 ${preview.favoriteCount} 条）")
                                }
                            }
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (invalidDateRange || (preview != null && preview.memoryCount == 0)) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (!invalidDateRange && preview != null && preview.memoryCount > 0 && previewDetails.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = previewDetails,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = "视频随「照片/视频」包含：本地备份会打包视频原文件，JSON/Markdown 记录视频信息与时长；视频体积可能较大，请预留足够存储空间。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))
            SectionLabel("导出格式")

            Button(
                onClick = { viewModel.exportPdf() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                enabled = canExport,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("导出 PDF 回忆书")
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.exportMarkdown() },
                    modifier = Modifier.weight(1f),
                    enabled = canExport
                ) {
                    Text("导出 Markdown")
                }
                OutlinedButton(
                    onClick = { viewModel.exportJson() },
                    modifier = Modifier.weight(1f),
                    enabled = canExport
                ) {
                    Text("导出 JSON")
                }
            }

            if (isExporting) {
                Spacer(modifier = Modifier.height(14.dp))
                ExportProgressCard(
                    format = exportProgress?.format ?: "",
                    progress = exportProgress?.progress ?: 0f,
                    onCancel = viewModel::cancelExport
                )
            }

            // 导出结果卡片：展示文件路径，提供打开 / 分享 / 删除 / 复制路径。
            exportResult?.let { result ->
                Spacer(modifier = Modifier.height(18.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = if (result.success) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (result.success) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                        result.filePath?.let { path ->
                            val sizeText = remember(path) {
                                File(path).takeIf { it.exists() }?.let { formatFileSize(it.length()) }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = path,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            sizeText?.let {
                                Text(
                                    text = "文件大小：$it",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (!viewModel.openFile(path)) {
                                            Toast.makeText(
                                                context,
                                                "未找到可打开该文件的应用",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Text("打开")
                                }
                                OutlinedButton(onClick = { viewModel.shareFile(path) }) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("分享")
                                }
                                OutlinedButton(
                                    onClick = { pendingDeletePath = path },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text("删除")
                                }
                                TextButton(
                                    onClick = {
                                        copyPathToClipboard(context, path)
                                        Toast.makeText(context, "路径已复制", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Text("复制路径")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "导出内容：文字、日期、心情、标签，以及勾选的照片/语音/地点/人物；PDF 会按月份生成目录并在页脚显示页码。",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startDate)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { viewModel.setStartDate(it) }
                    showStartPicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("取消") }
            }
        ) { DatePicker(state = state) }
    }

    if (showEndPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endDate)
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { viewModel.setEndDate(it) }
                    showEndPicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) { Text("取消") }
            }
        ) { DatePicker(state = state) }
    }

    pendingDeletePath?.let { path ->
        AlertDialog(
            onDismissRequest = { pendingDeletePath = null },
            title = { Text("删除导出文件") },
            text = { Text("确定删除这个导出文件吗？删除后无法恢复，已导出的记忆不会受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    val target = path
                    pendingDeletePath = null
                    val ok = viewModel.deleteExportFile(target)
                    Toast.makeText(
                        context,
                        if (ok) "已删除导出文件" else "删除失败，请重试",
                        Toast.LENGTH_SHORT
                    ).show()
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePath = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun ContentOptionChip(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    FilterChip(
        selected = checked,
        onClick = onToggle,
        label = { Text(label) },
        leadingIcon = if (checked) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        }
    )
}

@Composable
private fun ExportProgressCard(
    format: String,
    progress: Float,
    onCancel: () -> Unit
) {
    val safeProgress = progress.coerceIn(0f, 1f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "正在导出 ${format.ifBlank { "文件" }}…",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(safeProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(safeProgress.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (format == "PDF") {
                    "正在排版封面、目录与正文并处理照片，请稍候…"
                } else {
                    "正在整理记忆数据并写入文件…"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onCancel,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("取消导出")
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}

private fun copyPathToClipboard(context: Context, path: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("导出文件路径", path))
}