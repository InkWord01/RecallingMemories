package com.recallingmemories.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Log
import com.recallingmemories.domain.model.Memory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 使用 Android 原生 PdfDocument 导出记忆为 PDF。
 * 之前使用 iText 7 社区版（AGPLv3），现改为系统 API：无第三方许可负担，
 * 中文字形由系统字体回退渲染，资源由 PdfDocument 统一管理。
 */
@Singleton
class PdfExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun export(memories: List<Memory>): String? {
        if (memories.isEmpty()) return null
        val fileName = "拾忆导出_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())}.pdf"
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val pdfFile = File(dir, fileName)
        val pdfDocument = PdfDocument()

        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val contentWidth = pageWidth - margin * 2
        val bodyX = margin + 58f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6750A4")
            textSize = 24f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#888888")
            textSize = 10f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6750A4")
            textSize = 14f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#777777")
            textSize = 10f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#222222")
            textSize = 11f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A6A3B")
            textSize = 9f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6E0D8")
            strokeWidth = 0.7f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#999999")
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }

        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var cursorY = margin

        fun finishCurrentPage() {
            val current = page ?: return
            val currentCanvas = canvas
            if (currentCanvas != null) {
                currentCanvas.drawText(
                    "第 $pageNumber 页",
                    pageWidth / 2f,
                    pageHeight - 20f,
                    footerPaint
                )
            }
            pdfDocument.finishPage(current)
            page = null
            canvas = null
        }

        fun startPage() {
            finishCurrentPage()
            pageNumber += 1
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val newPage = pdfDocument.startPage(info)
            page = newPage
            canvas = newPage.canvas
            canvas?.drawColor(Color.WHITE)
            cursorY = margin
        }

        fun ensureSpace(needed: Float) {
            if (page == null || cursorY + needed > pageHeight - margin - 12f) {
                startPage()
            }
        }

        fun drawWrapped(text: String, paint: Paint, x: Float, maxWidth: Float) {
            val safe = sanitizeForPdf(text)
            if (safe.isEmpty()) return
            val paragraphs = safe.split('\n')
            val lineHeight = paint.descent() - paint.ascent()
            for ((index, paragraph) in paragraphs.withIndex()) {
                if (paragraph.isEmpty()) {
                    ensureSpace(lineHeight * 0.7f)
                    cursorY += lineHeight * 0.7f
                    continue
                }
                var remaining = paragraph.trimEnd()
                while (remaining.isNotEmpty()) {
                    val measured = paint.breakText(remaining, true, maxWidth, null)
                    val take = measured.coerceAtLeast(1).coerceAtMost(remaining.length)
                    // 避免把代理对拆到两行（emoji 已在 sanitizeForPdf 中移除，这里再兜底一次）。
                    val safeTake = if (take < remaining.length && Character.isHighSurrogate(remaining[take - 1])) {
                        (take - 1).coerceAtLeast(1)
                    } else {
                        take
                    }
                    ensureSpace(lineHeight * 1.15f)
                    val line = remaining.substring(0, safeTake)
                    canvas?.drawText(line, x, cursorY - paint.ascent(), paint)
                    cursorY += lineHeight * 1.3f
                    remaining = remaining.substring(safeTake).trimStart()
                }
                if (index < paragraphs.lastIndex) {
                    cursorY += lineHeight * 0.25f
                }
            }
        }

        return try {
            startPage()
            canvas?.drawText("拾忆记忆导出", pageWidth / 2f, margin + 22f, titlePaint)
            canvas?.drawText(
                "导出时间：${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date())}",
                pageWidth / 2f,
                margin + 42f,
                subtitlePaint
            )
            cursorY = margin + 72f

            val grouped = memories.groupBy { memory ->
                SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(memory.createdAt)
            }
            for ((date, dayMemories) in grouped) {
                ensureSpace(40f)
                canvas?.drawText(date, margin, cursorY - datePaint.ascent(), datePaint)
                cursorY += (datePaint.descent() - datePaint.ascent()) * 1.35f

                for (memory in dayMemories) {
                    val time = SimpleDateFormat("HH:mm", Locale.CHINA).format(memory.createdAt)
                    val body = memory.text.ifBlank { "无文字内容" }
                    // 首行时间戳与正文基线对齐；正文换行后续行仍与正文列对齐。
                    ensureSpace(24f)
                    canvas?.drawText(time, margin, cursorY - bodyPaint.ascent(), timePaint)
                    drawWrapped(body, bodyPaint, bodyX, contentWidth - 58f)

                    val meta = buildMetaLine(memory)
                    if (meta.isNotEmpty()) {
                        drawWrapped(meta, metaPaint, bodyX, contentWidth - 58f)
                    }
                    cursorY += 4f
                    ensureSpace(14f)
                    canvas?.drawLine(margin, cursorY, pageWidth - margin, cursorY, dividerPaint)
                    cursorY += 12f
                }
                cursorY += 4f
            }
            finishCurrentPage()
            FileOutputStream(pdfFile).use { out -> pdfDocument.writeTo(out) }
            pdfFile.absolutePath
        } catch (e: Exception) {
            Log.e("PdfExporter", "导出 PDF 失败", e)
            runCatching { pdfFile.delete() }
            null
        } finally {
            runCatching {
                val pending = page
                if (pending != null) {
                    runCatching { pdfDocument.finishPage(pending) }
                    page = null
                    canvas = null
                }
            }
            runCatching { pdfDocument.close() }
        }
    }

    private fun buildMetaLine(memory: Memory): String = buildString {
        memory.moodTag?.let { append(stripUnsupportedGlyphs(it)) }
        memory.locationName?.let {
            if (isNotEmpty()) append(" · ")
            append("地点：").append(stripUnsupportedGlyphs(it))
        }
        if (memory.people.isNotEmpty()) {
            if (isNotEmpty()) append(" · ")
            append("人物：").append(
                stripUnsupportedGlyphs(memory.people.joinToString("、") { it.name })
            )
        }
        if (memory.tags.isNotEmpty()) {
            if (isNotEmpty()) append(" · ")
            append("标签：").append(stripUnsupportedGlyphs(memory.tags.joinToString("、")))
        }
    }

    private fun sanitizeForPdf(text: String): String =
        stripUnsupportedGlyphs(text).replace("\r\n", "\n").replace('\r', '\n')

    /** 去除 BMP 之外的 surrogate pair 与变体选择符，避免部分系统 PDF 字体缺字或出现方块。 */
    private fun stripUnsupportedGlyphs(text: String): String =
        text.replace(Regex("[\\uD800-\\uDFFF\\uFE0F\\u200D]"), "")
}