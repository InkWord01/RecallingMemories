package com.recallingmemories.service

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.recallingmemories.domain.model.MemoryReport
import com.recallingmemories.domain.model.ReportPeriodType
import java.io.ByteArrayOutputStream
import kotlin.math.ceil

/** 报告长图配色，由页面从当前 MaterialTheme.colorScheme 映射传入，保证导出图与主题一致。 */
data class ReportPalette(
    val background: Int,
    val surface: Int,
    val surfaceVariant: Int,
    val primary: Int,
    val onBackground: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val outlineVariant: Int
)

/**
 * 把只读回忆报告绘制成 1080px 宽的分享长图。
 * 两遍绘制：第一遍只测量高度（canvas=null，不解码照片），第二遍按测量高度创建 Bitmap 正式绘制。
 * 大图绘制与照片解码应在 Dispatchers.Default 调用，避免阻塞主线程。
 */
object ReportCardRenderer {

    private const val WIDTH = 1080
    private const val PAD = 72f
    private const val CONTENT = WIDTH - PAD * 2f
    private const val CARD_RADIUS = 32f
    private const val MAX_HEIGHT = 9000

    fun render(report: MemoryReport, palette: ReportPalette): ByteArray? {
        if (report.isEmpty) return null
        var bitmap: Bitmap? = null
        return try {
            val measuredHeight = ReportPainter(null, report, palette).paint()
            val height = ceil(measuredHeight).toInt().coerceIn(600, MAX_HEIGHT)
            val output = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
            bitmap = output
            val canvas = Canvas(output)
            canvas.drawColor(palette.background)
            ReportPainter(canvas, report, palette).paint()
            val stream = ByteArrayOutputStream()
            output.compress(Bitmap.CompressFormat.JPEG, 92, stream)
            stream.toByteArray()
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } finally {
            bitmap?.recycle()
        }
    }

    private class ReportPainter(
        private val canvas: Canvas?,
        private val report: MemoryReport,
        private val palette: ReportPalette
    ) {
        private var y = 0f

        fun paint(): Float {
            drawHeader()
            drawSummary()
            drawMetrics()
            drawRankSection(
                title = "高频标签 Top 5",
                items = report.topTags,
                emptyText = "这段时间还没有添加标签"
            )
            drawRankSection(
                title = "最常同行 Top 5",
                items = report.topPeople,
                emptyText = "这段时间还没有关联同行的人"
            )
            drawRankSection(
                title = "天气分布 Top 5",
                items = report.topWeather,
                emptyText = "这段时间还没有记录天气"
            )
            drawMoodSection()
            drawPhotoWall()
            drawFooter()
            return y
        }

        private fun drawHeader() {
            y = 92f
            drawText(
                text = "拾忆 · 回忆报告",
                x = PAD,
                baseline = y + 32f,
                textSize = 32f,
                color = palette.primary,
                bold = true
            )
            y += 64f
            drawText(
                text = report.periodTitle,
                x = PAD,
                baseline = y + 78f,
                textSize = 84f,
                color = palette.onBackground,
                bold = true
            )
            y += 118f
            drawText(
                text = "把这一段日子，轻轻翻开。",
                x = PAD,
                baseline = y + 34f,
                textSize = 34f,
                color = palette.onSurfaceVariant
            )
            y += 82f
        }

        private fun drawSummary() {
            val innerWidth = CONTENT.toInt() - 88
            val layout = buildLayout(
                text = report.summary,
                width = innerWidth,
                textSize = 42f,
                color = palette.onSurface,
                lineSpacing = 16f
            )
            val cardHeight = 42f + 38f + 20f + layout.height + 42f
            drawCard(PAD, y, CONTENT, cardHeight, palette.surfaceVariant, CARD_RADIUS)
            drawText(
                text = report.summaryTitle,
                x = PAD + 44f,
                baseline = y + 42f + 30f,
                textSize = 28f,
                color = palette.primary,
                bold = true
            )
            drawLayout(layout, PAD + 44f, y + 42f + 38f + 20f)
            y += cardHeight + 50f
        }

        private fun drawMetrics() {
            drawSectionTitle("记录概览")
            val gap = 24f
            val cardWidth = (CONTENT - gap) / 2f
            val cardHeight = 184f
            val items = listOf(
                report.memoryCount to "记忆 · 条",
                report.activeDays to "记录天数 · 天",
                report.photoCount to "照片 · 张",
                report.audioCount to "语音 · 条"
            )
            for (row in 0..1) {
                for (col in 0..1) {
                    val item = items[row * 2 + col]
                    val x = PAD + col * (cardWidth + gap)
                    val top = y
                    drawCard(x, top, cardWidth, cardHeight, palette.surfaceVariant, CARD_RADIUS)
                    drawText(
                        text = item.first.toString(),
                        x = x + 32f,
                        baseline = top + 98f,
                        textSize = 66f,
                        color = palette.primary,
                        bold = true
                    )
                    drawText(
                        text = item.second,
                        x = x + 32f,
                        baseline = top + 150f,
                        textSize = 30f,
                        color = palette.onSurfaceVariant
                    )
                }
                y += cardHeight + gap
            }
            y -= gap

            y += 24f
            val stripHeight = 140f
            drawCard(PAD, y, CONTENT, stripHeight, palette.surfaceVariant, CARD_RADIUS)
            drawText(
                text = "常记录时段",
                x = PAD + 32f,
                baseline = y + 50f,
                textSize = 28f,
                color = palette.onSurfaceVariant
            )
            val periodText = if (report.activePeriodLabel != null) {
                "${report.activePeriodLabel} · ${report.activePeriodRange.orEmpty()}"
            } else {
                "—"
            }
            drawText(
                text = periodText,
                x = PAD + 32f,
                baseline = y + 104f,
                textSize = 40f,
                color = palette.onSurface,
                bold = true
            )
            if (report.activePeriodLabel != null) {
                drawText(
                    text = "占 ${report.activePeriodShare}%",
                    x = PAD + CONTENT - 32f,
                    baseline = y + 82f,
                    textSize = 32f,
                    color = palette.primary,
                    bold = true,
                    align = Paint.Align.RIGHT
                )
            }
            y += stripHeight + 46f
        }

        private fun drawRankSection(
            title: String,
            items: List<com.recallingmemories.domain.model.ReportCountItem>,
            emptyText: String
        ) {
            drawSectionTitle(title)
            val innerPad = 32f
            val rowHeight = 76f
            val rows = maxOf(items.size, 1)
            val cardHeight = innerPad + rows * rowHeight + innerPad - 8f
            drawCard(PAD, y, CONTENT, cardHeight, palette.surfaceVariant, CARD_RADIUS)
            if (items.isEmpty()) {
                drawText(
                    text = emptyText,
                    x = PAD + innerPad,
                    baseline = y + innerPad + 38f,
                    textSize = 32f,
                    color = palette.onSurfaceVariant
                )
            } else {
                items.forEachIndexed { index, item ->
                    val rowTop = y + innerPad + index * rowHeight
                    val baseline = rowTop + 46f
                    drawText(
                        text = (index + 1).toString().padStart(2, '0'),
                        x = PAD + innerPad,
                        baseline = baseline,
                        textSize = 30f,
                        color = palette.primary,
                        bold = true
                    )
                    drawText(
                        text = ellipsize(item.name, 15),
                        x = PAD + innerPad + 72f,
                        baseline = baseline,
                        textSize = 38f,
                        color = palette.onSurface
                    )
                    drawText(
                        text = "${item.count} 次",
                        x = PAD + CONTENT - innerPad,
                        baseline = baseline,
                        textSize = 32f,
                        color = palette.onSurfaceVariant,
                        align = Paint.Align.RIGHT
                    )
                    if (index < items.size - 1) {
                        drawRect(
                            x = PAD + innerPad,
                            top = rowTop + rowHeight - 10f,
                            width = CONTENT - innerPad * 2f,
                            height = 2f,
                            color = withAlpha(palette.outlineVariant, 0.55f)
                        )
                    }
                }
            }
            y += cardHeight + 46f
        }

        private fun drawMoodSection() {
            drawSectionTitle("情绪趋势")
            val cardHeight = if (report.moodPoints.isEmpty()) 160f else 540f
            drawCard(PAD, y, CONTENT, cardHeight, palette.surfaceVariant, CARD_RADIUS)
            if (report.moodPoints.isEmpty()) {
                drawText(
                    text = "还没有带心情的记录",
                    x = PAD + 32f,
                    baseline = y + 92f,
                    textSize = 34f,
                    color = palette.onSurfaceVariant
                )
            } else {
                val averageText = "平均 ${report.moodAverage ?: 0} 分 · ${report.moodTotalCount} 条带心情记录"
                drawText(
                    text = averageText,
                    x = PAD + 32f,
                    baseline = y + 62f,
                    textSize = 30f,
                    color = palette.onSurfaceVariant
                )
                val chartLeft = PAD + 36f
                val chartTop = y + 104f
                val chartWidth = CONTENT - 72f
                val chartHeight = 300f
                val axisCount = report.moodAxisCount.coerceAtLeast(1)
                val slotWidth = chartWidth / axisCount

                drawMoodGrid(chartLeft, chartTop, chartWidth, chartHeight)
                val coords = report.moodPoints.map { point ->
                    val safeSlot = point.slot.coerceIn(0, axisCount - 1)
                    val cx = chartLeft + (safeSlot + 0.5f) * slotWidth
                    val cy = chartTop + (1f - point.score.coerceIn(0, 100) / 100f) * chartHeight
                    cx to cy
                }
                if (canvas != null && coords.isNotEmpty()) {
                    val areaPath = Path().apply {
                        moveTo(coords.first().first, chartTop + chartHeight)
                        coords.forEach { (cx, cy) -> lineTo(cx, cy) }
                        lineTo(coords.last().first, chartTop + chartHeight)
                        close()
                    }
                    val areaPaint = Paint().apply {
                        color = withAlpha(palette.primary, 0.14f)
                        style = Paint.Style.FILL
                        isAntiAlias = true
                    }
                    canvas.drawPath(areaPath, areaPaint)
                }
                if (canvas != null && coords.size > 1) {
                    val linePath = Path().apply {
                        moveTo(coords.first().first, coords.first().second)
                        coords.drop(1).forEach { (cx, cy) -> lineTo(cx, cy) }
                    }
                    val linePaint = Paint().apply {
                        color = palette.primary
                        style = Paint.Style.STROKE
                        strokeWidth = 6f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        isAntiAlias = true
                    }
                    canvas.drawPath(linePath, linePaint)
                }
                if (canvas != null) {
                    val dotPaint = Paint().apply {
                        color = palette.primary
                        style = Paint.Style.FILL
                        isAntiAlias = true
                    }
                    val innerPaint = Paint().apply {
                        color = palette.surfaceVariant
                        style = Paint.Style.FILL
                        isAntiAlias = true
                    }
                    coords.forEach { (cx, cy) ->
                        canvas.drawCircle(cx, cy, 11f, dotPaint)
                        canvas.drawCircle(cx, cy, 4f, innerPaint)
                    }
                }
                val axisBaseline = chartTop + chartHeight + 48f
                val labels = axisLabels()
                drawText(
                    text = labels[0],
                    x = chartLeft,
                    baseline = axisBaseline,
                    textSize = 26f,
                    color = palette.onSurfaceVariant
                )
                drawText(
                    text = labels[1],
                    x = chartLeft + chartWidth / 2f,
                    baseline = axisBaseline,
                    textSize = 26f,
                    color = palette.onSurfaceVariant,
                    align = Paint.Align.CENTER
                )
                drawText(
                    text = labels[2],
                    x = chartLeft + chartWidth,
                    baseline = axisBaseline,
                    textSize = 26f,
                    color = palette.onSurfaceVariant,
                    align = Paint.Align.RIGHT
                )
            }
            y += cardHeight + 46f
        }

        private fun axisLabels(): List<String> = when (report.periodType) {
            ReportPeriodType.YEAR -> listOf("1月", "6月", "12月")
            ReportPeriodType.MONTH -> {
                val days = report.moodAxisCount.coerceAtLeast(1)
                listOf("1日", "${(days + 1) / 2}日", "${days}日")
            }
        }

        private fun drawMoodGrid(left: Float, top: Float, width: Float, height: Float) {
            if (canvas == null) return
            val gridPaint = Paint().apply {
                color = withAlpha(palette.outlineVariant, 0.55f)
                strokeWidth = 2f
                isAntiAlias = true
            }
            listOf(25, 50, 75).forEach { score ->
                val gy = top + (1f - score / 100f) * height
                canvas.drawLine(left, gy, left + width, gy, gridPaint)
            }
            canvas.drawLine(left, top + height, left + width, top + height, gridPaint)
        }

        private fun drawPhotoWall() {
            drawSectionTitle("记忆照片墙")
            if (report.photos.isEmpty()) {
                val cardHeight = 144f
                drawCard(PAD, y, CONTENT, cardHeight, palette.surfaceVariant, CARD_RADIUS)
                drawText(
                    text = "还没有照片，文字也值得被记住。",
                    x = PAD + 32f,
                    baseline = y + 84f,
                    textSize = 32f,
                    color = palette.onSurfaceVariant
                )
                y += cardHeight + 46f
                return
            }
            val gap = 20f
            val tileSize = (CONTENT - gap * 2f) / 3f
            val rows = (report.photos.size + 2) / 3
            report.photos.forEachIndexed { index, photo ->
                val row = index / 3
                val col = index % 3
                val x = PAD + col * (tileSize + gap)
                val top = y + row * (tileSize + gap)
                drawPhotoTile(x, top, tileSize, photo.path)
            }
            y += rows * tileSize + (rows - 1) * gap + 46f
        }

        private fun drawPhotoTile(x: Float, top: Float, size: Float, path: String) {
            if (canvas == null) return
            val rect = RectF(x, top, x + size, top + size)
            canvas.save()
            val clip = Path().apply {
                addRoundRect(rect, 28f, 28f, Path.Direction.CW)
            }
            canvas.clipPath(clip)
            val placeholderPaint = Paint().apply {
                color = palette.surface
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            canvas.drawRect(rect, placeholderPaint)
            val bitmap = decodeSquare(path, size.toInt())
            if (bitmap != null) {
                val side = minOf(bitmap.width, bitmap.height)
                val srcLeft = ((bitmap.width - side) / 2f).toInt()
                val srcTop = ((bitmap.height - side) / 2f).toInt()
                val src = Rect(srcLeft, srcTop, srcLeft + side, srcTop + side)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                canvas.drawBitmap(bitmap, src, rect, paint)
                bitmap.recycle()
            } else {
                val textPaint = Paint().apply {
                    color = palette.onSurfaceVariant
                    textSize = 28f
                    textAlign = Paint.Align.CENTER
                    isAntiAlias = true
                }
                canvas.drawText("照片", rect.centerX(), rect.centerY() + 10f, textPaint)
            }
            canvas.restore()
        }

        private fun drawFooter() {
            y += 6f
            if (canvas != null) {
                val linePaint = Paint().apply {
                    color = withAlpha(palette.outlineVariant, 0.5f)
                    strokeWidth = 2f
                    isAntiAlias = true
                }
                canvas.drawLine(PAD, y, WIDTH - PAD, y, linePaint)
            }
            y += 56f
            drawText(
                text = "拾忆 · 把每一天留成回忆",
                x = WIDTH / 2f,
                baseline = y,
                textSize = 30f,
                color = palette.onSurfaceVariant,
                align = Paint.Align.CENTER
            )
            y += 48f
            drawText(
                text = "本地生成 · 数据只保存在你的设备里",
                x = WIDTH / 2f,
                baseline = y,
                textSize = 26f,
                color = withAlpha(palette.onSurfaceVariant, 0.82f),
                align = Paint.Align.CENTER
            )
            y += 80f
        }

        private fun drawSectionTitle(title: String) {
            y += 8f
            drawText(
                text = title,
                x = PAD,
                baseline = y + 42f,
                textSize = 44f,
                color = palette.onBackground,
                bold = true
            )
            y += 72f
        }

        private fun drawCard(x: Float, top: Float, width: Float, height: Float, color: Int, radius: Float) {
            if (canvas == null) return
            val paint = Paint().apply {
                this.color = color
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            canvas.drawRoundRect(RectF(x, top, x + width, top + height), radius, radius, paint)
        }

        private fun drawRect(x: Float, top: Float, width: Float, height: Float, color: Int) {
            if (canvas == null) return
            val paint = Paint().apply {
                this.color = color
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            canvas.drawRect(x, top, x + width, top + height, paint)
        }

        private fun drawText(
            text: String,
            x: Float,
            baseline: Float,
            textSize: Float,
            color: Int,
            bold: Boolean = false,
            align: Paint.Align = Paint.Align.LEFT
        ) {
            if (canvas == null) return
            val paint = Paint().apply {
                this.color = color
                this.textSize = textSize
                this.textAlign = align
                typeface = Typeface.create("serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
                isAntiAlias = true
            }
            canvas.drawText(text, x, baseline, paint)
        }

        private fun buildLayout(
            text: String,
            width: Int,
            textSize: Float,
            color: Int,
            lineSpacing: Float,
            bold: Boolean = false
        ): StaticLayout {
            val paint = TextPaint().apply {
                this.color = color
                this.textSize = textSize
                typeface = Typeface.create("serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
                isAntiAlias = true
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(lineSpacing, 1f)
                .setIncludePad(false)
                .build()
        }

        private fun drawLayout(layout: StaticLayout, x: Float, top: Float) {
            if (canvas == null) return
            canvas.save()
            canvas.translate(x, top)
            layout.draw(canvas)
            canvas.restore()
        }

        private fun ellipsize(text: String, maxChars: Int): String =
            if (text.length > maxChars) text.take(maxChars) + "…" else text

        private fun withAlpha(color: Int, alpha: Float): Int {
            val clamped = alpha.coerceIn(0f, 1f)
            return Color.argb(
                (Color.alpha(color) * clamped).toInt(),
                Color.red(color),
                Color.green(color),
                Color.blue(color)
            )
        }
    }

    private fun decodeSquare(path: String, targetSize: Int): Bitmap? {
        return try {
            val file = AttachmentStore.resolveFile(path)
            if (!file.exists() || !file.canRead()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetSize &&
                bounds.outHeight / (sample * 2) >= targetSize
            ) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
            val orientation = try {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            val rotation = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (rotation == 0f) {
                decoded
            } else {
                val matrix = Matrix().apply { postRotate(rotation) }
                val rotated = Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height, matrix, true
                )
                if (rotated !== decoded) decoded.recycle()
                rotated
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }
}