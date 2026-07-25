package com.recallingmemories.service

import android.content.Context
import com.itextpdf.kernel.colors.ColorConstants
import com.itextpdf.kernel.colors.DeviceRgb
import com.itextpdf.kernel.font.PdfFontFactory
import com.itextpdf.kernel.geom.PageSize
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.layout.Document
import com.itextpdf.layout.element.Cell
import com.itextpdf.layout.element.Paragraph
import com.itextpdf.layout.element.Table
import com.itextpdf.layout.properties.TextAlignment
import com.itextpdf.layout.properties.UnitValue
import com.recallingmemories.domain.model.Memory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun export(memories: List<Memory>): String? {
        var document: Document? = null
        return try {
            val fileName = "拾忆导出_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())}.pdf"
            val file = File(context.filesDir, "exports").apply { mkdirs() }
            val pdfFile = File(file, fileName)

            val writer = PdfWriter(pdfFile.absolutePath)
            val pdfDocument = PdfDocument(writer)
            document = Document(pdfDocument, PageSize.A4)

            // iText 默认 Helvetica 无 CJK 字形，中文会显示为空白/方块。
            // 用亚洲字体包的 STSong-Light + UniGB-UCS2-H 编码，并设为 Document 默认字体，
            // 使所有未显式 setFont 的 Paragraph/Cell 都能正常渲染中文。
            val cjkFont = PdfFontFactory.createFont("STSong-Light", "UniGB-UCS2-H")
            document.setFont(cjkFont)

            // 添加标题
            val title = Paragraph("拾忆记忆导出")
                .setFont(cjkFont)
                .setFontSize(24f)
                .setFontColor(DeviceRgb(103, 80, 164))
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginBottom(20f)
            document.add(title)

            // 添加导出时间
            val exportTime = Paragraph("导出时间：${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date())}")
                .setFont(cjkFont)
                .setFontSize(10f)
                .setFontColor(ColorConstants.GRAY)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginBottom(30f)
            document.add(exportTime)

            // 按日期分组
            val grouped = memories.groupBy { memory ->
                SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(memory.createdAt)
            }

            for ((date, dayMemories) in grouped) {
                // 日期标题
                val dateHeader = Paragraph(date)
                    .setFont(cjkFont)
                    .setFontSize(16f)
                    .setFontColor(DeviceRgb(103, 80, 164))
                    .setMarginBottom(10f)
                document.add(dateHeader)

                // 创建表格
                val table = Table(UnitValue.createPercentArray(floatArrayOf(15f, 60f, 25f)))
                    .useAllAvailableWidth()
                    .setMarginBottom(20f)

                // 表头
                table.addHeaderCell(createHeaderCell("时间", cjkFont))
                table.addHeaderCell(createHeaderCell("内容", cjkFont))
                table.addHeaderCell(createHeaderCell("标签", cjkFont))

                // 内容行
                for (memory in dayMemories) {
                    val time = SimpleDateFormat("HH:mm", Locale.CHINA).format(memory.createdAt)
                    table.addCell(createCell(time, cjkFont))
                    table.addCell(createCell(memory.text.ifEmpty { "无文字内容" }, cjkFont))

                    val tags = buildString {
                        memory.moodTag?.let { append(it) }
                        memory.locationName?.let {
                            if (isNotEmpty()) append(" · ")
                            append("📍 $it")
                        }
                        if (memory.people.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append("👥 ${memory.people.joinToString("、") { it.name }}")
                        }
                    }
                    table.addCell(createCell(tags, cjkFont))
                }

                document.add(table)
            }

            document.close()
            pdfFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            // 任何 add() 抛异常都要关闭 document，避免 native 句柄泄漏与残留截断文件。
            runCatching { document?.close() }
            null
        }
    }

    private fun createHeaderCell(text: String, font: com.itextpdf.kernel.font.PdfFont): Cell {
        return Cell().add(Paragraph(text).setFont(font))
            .setBackgroundColor(DeviceRgb(103, 80, 164))
            .setFontColor(ColorConstants.WHITE)
            .setPadding(8f)
    }

    private fun createCell(text: String, font: com.itextpdf.kernel.font.PdfFont): Cell {
        return Cell().add(Paragraph(text).setFont(font))
            .setPadding(8f)
            .setFontSize(10f)
    }
}