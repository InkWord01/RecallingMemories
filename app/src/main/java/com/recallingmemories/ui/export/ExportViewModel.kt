package com.recallingmemories.ui.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.service.MarkdownExporter
import com.recallingmemories.service.PdfExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

@HiltViewModel
class ExportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val memoryRepository: MemoryRepository,
    private val markdownExporter: MarkdownExporter,
    private val pdfExporter: PdfExporter
) : ViewModel() {

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportResult = MutableStateFlow<ExportResult?>(null)
    val exportResult: StateFlow<ExportResult?> = _exportResult.asStateFlow()

    // 导出日期范围：保存 DatePicker 返回的 UTC 日期毫秒，过滤时转换为本地日期的起止边界。
    private val _startDate = MutableStateFlow<Long?>(null)
    val startDate: StateFlow<Long?> = _startDate.asStateFlow()
    private val _endDate = MutableStateFlow<Long?>(null)
    val endDate: StateFlow<Long?> = _endDate.asStateFlow()

    fun setStartDate(timestamp: Long?) { _startDate.value = timestamp }
    fun setEndDate(timestamp: Long?) { _endDate.value = timestamp }
    fun clearDateRange() { _startDate.value = null; _endDate.value = null }

    /** 按当前日期范围加载并过滤记忆（闭区间：本地起始日 00:00:00.000 到结束日 23:59:59.999）。 */
    private suspend fun loadFilteredMemories(): List<Memory> {
        val start = _startDate.value?.let(::toLocalDayStartMillis)
        val end = _endDate.value?.let(::toLocalDayEndMillis)
        return memoryRepository.getAllWithRelations().first()
            .map { MemoryMapper.toDomain(it) }
            .filter { mem ->
                val t = mem.createdAt.time
                (start == null || t >= start) && (end == null || t <= end)
            }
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

    fun exportMarkdown() {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    // 用 first() 只取一次最新数据，避免对热 Flow collect 永久挂起。
                    val memories = loadFilteredMemories()
                    if (memories.isEmpty()) {
                        return@withContext ExportResult(false, "所选范围内没有可导出的记忆")
                    }
                    val markdown = markdownExporter.export(memories)
                    val exportFile = File(exportDir(), "拾忆导出_${timestampName()}.md")
                    exportFile.writeText(markdown)
                    ExportResult(true, "导出成功", exportFile.absolutePath)
                }
                _exportResult.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exportResult.value = ExportResult(false, "导出失败: ${e.message}")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun shareExport() {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val exportFile = withContext(Dispatchers.IO) {
                    val memories = loadFilteredMemories()
                    if (memories.isEmpty()) return@withContext null
                    val markdown = markdownExporter.export(memories)
                    val file = File(exportDir(), "拾忆导出_${timestampName()}.md")
                    file.writeText(markdown)
                    file
                }
                if (exportFile == null) {
                    _exportResult.value = ExportResult(false, "所选范围内没有可导出的记忆")
                    return@launch
                }
                val uri = withContext(Dispatchers.IO) {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        exportFile
                    )
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "分享到"))
                _exportResult.value = ExportResult(
                    success = true,
                    message = "已打开分享面板",
                    filePath = exportFile.absolutePath
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exportResult.value = ExportResult(false, "分享失败: ${e.message}")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportPdf() {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    val memories = loadFilteredMemories()
                    if (memories.isEmpty()) {
                        return@withContext ExportResult(false, "所选范围内没有可导出的记忆")
                    }
                    val pdfPath = pdfExporter.export(memories)
                    if (pdfPath != null) {
                        ExportResult(true, "PDF 导出成功", pdfPath)
                    } else {
                        ExportResult(false, "PDF 导出失败")
                    }
                }
                _exportResult.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exportResult.value = ExportResult(false, "PDF 导出失败: ${e.message}")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun clearResult() {
        _exportResult.value = null
    }

    /**
     * 分享已导出的文件（不再重复导出）。供导出结果卡片上的「分享」按钮调用。
     * 根据扩展名选择 MIME 类型。
     */
    fun shareFile(filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val mime = when (file.extension.lowercase()) {
            "pdf" -> "application/pdf"
            "md" -> "text/markdown"
            else -> "*/*"
        }
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "分享到"))
        }
    }
}

data class ExportResult(
    val success: Boolean,
    val message: String,
    val filePath: String? = null
)