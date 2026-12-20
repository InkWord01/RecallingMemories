package com.recallingmemories.ui.report

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.MemoryReport
import com.recallingmemories.domain.model.ReportCountItem
import com.recallingmemories.domain.model.ReportPeriodType
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.ReportPalette
import com.recallingmemories.service.ShareSheetHelper
import com.recallingmemories.ui.component.EmptyStateView
import com.recallingmemories.ui.component.RecappIcons
import com.recallingmemories.ui.component.recappBackground
import com.recallingmemories.ui.theme.AppRadius
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class ReportExportAction { SAVE, SHARE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    onBackClick: () -> Unit = {},
    onMemoryClick: (String) -> Unit = {},
    onRecordClick: () -> Unit = {},
    viewModel: ReportViewModel = hiltViewModel()
) {
    val periodType by viewModel.periodType.collectAsState()
    val selectedYear by viewModel.selectedYear.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val report by viewModel.report.collectAsState()
    val latestMonthPeriod by viewModel.latestMonthPeriod.collectAsState()
    val latestYearPeriod by viewModel.latestYearPeriod.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = remember { LocalDate.now() }
    val canGoNext = when (periodType) {
        ReportPeriodType.YEAR -> selectedYear < now.year
        ReportPeriodType.MONTH ->
            selectedYear < now.year ||
                (selectedYear == now.year && selectedMonth < now.monthValue)
    }
    val isCurrentPeriod = when (periodType) {
        ReportPeriodType.YEAR -> selectedYear == now.year
        ReportPeriodType.MONTH -> selectedYear == now.year && selectedMonth == now.monthValue
    }

    val colorScheme = MaterialTheme.colorScheme
    val palette = remember(colorScheme) {
        ReportPalette(
            background = colorScheme.background.toArgb(),
            surface = colorScheme.surface.toArgb(),
            surfaceVariant = colorScheme.surfaceVariant.toArgb(),
            primary = colorScheme.primary.toArgb(),
            onBackground = colorScheme.onBackground.toArgb(),
            onSurface = colorScheme.onSurface.toArgb(),
            onSurfaceVariant = colorScheme.onSurfaceVariant.toArgb(),
            outlineVariant = colorScheme.outlineVariant.toArgb()
        )
    }

    var exportingAction by remember { mutableStateOf<ReportExportAction?>(null) }
    var pendingGalleryData by remember { mutableStateOf<ByteArray?>(null) }
    var pendingGalleryName by remember { mutableStateOf("recalling_report.jpg") }

    fun saveImageToGallery(data: ByteArray, fileName: String) {
        scope.launch {
            val ok = ShareSheetHelper.saveToGallery(context, data, fileName)
            ShareSheetHelper.toastSaveResult(context, ok)
        }
    }

    val galleryPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val data = pendingGalleryData
        val fileName = pendingGalleryName
        pendingGalleryData = null
        if (granted && data != null) {
            saveImageToGallery(data, fileName)
        } else if (!granted) {
            Toast.makeText(context, "未授予存储权限，无法保存到相册", Toast.LENGTH_SHORT).show()
        }
    }

    fun startExport(action: ReportExportAction) {
        if (exportingAction != null) return
        exportingAction = action
        val fileLabel = when (periodType) {
            ReportPeriodType.YEAR -> "recalling_report_${selectedYear}"
            ReportPeriodType.MONTH -> "recalling_report_${selectedYear}_${selectedMonth}"
        }
        val fileName = "${fileLabel}_${System.currentTimeMillis()}.jpg"
        viewModel.renderReport(palette) { data ->
            exportingAction = null
            if (data == null) {
                Toast.makeText(context, "生成长图失败，请重试", Toast.LENGTH_SHORT).show()
                return@renderReport
            }
            when (action) {
                ReportExportAction.SAVE -> {
                    val needsLegacyPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) != PackageManager.PERMISSION_GRANTED
                    if (needsLegacyPermission) {
                        pendingGalleryData = data
                        pendingGalleryName = fileName
                        galleryPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        saveImageToGallery(data, fileName)
                    }
                }
                ReportExportAction.SHARE -> {
                    scope.launch {
                        val ok = ShareSheetHelper.shareImage(
                            context = context,
                            imageData = data,
                            title = "分享回忆报告",
                            fileName = fileName
                        )
                        if (!ok) {
                            Toast.makeText(context, "分享失败，请重试", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    val currentReport = report

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("回忆报告") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .recappBackground()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Spacer(modifier = Modifier.height(8.dp))
                PeriodTypeToggle(
                    selected = periodType,
                    onSelected = { viewModel.setPeriodType(it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                PeriodNavigator(
                    label = if (periodType == ReportPeriodType.YEAR) {
                        "${selectedYear} 年"
                    } else {
                        "${selectedYear} 年 ${selectedMonth} 月"
                    },
                    canGoNext = canGoNext,
                    showGoCurrent = !isCurrentPeriod,
                    goCurrentLabel = if (periodType == ReportPeriodType.YEAR) "回到今年" else "回到本月",
                    onPrevious = { viewModel.previousPeriod() },
                    onNext = { viewModel.nextPeriod() },
                    onGoCurrent = { viewModel.goCurrent() }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    !loaded || currentReport == null -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    currentReport.isEmpty -> {
                        val latestChoice = if (periodType == ReportPeriodType.YEAR) {
                            latestYearPeriod
                        } else {
                            latestMonthPeriod
                        }
                        val otherType = if (periodType == ReportPeriodType.YEAR) {
                            ReportPeriodType.MONTH
                        } else {
                            ReportPeriodType.YEAR
                        }
                        val title = if (periodType == ReportPeriodType.YEAR) {
                            "${selectedYear} 年还没有回忆"
                        } else {
                            "${selectedYear} 年 ${selectedMonth} 月还没有回忆"
                        }
                        if (latestChoice != null) {
                            val latestLabel = if (latestChoice.periodType == ReportPeriodType.YEAR) {
                                "查看最近有记录的年份 · ${latestChoice.year}年"
                            } else {
                                "查看最近有记录的月份 · ${latestChoice.year}年${latestChoice.month}月"
                            }
                            EmptyStateView(
                                icon = RecappIcons.Hourglass,
                                title = title,
                                message = "先去记下一点什么，回忆报告会在这里等你回来。",
                                primaryActionLabel = latestLabel,
                                onPrimaryAction = { viewModel.jumpToLatest() },
                                secondaryActionLabel = "切换到${otherType.label}报告",
                                onSecondaryAction = { viewModel.setPeriodType(otherType) }
                            )
                        } else {
                            EmptyStateView(
                                icon = RecappIcons.Hourglass,
                                title = title,
                                message = "还没有任何记忆，记录第一条后就能生成属于你的回忆报告。",
                                primaryActionLabel = "记录第一条",
                                onPrimaryAction = onRecordClick,
                                secondaryActionLabel = "切换到${otherType.label}报告",
                                onSecondaryAction = { viewModel.setPeriodType(otherType) }
                            )
                        }
                    }
                    else -> {
                        ReportContent(
                            report = currentReport,
                            onMemoryClick = onMemoryClick
                        )
                    }
                }
            }

            if (currentReport != null && !currentReport.isEmpty) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { startExport(ReportExportAction.SAVE) },
                            enabled = exportingAction == null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            if (exportingAction == ReportExportAction.SAVE) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("生成长图中…")
                            } else {
                                Text("保存长图")
                            }
                        }
                        Button(
                            onClick = { startExport(ReportExportAction.SHARE) },
                            enabled = exportingAction == null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            if (exportingAction == ReportExportAction.SHARE) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("生成长图中…")
                            } else {
                                Text("分享报告")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodTypeToggle(
    selected: ReportPeriodType,
    onSelected: (ReportPeriodType) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ReportPeriodType.entries.forEach { type ->
            val isSelected = type == selected
            Surface(
                onClick = { onSelected(type) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp),
                shape = RoundedCornerShape(50.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${type.label}报告",
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodNavigator(
    label: String,
    canGoNext: Boolean,
    showGoCurrent: Boolean,
    goCurrentLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onGoCurrent: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Surface(
            onClick = onPrevious,
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(AppRadius.navBar),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "上一个周期",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = label,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        )

        Surface(
            onClick = { if (canGoNext) onNext() },
            enabled = canGoNext,
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(AppRadius.navBar),
            color = if (canGoNext) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            }
        ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "下一个周期",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (canGoNext) 1f else 0.35f
                    ),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (showGoCurrent) {
            TextButton(
                onClick = onGoCurrent,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = goCurrentLabel,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ReportContent(
    report: MemoryReport,
    onMemoryClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "summary") { SummaryCard(report) }
        item(key = "metrics") { MetricsSection(report) }
        item(key = "tags") {
            RankCard(
                title = "高频标签 Top 5",
                emptyText = "这段时间还没有添加标签",
                items = report.topTags
            )
        }
        item(key = "people") {
            RankCard(
                title = "最常同行 Top 5",
                emptyText = "这段时间还没有关联同行的人",
                items = report.topPeople
            )
        }
        item(key = "weather") {
            RankCard(
                title = "天气分布 Top 5",
                emptyText = "这段时间还没有记录天气",
                items = report.topWeather
            )
        }
        item(key = "mood") { MoodTrendCard(report) }
        item(key = "photos") { PhotoWallCard(report, onMemoryClick) }
    }
}

@Composable
private fun SummaryCard(report: MemoryReport) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.periodTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (report.periodType == ReportPeriodType.YEAR) "年度报告" else "月度报告",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(100.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = report.summaryTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = report.summary,
                style = MaterialTheme.typography.bodyLarge,
                lineHeight = 25.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MetricsSection(report: MemoryReport) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(
                number = report.memoryCount,
                unit = "条",
                label = "记忆",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                number = report.activeDays,
                unit = "天",
                label = "记录天数",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(
                number = report.photoCount,
                unit = "张",
                label = "照片",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                number = report.audioCount,
                unit = "条",
                label = "语音",
                modifier = Modifier.weight(1f)
            )
        }
        ActivePeriodCard(report)
    }
}

@Composable
private fun MetricCard(
    number: Int,
    unit: String,
    label: String,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = number.toString(),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unit,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ActivePeriodCard(report: MemoryReport) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "常记录时段",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (report.activePeriodLabel != null) {
                        "${report.activePeriodLabel} · ${report.activePeriodRange.orEmpty()}"
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (report.activePeriodLabel != null) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "占 ${report.activePeriodShare}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RankCard(
    title: String,
    emptyText: String,
    items: List<ReportCountItem>
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (items.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${item.count} 次",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodTrendCard(report: MemoryReport) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = "情绪趋势",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (report.moodPoints.isEmpty()) {
                Text(
                    text = "还没有带心情的记录，记录时选一个心情就能看到变化。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "平均 ${report.moodAverage ?: 0} 分 · ${report.moodTotalCount} 条带心情记录",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                ReportMoodChart(
                    report = report,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                val axisLabels = when (report.periodType) {
                    ReportPeriodType.YEAR -> listOf("1月", "6月", "12月")
                    ReportPeriodType.MONTH -> {
                        val days = report.moodAxisCount.coerceAtLeast(1)
                        listOf("1日", "${(days + 1) / 2}日", "${days}日")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    axisLabels.forEach { label ->
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMoodChart(
    report: MemoryReport,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val dotInner = MaterialTheme.colorScheme.surfaceVariant
    val axisCount = report.moodAxisCount.coerceAtLeast(1)
    val chartDescription = "情绪趋势图，平均 ${report.moodAverage ?: 0} 分，共 ${report.moodTotalCount} 条带心情记录"
    Canvas(
        modifier = modifier.semantics { contentDescription = chartDescription }
    ) {
        val width = size.width
        val height = size.height
        val slotWidth = width / axisCount

        listOf(25, 50, 75).forEach { score ->
            val gy = (1f - score / 100f) * height
            drawLine(
                color = gridColor,
                start = Offset(0f, gy),
                end = Offset(width, gy),
                strokeWidth = 1.dp.toPx()
            )
        }
        drawLine(
            color = gridColor,
            start = Offset(0f, height),
            end = Offset(width, height),
            strokeWidth = 1.dp.toPx()
        )

        val coords = report.moodPoints.map { point ->
            val slot = point.slot.coerceIn(0, axisCount - 1)
            val cx = (slot + 0.5f) * slotWidth
            val cy = (1f - point.score.coerceIn(0, 100) / 100f) * height
            Offset(cx, cy)
        }
        if (coords.size > 1) {
            val areaPath = Path().apply {
                moveTo(coords.first().x, height)
                coords.forEach { lineTo(it.x, it.y) }
                lineTo(coords.last().x, height)
                close()
            }
            drawPath(areaPath, color = primary.copy(alpha = 0.14f))
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                coords.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = linePath,
                color = primary,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
        coords.forEach { point ->
            drawCircle(color = primary, radius = 4.dp.toPx(), center = point)
            drawCircle(color = dotInner, radius = 1.5.dp.toPx(), center = point)
        }
    }
}

@Composable
private fun PhotoWallCard(
    report: MemoryReport,
    onMemoryClick: (String) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = "记忆照片墙",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (report.photos.isEmpty()) {
                    "还没有照片，文字也值得被记住。"
                } else {
                    "从这段时间选出 ${report.photos.size} 张代表照片 · 点击查看记忆"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (report.photos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                val rows = report.photos.chunked(3)
                rows.forEachIndexed { rowIndex, rowPhotos ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPhotos.forEach { photo ->
                            val file = remember(photo.path) { AttachmentStore.resolveFile(photo.path) }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                                    .clickable { onMemoryClick(photo.memoryId) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (file.exists()) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = "记忆照片",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = "照片",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        repeat(3 - rowPhotos.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    if (rowIndex < rows.lastIndex) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}