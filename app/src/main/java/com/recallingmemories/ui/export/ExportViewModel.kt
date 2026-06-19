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
                val entities = memoryRepository.getAllWithRelations()
                entities.collect { entityList ->
                    val memories = entityList.map { MemoryMapper.toDomain(it) }
                    val markdown = markdownExporter.export(memories)

                    val fileName = "拾忆导出_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())}.md"
                    val file = File(context.filesDir, "exports").apply { mkdirs() }
                    val exportFile = File(file, fileName)
                    exportFile.writeText(markdown)

                    _exportResult.value = ExportResult(
                        success = true,
                        message = "导出成功",
                        filePath = exportFile.absolutePath
                    )
                    _isExporting.value = false
                }
            } catch (e: Exception) {
                _exportResult.value = ExportResult(
                    success = false,
                    message = "导出失败: ${e.message}"
                )
                _isExporting.value = false
            }
        }
    }

    fun shareExport() {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val entities = memoryRepository.getAllWithRelations()
                entities.collect { entityList ->
                    val memories = entityList.map { MemoryMapper.toDomain(it) }
                    val markdown = markdownExporter.export(memories)

                    val fileName = "拾忆导出_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())}.md"
                    val file = File(context.filesDir, "exports").apply { mkdirs() }
                    val exportFile = File(file, fileName)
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
                    _isExporting.value = false
                }
            } catch (e: Exception) {
                _exportResult.value = ExportResult(
                    success = false,
                    message = "分享失败: ${e.message}"
                )
                _isExporting.value = false
            }
        }
    }

    fun exportPdf() {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val entities = memoryRepository.getAllWithRelations()
                entities.collect { entityList ->
                    val memories = entityList.map { MemoryMapper.toDomain(it) }
                    val pdfPath = pdfExporter.export(memories)

                    if (pdfPath != null) {
                        _exportResult.value = ExportResult(
                            success = true,
                            message = "PDF 导出成功",
                            filePath = pdfPath
                        )
                    } else {
                        _exportResult.value = ExportResult(
                            success = false,
                            message = "PDF 导出失败"
                        )
                    }
                    _isExporting.value = false
                }
            } catch (e: Exception) {
                _exportResult.value = ExportResult(
                    success = false,
                    message = "PDF 导出失败: ${e.message}"
                )
                _isExporting.value = false
            }
        }
    }

    fun clearResult() {
        _exportResult.value = null
    }
}

data class ExportResult(
    val success: Boolean,
    val message: String,
    val filePath: String? = null
)