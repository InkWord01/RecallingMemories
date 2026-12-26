package com.recallingmemories.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.domain.usecase.ExportPolicy
import com.recallingmemories.domain.usecase.MarkdownFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 使用 Android 原生 PdfDocument 导出「个人回忆书」：
 * 封面页 + 目录（带真实页码）+ 按月分节的正文，正文支持文字自动换行/跨页、
 * 单图与多图网格排版、页眉页脚页码；全程按页解码图片并立即 recycle，避免 1000 条记忆或大量照片 OOM。
 * 支持协作取消，取消或失败会清理临时文件。
 */
@Singleton
class PdfExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val PAGE_WIDTH = 595
        private const val PAGE_HEIGHT = 842
        private const val MARGIN = 42f
        private const val CONTENT_TOP = MARGIN + 26f
        private const val CONTENT_BOTTOM = PAGE_HEIGHT - MARGIN - 26f
        private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2f
        private const val BODY_LINE_HEIGHT = 16.5f
        private const val META_LINE_HEIGHT = 13.5f
        private const val TOC_LINE_HEIGHT = 24f
    }

    private enum class FontStyle {
        SECTION, TIME, BODY, META, HEADER, FOOTER, TOC_TITLE, TOC_ENTRY, TOC_PAGE
    }

    private sealed interface DrawElement
    private data class DrawText(
        val text: String,
        val x: Float,
        val baseline: Float,
        val style: FontStyle
    ) : DrawElement

    private data class DrawLine(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val color: Int,
        val strokeWidth: Float
    ) : DrawElement

    private data class DrawPhoto(
        val path: String,
        val rect: RectF,
        val cornerRadius: Float,
        val maxDecodeSize: Int
    ) : DrawElement

    private data class MonthSection(
        val title: String,
        val memories: List<Memory>
    )

    private data class TocEntry(
        val title: String,
        val pageNumber: Int
    )

    private data class TocPage(
        val pageNumber: Int,
        val title: String,
        val entries: MutableList<TocEntry>
    )

    private data class ContentPage(
        val pageNumber: Int,
        val sectionTitle: String,
        val elements: List<DrawElement>
    )

    suspend fun export(
        memories: List<Memory>,
        options: ExportContentOptions = ExportContentOptions(),
        onProgress: (Float) -> Unit = {}
    ): String? = withContext(Dispatchers.IO) {
        val scope = this
        val prepared = ExportPolicy.applyOptions(memories, options)
        if (prepared.isEmpty()) return@withContext null

        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())
        val finalFile = File(dir, "拾忆导出_$stamp.pdf")
        val tempFile = File(dir, ".$stamp.pdf.part")

        fun checkActive() {
            if (!scope.isActive) throw CancellationException("导出已取消")
        }

        val paints = FontStyle.entries.associateWith { createTextPaint(it) }
        val bodyPaint = paints.getValue(FontStyle.BODY)
        val metaPaint = paints.getValue(FontStyle.META)
        val sectionPaint = paints.getValue(FontStyle.SECTION)
        val timePaint = paints.getValue(FontStyle.TIME)

        val monthFormat = SimpleDateFormat("yyyy年M月", Locale.CHINA)
        val dayTimeFormat = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA)
        val grouped = LinkedHashMap<String, MutableList<Memory>>()
        for (memory in prepared) {
            checkActive()
            grouped.getOrPut(monthFormat.format(memory.createdAt)) { mutableListOf() }.add(memory)
        }
        val monthSections = grouped.map { MonthSection(it.key, it.value) }
        if (monthSections.isEmpty()) return@withContext null

        // 目录页数与内容起始页码先确定，正文分页时即可记录每个月的真实起始页。
        val tocEntriesPerPage = ((CONTENT_BOTTOM - (CONTENT_TOP + 48f)) / TOC_LINE_HEIGHT)
            .toInt().coerceAtLeast(1)
        val tocPageCount = ((monthSections.size + tocEntriesPerPage - 1) / tocEntriesPerPage)
            .coerceAtLeast(1)
        val contentStartPage = 1 + tocPageCount + 1

        val contentPages = mutableListOf<ContentPage>()
        val sectionStartPages = mutableListOf<Int>()
        var pageNumber = contentStartPage
        var elements = mutableListOf<DrawElement>()
        var currentSectionTitle = monthSections.first().title
        var cursorY = CONTENT_TOP
        var pageHasContent = false

        fun finishContentPage() {
            if (pageHasContent || elements.isNotEmpty()) {
                contentPages.add(ContentPage(pageNumber, currentSectionTitle, elements.toList()))
            }
            elements = mutableListOf()
            pageNumber += 1
            cursorY = CONTENT_TOP + 4f
            pageHasContent = false
        }

        fun ensureSpace(needed: Float) {
            if (cursorY + needed > CONTENT_BOTTOM) {
                finishContentPage()
            }
        }

        fun baselineFor(top: Float, paint: Paint): Float = top - paint.ascent()

        for ((sectionIndex, section) in monthSections.withIndex()) {
            checkActive()
            if (sectionIndex > 0) finishContentPage()
            currentSectionTitle = section.title
            sectionStartPages.add(pageNumber)

            elements.add(
                DrawText(
                    text = section.title,
                    x = MARGIN,
                    baseline = baselineFor(CONTENT_TOP, sectionPaint),
                    style = FontStyle.SECTION
                )
            )
            cursorY = CONTENT_TOP + 27f
            elements.add(
                DrawLine(
                    x1 = MARGIN,
                    y1 = cursorY,
                    x2 = PAGE_WIDTH - MARGIN,
                    y2 = cursorY,
                    color = Color.parseColor("#D9CEC0"),
                    strokeWidth = 0.8f
                )
            )
            cursorY += 14f
            pageHasContent = true

            for (memory in section.memories) {
                checkActive()
                ensureSpace(20f + BODY_LINE_HEIGHT)
                val timeLabel = dayTimeFormat.format(memory.createdAt) + if (memory.isFavorite) " ★ 收藏" else ""
                elements.add(
                    DrawText(
                        text = timeLabel,
                        x = MARGIN,
                        baseline = baselineFor(cursorY, timePaint),
                        style = FontStyle.TIME
                    )
                )
                cursorY += 20f

                val bodyLines = wrapText(
                    memory.text.let(MarkdownFormat::plainText).ifBlank { "无文字内容" },
                    bodyPaint,
                    CONTENT_WIDTH
                )
                for (line in bodyLines) {
                    if (line.isEmpty()) {
                        cursorY += 7f
                        continue
                    }
                    if (cursorY + BODY_LINE_HEIGHT > CONTENT_BOTTOM) {
                        finishContentPage()
                    }
                    elements.add(
                        DrawText(
                            text = line,
                            x = MARGIN,
                            baseline = baselineFor(cursorY, bodyPaint),
                            style = FontStyle.BODY
                        )
                    )
                    cursorY += BODY_LINE_HEIGHT
                }

                val metaText = buildMetaLine(memory)
                if (metaText.isNotEmpty()) {
                    cursorY += 2f
                    val metaLines = wrapText(metaText, metaPaint, CONTENT_WIDTH)
                    for (line in metaLines) {
                        if (line.isEmpty()) continue
                        if (cursorY + META_LINE_HEIGHT > CONTENT_BOTTOM) {
                            finishContentPage()
                        }
                        elements.add(
                            DrawText(
                                text = line,
                                x = MARGIN,
                                baseline = baselineFor(cursorY, metaPaint),
                                style = FontStyle.META
                            )
                        )
                        cursorY += META_LINE_HEIGHT
                    }
                }

                val photoPaths = ExportPolicy.visualAttachments(memory)
                    .mapNotNull { it.path.trim().takeIf(String::isNotEmpty) }
                if (photoPaths.isNotEmpty()) {
                    cursorY += 4f
                    if (photoPaths.size == 1) {
                        val dimensions = readImageDimensions(photoPaths.first())
                        if (dimensions != null) {
                            val aspect = dimensions.first.toFloat() /
                                dimensions.second.toFloat().coerceAtLeast(1f)
                            var targetWidth = CONTENT_WIDTH * 0.78f
                            var targetHeight = targetWidth / aspect.coerceAtLeast(0.05f)
                            val maxHeight = 230f
                            if (targetHeight > maxHeight) {
                                targetHeight = maxHeight
                                targetWidth = targetHeight * aspect
                            }
                            if (targetWidth > CONTENT_WIDTH) {
                                targetWidth = CONTENT_WIDTH
                                targetHeight = targetWidth / aspect.coerceAtLeast(0.05f)
                            }
                            val maxAvailable = CONTENT_BOTTOM - (CONTENT_TOP + 4f) - 14f
                            if (targetHeight > maxAvailable) {
                                targetHeight = maxAvailable
                                targetWidth = targetHeight * aspect
                            }
                            ensureSpace(targetHeight + 12f)
                            val left = MARGIN + (CONTENT_WIDTH - targetWidth) / 2f
                            val rect = RectF(left, cursorY, left + targetWidth, cursorY + targetHeight)
                            elements.add(DrawPhoto(photoPaths.first(), rect, 8f, 900))
                            cursorY += targetHeight + 10f
                        }
                    } else {
                        val gap = 8f
                        val cellWidth = (CONTENT_WIDTH - gap) / 2f
                        val cellHeight = 112f
                        val validPhotos = photoPaths.filter { readImageDimensions(it) != null }
                        var index = 0
                        while (index < validPhotos.size) {
                            ensureSpace(cellHeight + gap)
                            val row = validPhotos.subList(index, minOf(index + 2, validPhotos.size))
                            val rowWidth = row.size * cellWidth + (row.size - 1) * gap
                            val startX = MARGIN + (CONTENT_WIDTH - rowWidth) / 2f
                            row.forEachIndexed { col, photoPath ->
                                val x = startX + col * (cellWidth + gap)
                                elements.add(
                                    DrawPhoto(
                                        path = photoPath,
                                        rect = RectF(x, cursorY, x + cellWidth, cursorY + cellHeight),
                                        cornerRadius = 6f,
                                        maxDecodeSize = 500
                                    )
                                )
                            }
                            cursorY += cellHeight + gap
                            index += 2
                        }
                    }
                }

                cursorY += 4f
                ensureSpace(16f)
                elements.add(
                    DrawLine(
                        x1 = MARGIN,
                        y1 = cursorY,
                        x2 = PAGE_WIDTH - MARGIN,
                        y2 = cursorY,
                        color = Color.parseColor("#E6E0D8"),
                        strokeWidth = 0.6f
                    )
                )
                cursorY += 14f
            }
        }
        if (pageHasContent || elements.isNotEmpty()) {
            contentPages.add(ContentPage(pageNumber, currentSectionTitle, elements.toList()))
        }

        val tocPages = mutableListOf<TocPage>()
        monthSections.forEachIndexed { index, section ->
            val tocIndex = index / tocEntriesPerPage
            if (tocIndex >= tocPages.size) {
                tocPages.add(
                    TocPage(
                        pageNumber = 2 + tocIndex,
                        title = if (tocIndex == 0) "目录" else "目录（续）",
                        entries = mutableListOf()
                    )
                )
            }
            tocPages[tocIndex].entries.add(
                TocEntry(
                    title = "${section.title} · ${section.memories.size} 条记忆",
                    pageNumber = sectionStartPages[index]
                )
            )
        }
        val totalPages = 1 + tocPages.size + contentPages.size
        checkActive()

        val pdfDocument = PdfDocument()
        try {
            // 封面
            run {
                val page = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
                )
                try {
                    drawCover(page.canvas, prepared)
                } finally {
                    pdfDocument.finishPage(page)
                }
                onProgress(1f / totalPages)
            }

            // 目录
            for (toc in tocPages) {
                checkActive()
                val page = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, toc.pageNumber).create()
                )
                try {
                    page.canvas.drawColor(Color.WHITE)
                    drawHeader(page.canvas, paints, toc.title)
                    drawTocPage(page.canvas, paints, toc)
                    drawFooter(page.canvas, paints, toc.pageNumber, totalPages)
                } finally {
                    pdfDocument.finishPage(page)
                }
                onProgress(toc.pageNumber.toFloat() / totalPages)
            }

            // 正文
            for (contentPage in contentPages) {
                checkActive()
                val page = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, contentPage.pageNumber).create()
                )
                try {
                    page.canvas.drawColor(Color.WHITE)
                    drawHeader(page.canvas, paints, contentPage.sectionTitle)
                    drawElements(page.canvas, paints, contentPage.elements)
                    drawFooter(page.canvas, paints, contentPage.pageNumber, totalPages)
                } finally {
                    pdfDocument.finishPage(page)
                }
                onProgress(contentPage.pageNumber.toFloat() / totalPages)
            }

            checkActive()
            FileOutputStream(tempFile).use { out -> pdfDocument.writeTo(out) }
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(1f)
            finalFile.absolutePath
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            Log.e("PdfExporter", "导出 PDF 失败", e)
            tempFile.delete()
            finalFile.delete()
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    private fun createTextPaint(style: FontStyle): TextPaint {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG)
        when (style) {
            FontStyle.SECTION -> {
                paint.textSize = 15f
                paint.color = Color.parseColor("#3B2F4A")
                paint.typeface = Typeface.create("serif", Typeface.BOLD)
            }
            FontStyle.TIME -> {
                paint.textSize = 11.5f
                paint.color = Color.parseColor("#6750A4")
                paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
            FontStyle.BODY -> {
                paint.textSize = 10.5f
                paint.color = Color.parseColor("#222222")
                paint.typeface = Typeface.create("serif", Typeface.NORMAL)
            }
            FontStyle.META -> {
                paint.textSize = 8.8f
                paint.color = Color.parseColor("#8A6A3B")
                paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            FontStyle.HEADER, FontStyle.FOOTER -> {
                paint.textSize = 8f
                paint.color = Color.parseColor("#999999")
                paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            FontStyle.TOC_TITLE -> {
                paint.textSize = 20f
                paint.color = Color.parseColor("#3B2F4A")
                paint.typeface = Typeface.create("serif", Typeface.BOLD)
            }
            FontStyle.TOC_ENTRY -> {
                paint.textSize = 11f
                paint.color = Color.parseColor("#3B2F4A")
                paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            FontStyle.TOC_PAGE -> {
                paint.textSize = 10f
                paint.color = Color.parseColor("#6750A4")
                paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
        }
        return paint
    }

    private fun drawHeader(canvas: Canvas, paints: Map<FontStyle, TextPaint>, rightText: String) {
        val headerPaint = paints.getValue(FontStyle.HEADER)
        canvas.drawText("拾忆 · 记忆书", MARGIN, MARGIN + 10f, headerPaint)
        val safeRight = ellipsize(rightText, headerPaint, CONTENT_WIDTH * 0.55f)
        val rightWidth = headerPaint.measureText(safeRight)
        canvas.drawText(safeRight, PAGE_WIDTH - MARGIN - rightWidth, MARGIN + 10f, headerPaint)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6E0D8")
            strokeWidth = 0.6f
        }
        canvas.drawLine(MARGIN, MARGIN + 16f, PAGE_WIDTH - MARGIN, MARGIN + 16f, linePaint)
    }

    private fun drawFooter(
        canvas: Canvas,
        paints: Map<FontStyle, TextPaint>,
        pageNumber: Int,
        totalPages: Int
    ) {
        val footerPaint = paints.getValue(FontStyle.FOOTER)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6E0D8")
            strokeWidth = 0.6f
        }
        val lineY = PAGE_HEIGHT - MARGIN - 12f
        canvas.drawLine(MARGIN, lineY, PAGE_WIDTH - MARGIN, lineY, linePaint)
        val text = "第 $pageNumber / $totalPages 页"
        val textWidth = footerPaint.measureText(text)
        canvas.drawText(text, (PAGE_WIDTH - textWidth) / 2f, PAGE_HEIGHT - 20f, footerPaint)
    }

    private fun drawTocPage(canvas: Canvas, paints: Map<FontStyle, TextPaint>, toc: TocPage) {
        val titlePaint = paints.getValue(FontStyle.TOC_TITLE)
        val entryPaint = paints.getValue(FontStyle.TOC_ENTRY)
        val pagePaint = paints.getValue(FontStyle.TOC_PAGE)
        canvas.drawText(toc.title, MARGIN, CONTENT_TOP + 26f, titlePaint)
        val titleLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6750A4")
            strokeWidth = 1.4f
        }
        canvas.drawLine(MARGIN, CONTENT_TOP + 38f, MARGIN + 46f, CONTENT_TOP + 38f, titleLinePaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C9BDB0")
        }

        var y = CONTENT_TOP + 70f
        for (entry in toc.entries) {
            val safeTitle = ellipsize(stripUnsupportedGlyphs(entry.title), entryPaint, CONTENT_WIDTH * 0.7f)
            canvas.drawText(safeTitle, MARGIN, y, entryPaint)
            val pageText = "P. ${entry.pageNumber}"
            val pageWidth = pagePaint.measureText(pageText)
            val pageX = PAGE_WIDTH - MARGIN - pageWidth
            canvas.drawText(pageText, pageX, y, pagePaint)

            val titleEnd = MARGIN + entryPaint.measureText(safeTitle) + 10f
            val dotsEnd = pageX - 10f
            var dotX = titleEnd
            while (dotX < dotsEnd) {
                canvas.drawCircle(dotX, y - 2.5f, 0.8f, dotPaint)
                dotX += 8f
            }
            y += TOC_LINE_HEIGHT
        }
    }

    private fun drawElements(canvas: Canvas, paints: Map<FontStyle, TextPaint>, elements: List<DrawElement>) {
        for (element in elements) {
            when (element) {
                is DrawText -> {
                    canvas.drawText(
                        element.text,
                        element.x,
                        element.baseline,
                        paints.getValue(element.style)
                    )
                }
                is DrawLine -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = element.color
                        strokeWidth = element.strokeWidth
                    }
                    canvas.drawLine(element.x1, element.y1, element.x2, element.y2, paint)
                }
                is DrawPhoto -> drawPhoto(
                    canvas = canvas,
                    path = element.path,
                    rect = element.rect,
                    cornerRadius = element.cornerRadius,
                    maxDecodeSize = element.maxDecodeSize
                )
            }
        }
    }

    private fun drawCover(canvas: Canvas, memories: List<Memory>) {
        canvas.drawColor(Color.parseColor("#FAF6F0"))
        val decorativePurple = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1F6750A4") }
        val decorativeSand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#33EAD9C2") }
        canvas.drawCircle(PAGE_WIDTH - 10f, 10f, 150f, decorativePurple)
        canvas.drawCircle(-20f, PAGE_HEIGHT - 30f, 165f, decorativeSand)

        val titlePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 46f
            color = Color.parseColor("#2D2438")
            typeface = Typeface.create("serif", Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            color = Color.parseColor("#6750A4")
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val metaPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 10.5f
            color = Color.parseColor("#8A7A6A")
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6750A4")
            strokeWidth = 2.5f
        }

        canvas.drawText("拾忆", MARGIN, 142f, titlePaint)
        canvas.drawText("MEMORY BOOK · 个人回忆书", MARGIN, 174f, subtitlePaint)

        val dateFormat = SimpleDateFormat("yyyy.M.d", Locale.CHINA)
        val firstDate = dateFormat.format(memories.first().createdAt)
        val lastDate = dateFormat.format(memories.last().createdAt)
        canvas.drawText("$firstDate — $lastDate", MARGIN, 204f, metaPaint)
        canvas.drawLine(MARGIN, 220f, MARGIN + 64f, 220f, accentPaint)

        val photoRect = RectF(MARGIN + 8f, 254f, PAGE_WIDTH - MARGIN - 8f, 506f)
        val softRectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1E7DC")
        }
        canvas.drawRoundRect(photoRect, 14f, 14f, softRectPaint)

        val coverPhotoPath = memories.asSequence()
            .flatMap { ExportPolicy.visualAttachments(it).asSequence() }
            .mapNotNull { it.path.trim().takeIf(String::isNotEmpty) }
            .firstOrNull { readImageDimensions(it) != null }
        if (coverPhotoPath != null) {
            drawPhoto(canvas, coverPhotoPath, photoRect, 14f, 1100)
        } else {
            val quotePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                textSize = 15f
                color = Color.parseColor("#8A7460")
                typeface = Typeface.create("serif", Typeface.NORMAL)
            }
            val quote = "把平凡的日子，\n收藏成值得回味的记忆。"
            val quoteLayout = StaticLayout.Builder.obtain(
                quote, 0, quote.length, quotePaint, (photoRect.width() - 60f).toInt()
            ).setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(6f, 1f)
                .build()
            canvas.save()
            canvas.translate(
                photoRect.left + 30f,
                photoRect.centerY() - quoteLayout.height / 2f
            )
            quoteLayout.draw(canvas)
            canvas.restore()
        }

        val activeDays = memories.map {
            SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(it.createdAt)
        }.toSet().size
        val photoCount = memories.sumOf { ExportPolicy.visualAttachments(it).size }
        val audioCount = memories.sumOf { ExportPolicy.audioAttachments(it).size }
        val videoCount = memories.sumOf { ExportPolicy.videoAttachments(it).size }
        val valuePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 25f
            color = Color.parseColor("#3B2F4A")
            typeface = Typeface.create("serif", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            color = Color.parseColor("#8A7A6A")
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val stats = listOf(
            memories.size to "条记忆",
            photoCount to "张照片",
            audioCount to "段语音",
            videoCount to "段视频"
        )
        val columnWidth = CONTENT_WIDTH / stats.size
        stats.forEachIndexed { index, (value, label) ->
            val centerX = MARGIN + columnWidth * index + columnWidth / 2f
            canvas.drawText(value.toString(), centerX, 574f, valuePaint)
            canvas.drawText(label, centerX, 596f, labelPaint)
        }

        val captionPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f
            color = Color.parseColor("#8A7A6A")
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val favoriteCount = memories.count { it.isFavorite }
        val favoriteNote = if (favoriteCount > 0) " · 收藏 $favoriteCount 条" else ""
        canvas.drawText(
            "记录于 $activeDays 天 · 共 ${memories.size} 条记忆$favoriteNote",
            PAGE_WIDTH / 2f,
            642f,
            captionPaint
        )

        val brandPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            color = Color.parseColor("#A08F80")
            typeface = Typeface.create("serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("拾忆 RecallingMemories", PAGE_WIDTH / 2f, PAGE_HEIGHT - 48f, brandPaint)
    }

    private fun drawPhoto(
        canvas: Canvas,
        path: String,
        rect: RectF,
        cornerRadius: Float,
        maxDecodeSize: Int
    ) {
        if (rect.width() <= 1f || rect.height() <= 1f) return
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F0EBE3")
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, placeholderPaint)

        val bitmap = decodeScaledBitmap(path, maxDecodeSize) ?: return
        try {
            canvas.save()
            val clipPath = Path().apply {
                addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val src = centerCropRect(bitmap.width, bitmap.height, rect.width(), rect.height())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bitmap, src, rect, paint)
            canvas.restore()
        } catch (e: Exception) {
            runCatching { canvas.restore() }
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun centerCropRect(srcWidth: Int, srcHeight: Int, targetWidth: Float, targetHeight: Float): Rect {
        val srcRatio = srcWidth.toFloat() / srcHeight.coerceAtLeast(1)
        val targetRatio = targetWidth / targetHeight.coerceAtLeast(1f)
        return if (srcRatio > targetRatio) {
            val cropWidth = (srcHeight * targetRatio).toInt().coerceIn(1, srcWidth)
            val left = (srcWidth - cropWidth) / 2
            Rect(left, 0, left + cropWidth, srcHeight)
        } else {
            val cropHeight = (srcWidth / targetRatio).toInt().coerceIn(1, srcHeight)
            val top = (srcHeight - cropHeight) / 2
            Rect(0, top, srcWidth, top + cropHeight)
        }
    }

    private fun readImageDimensions(path: String): Pair<Int, Int>? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (path.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(path))?.use {
                    BitmapFactory.decodeStream(it, null, options)
                }
            } else {
                val file = resolveAttachmentFile(path)
                if (!file.exists()) return null
                BitmapFactory.decodeFile(file.absolutePath, options)
            }
            if (options.outWidth > 0 && options.outHeight > 0) {
                options.outWidth to options.outHeight
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeScaledBitmap(path: String, maxDimension: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (path.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(path))?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            } else {
                val file = resolveAttachmentFile(path)
                if (!file.exists()) return null
                BitmapFactory.decodeFile(file.absolutePath, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            if (path.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(path))?.use {
                    BitmapFactory.decodeStream(it, null, decodeOptions)
                }
            } else {
                BitmapFactory.decodeFile(resolveAttachmentFile(path).absolutePath, decodeOptions)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun resolveAttachmentFile(path: String): File {
        val file = File(path)
        if (file.isAbsolute) return file
        val underAttachments = File(File(context.filesDir, "Attachments"), path)
        return if (underAttachments.exists()) underAttachments else File(context.filesDir, path)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val safe = sanitizeForPdf(text)
        if (safe.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        val paragraphs = safe.split('\n')
        for (paragraph in paragraphs) {
            if (paragraph.isEmpty()) {
                lines.add("")
                continue
            }
            var remaining = paragraph.trimEnd()
            while (remaining.isNotEmpty()) {
                val measured = paint.breakText(remaining, true, maxWidth, null)
                    .coerceAtLeast(1)
                    .coerceAtMost(remaining.length)
                val safeTake = if (measured < remaining.length && Character.isHighSurrogate(remaining[measured - 1])) {
                    (measured - 1).coerceAtLeast(1)
                } else {
                    measured
                }
                lines.add(remaining.substring(0, safeTake))
                remaining = remaining.substring(safeTake).trimStart()
            }
        }
        return lines
    }

    private fun buildMetaLine(memory: Memory): String {
        val parts = buildList {
            WeatherOptions.fromCode(memory.weatherIcon)?.let { add("天气：${it.label}") }
            memory.moodTag?.takeIf { it.isNotBlank() }?.let { add(it) }
            memory.music?.let { music ->
                val line = listOf(music.title, music.artist)
                    .filter { it.isNotBlank() }
                    .joinToString(" - ")
                if (line.isNotBlank()) add("背景音乐：$line")
            }
            memory.locationName?.takeIf { it.isNotBlank() }?.let { add("地点：$it") }
            if (memory.people.isNotEmpty()) {
                add("人物：" + memory.people.joinToString("、") { it.name })
            }
            if (memory.tags.isNotEmpty()) {
                add("标签：" + memory.tags.joinToString("、"))
            }
            val audioCount = ExportPolicy.audioAttachments(memory).size
            if (audioCount > 0) add("语音：$audioCount 段")
        }
        return stripUnsupportedGlyphs(parts.joinToString(" · "))
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    private fun sanitizeForPdf(text: String): String =
        stripUnsupportedGlyphs(text).replace("\r\n", "\n").replace('\r', '\n')

    /** 去除 BMP 之外的 surrogate pair 与变体选择符，避免部分系统 PDF 字体缺字或出现方块。 */
    private fun stripUnsupportedGlyphs(text: String): String =
        text.replace(Regex("[\\uD800-\\uDFFF\\uFE0F\\u200D]"), "")
}