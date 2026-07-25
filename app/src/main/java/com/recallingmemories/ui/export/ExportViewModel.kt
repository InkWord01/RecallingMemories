package com.recallingmemories.ui.export

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.service.MarkdownExporter
import com.recallingmemories.service.PdfExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    fun exportMarkdown() {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                // 用 first() 只取一次最新数据，避免对热 Flow collect 永久挂起、
                // 每次 DB 变动都重复写文件。
                val memories = memoryRepository.getAllWithRelations().first()
                    .map { MemoryMapper.toDomain(it) }
                val markdown = markdownExporter.export(memories)

                val fileName = "拾忆导出_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())}.md"
                val exportFile = File(File(context.filesDir, "exports").apply { mkdirs() }, fileName)
                exportFile.writeText(markdown)

                _exportResult.value = ExportResult(
                    success = true,
                    message = "导出成功",
                    filePath = exportFile.absolutePath
                )
            } catch (e: Exception) {
                _exportResult.value = ExportResult(
                    success = false,
                    message = "导出失败: ${e.message}"
                )
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun shareExport() {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val memories = memoryRepository.getAllWithRelations().first()
                    .map { MemoryMapper.toDomain(it) }
                val markdown = markdownExporter.export(memories)

                val fileName = "拾忆导出_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())}.md"
                val exportFile = File(File(context.filesDir, "exports").apply { mkdirs() }, fileName)
                exportFile.writeText(markdown)

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    exportFile
                )

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "分享到"))

                _exportResult.value = ExportResult(
                    success = true,
                    message = "分享成功",
                    filePath = exportFile.absolutePath
                )
            } catch (e: Exception) {
                _exportResult.value = ExportResult(
                    success = false,
                    message = "分享失败: ${e.message}"
                )
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportPdf() {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val memories = memoryRepository.getAllWithRelations().first()
                    .map { MemoryMapper.toDomain(it) }
                val pdfPath = pdfExporter.export(memories)

                _exportResult.value = if (pdfPath != null) {
                    ExportResult(success = true, message = "PDF 导出成功", filePath = pdfPath)
                } else {
                    ExportResult(success = false, message = "PDF 导出失败")
                }
            } catch (e: Exception) {
                _exportResult.value = ExportResult(
                    success = false,
                    message = "PDF 导出失败: ${e.message}"
                )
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
