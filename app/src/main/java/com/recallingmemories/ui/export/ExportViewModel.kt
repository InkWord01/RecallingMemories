package com.recallingmemories.ui.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.ExportPreview
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.ExportDateRangePolicy
import com.recallingmemories.domain.usecase.ExportDateRangePreset
import com.recallingmemories.domain.usecase.ExportPolicy
import com.recallingmemories.service.JsonExporter
import com.recallingmemories.service.MarkdownExporter
import com.recallingmemories.service.PdfExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

data class ExportProgress(
    val format: String,
    val progress: Float
)

@HiltViewModel
class ExportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val memoryRepository: MemoryRepository,
    private val markdownExporter: MarkdownExporter,
    private val jsonExporter: JsonExporter,
    private val pdfExporter: PdfExporter
) : ViewModel() {

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportProgress = MutableStateFlow<ExportProgress?>(null)
    val exportProgress: StateFlow<ExportProgress?> = _exportProgress.asStateFlow()

    private val _exportResult = MutableStateFlow<ExportResult?>(null)
    val exportResult: StateFlow<ExportResult?> = _exportResult.asStateFlow()

    private val _contentOptions = MutableStateFlow(ExportContentOptions())
    val contentOptions: StateFlow<ExportContentOptions> = _contentOptions.asStateFlow()

    // 导出日期范围：保存 DatePicker 返回的 UTC 日期毫秒，过滤时转换为本地日期的起止边界。
    private val _startDate = MutableStateFlow<Long?>(null)
    val startDate: StateFlow<Long?> = _startDate.asStateFlow()
    private val _endDate = MutableStateFlow<Long?>(null)
    val endDate: StateFlow<Long?> = _endDate.asStateFlow()

    /** 导出前实时预览；null 表示仍在统计当前筛选条件下的导出内容。 */
    val exportPreview: StateFlow<ExportPreview?> = combine(
        memoryRepository.getAllWithRelations(),
        _startDate,
        _endDate,
        _contentOptions
    ) { rows, start, end, options ->
        val memories = rows.map { MemoryMapper.toDomain(it) }
        val filtered = ExportPolicy.filterByDateRange(
            memories = memories,
            startInclusive = start?.let(::toLocalDayStartMillis),
            endInclusive = end?.let(::toLocalDayEndMillis)
        )
        ExportPolicy.preview(filtered, options)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var exportJob: Job? = null

    fun setStartDate(timestamp: Long?) { _startDate.value = timestamp }
    fun setEndDate(timestamp: Long?) { _endDate.value = timestamp }
    fun clearDateRange() { _startDate.value = null; _endDate.value = null }

    /** 快捷设置本月/今年闭区间（按 DatePicker 的 UTC 零点语义写入）。 */
    fun setDateRangePreset(preset: ExportDateRangePreset) {
        val range = ExportDateRangePolicy.rangeFor(preset, LocalDate.now())
        _startDate.value = ExportDateRangePolicy.toUtcDatePickerMillis(range.start)
        _endDate.value = ExportDateRangePolicy.toUtcDatePickerMillis(range.endInclusive)
    }

    fun setContentOptions(options: ExportContentOptions) {
        _contentOptions.value = options
    }

    /** 按当前日期范围加载并过滤记忆（闭区间：本地起始日 00:00:00.000 到结束日 23:59:59.999）。 */
    private suspend fun loadFilteredMemories(): List<Memory> {
        val start = _startDate.value?.let(::toLocalDayStartMillis)
        val end = _endDate.value?.let(::toLocalDayEndMillis)
        return ExportPolicy.filterByDateRange(
            memories = memoryRepository.getAllWithRelations().first()
                .map { MemoryMapper.toDomain(it) },
            startInclusive = start,
            endInclusive = end
        )
    }

    /** Material3 DatePicker 返回的是所选日期在 UTC 时区的 00:00，这里映射为用户本地时区的当天起点。 */
    private fun toLocalDayStartMillis(utcDateMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcDateMillis
        }
        return Calendar.getInstance().apply {
            clear()
            set(
                utc.get(Calendar.YEAR),
                utc.get(Calendar.MONTH),
                utc.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun toLocalDayEndMillis(utcDateMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcDateMillis
        }
        return Calendar.getInstance().apply {
            clear()
            set(
                utc.get(Calendar.YEAR),
                utc.get(Calendar.MONTH),
                utc.get(Calendar.DAY_OF_MONTH),
                23, 59, 59
            )
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    private fun exportDir(): File = File(context.filesDir, "exports").apply { mkdirs() }

    private fun timestampName(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())

    fun cancelExport() {
        exportJob?.cancel()
    }

    private fun startExport(
        format: String,
        block: suspend ((Float) -> Unit) -> ExportResult
    ) {
        if (_isExporting.value) return
        exportJob = viewModelScope.launch {
            _isExporting.value = true
            _exportProgress.value = ExportProgress(format, 0f)
            try {
                val result = withContext(Dispatchers.IO) {
                    block { progress ->
                        _exportProgress.value = ExportProgress(format, progress.coerceIn(0f, 1f))
                    }
                }
                _exportResult.value = result
            } catch (e: CancellationException) {
                _exportResult.value = ExportResult(false, "已取消导出")
                throw e
            } catch (e: Exception) {
                _exportResult.value = ExportResult(false, "导出失败: ${e.message ?: "未知错误"}")
            } finally {
                _isExporting.value = false
                _exportProgress.value = null
                exportJob = null
            }
        }
    }

    private suspend fun writeTextExport(
        prefix: String,
        extension: String,
        content: String,
        successMessage: String,
        updateProgress: (Float) -> Unit
    ): ExportResult {
        val stamp = timestampName()
        val dir = exportDir()
        val finalFile = File(dir, "拾忆导出_${prefix}_$stamp.$extension")
        val tempFile = File(dir, ".$stamp.$prefix.$extension.part")
        return try {
            tempFile.writeText(content, Charsets.UTF_8)
            currentCoroutineContext().ensureActive()
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            updateProgress(1f)
            ExportResult(true, successMessage, finalFile.absolutePath)
        } catch (e: Exception) {
            tempFile.delete()
            finalFile.delete()
            throw e
        }
    }

    fun exportMarkdown() {
        val options = _contentOptions.value
        startExport("Markdown") { updateProgress ->
            val memories = loadFilteredMemories()
            if (memories.isEmpty()) {
                ExportResult(false, "所选范围内没有可导出的记忆")
            } else {
                updateProgress(0.25f)
                val markdown = markdownExporter.export(memories, options)
                currentCoroutineContext().ensureActive()
                updateProgress(0.65f)
                writeTextExport(
                    prefix = "Markdown",
                    extension = "md",
                    content = markdown,
                    successMessage = "Markdown 导出成功",
                    updateProgress = updateProgress
                )
            }
        }
    }

    fun exportJson() {
        val options = _contentOptions.value
        startExport("JSON") { updateProgress ->
            val memories = loadFilteredMemories()
            if (memories.isEmpty()) {
                ExportResult(false, "所选范围内没有可导出的记忆")
            } else {
                updateProgress(0.2f)
                val json = jsonExporter.export(
                    memories = memories,
                    options = options,
                    filesDir = context.filesDir.absolutePath
                )
                currentCoroutineContext().ensureActive()
                updateProgress(0.65f)
                writeTextExport(
                    prefix = "JSON",
                    extension = "json",
                    content = json,
                    successMessage = "JSON 导出成功",
                    updateProgress = updateProgress
                )
            }
        }
    }

    fun exportPdf() {
        val options = _contentOptions.value
        startExport("PDF") { updateProgress ->
            val memories = loadFilteredMemories()
            if (memories.isEmpty()) {
                ExportResult(false, "所选范围内没有可导出的记忆")
            } else {
                val pdfPath = pdfExporter.export(
                    memories = memories,
                    options = options,
                    onProgress = { progress -> updateProgress(progress) }
                )
                if (pdfPath != null) {
                    ExportResult(true, "PDF 回忆书导出成功", pdfPath)
                } else {
                    ExportResult(false, "PDF 导出失败")
                }
            }
        }
    }

    fun clearResult() {
        _exportResult.value = null
    }

    private fun mimeTypeFor(file: File): String = when (file.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "md" -> "text/markdown"
        "json" -> "application/json"
        else -> "*/*"
    }

    /** 直接打开已导出的文件（PDF/Markdown/JSON），失败时返回 false 由界面提示。 */
    fun openFile(filePath: String): Boolean {
        val file = File(filePath)
        if (!file.exists() || !file.isFile) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeTypeFor(file))
                clipData = ClipData.newRawUri("导出文件", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, "打开导出文件").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.isSuccess
    }

    /** 分享已导出的文件（不再重复导出）。 */
    fun shareFile(filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeTypeFor(file)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("导出文件", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "分享到").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    /** 删除导出文件，仅允许删除 exports 目录内的文件。 */
    fun deleteExportFile(filePath: String): Boolean {
        return try {
            val root = exportDir().canonicalFile
            val target = File(filePath).canonicalFile
            if (!target.path.startsWith(root.path + File.separator)) return false
            val deleted = !target.exists() || target.delete()
            if (deleted && _exportResult.value?.filePath == filePath) {
                _exportResult.value = null
            }
            deleted
        } catch (e: Exception) {
            false
        }
    }
}

data class ExportResult(
    val success: Boolean,
    val message: String,
    val filePath: String? = null
)