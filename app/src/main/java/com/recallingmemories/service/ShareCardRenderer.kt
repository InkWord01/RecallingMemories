package com.recallingmemories.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.ShareCardOptions
import com.recallingmemories.domain.usecase.MarkdownFormat
import com.recallingmemories.domain.usecase.ShareCardPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShareCardRenderer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val JPEG_QUALITY = 92
    }

    private data class CardLayout(
        val width: Float,
        val height: Float
    ) {
        val pad: Float get() = width * 0.075f
    }

    fun render(
        memory: Memory,
        template: Template = Template.MINIMAL,
        options: ShareCardOptions = ShareCardOptions()
    ): ByteArray? {
        val width = options.aspect.width
        val height = options.aspect.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val coverPath = ShareCardPolicy.coverImagePath(ShareCardPolicy.coverPhoto(memory, options))
        val coverBitmap = coverPath?.let { decodeScaledBitmap(it, maxOf(width, height)) }
        return try {
            val canvas = Canvas(bitmap)
            val layout = CardLayout(width.toFloat(), height.toFloat())
            when (template) {
                Template.MINIMAL -> renderMinimal(canvas, memory, options, layout, coverBitmap)
                Template.POLAROID -> renderPolaroid(canvas, memory, options, layout, coverBitmap)
                Template.KRAFT -> renderKraft(canvas, memory, options, layout, coverBitmap)
            }

            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
            outputStream.toByteArray()
        } catch (e: Exception) {
            null
        } finally {
            // 无论渲染成功或异常都要 recycle，避免 native 内存泄漏。
            bitmap.recycle()
            coverBitmap?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun renderMinimal(
        canvas: Canvas,
        memory: Memory,
        options: ShareCardOptions,
        layout: CardLayout,
        cover: Bitmap?
    ) {
        val w = layout.width
        val h = layout.height
        val pad = layout.pad
        drawGradientBackground(
            canvas, w, h,
            intArrayOf(
                Color.parseColor("#10101F"),
                Color.parseColor("#241D3D"),
                Color.parseColor("#141226")
            )
        )
        drawGlow(canvas, w * 0.9f, h * 0.12f, w * 0.62f, Color.parseColor("#334E3FA8"))

        val datePaint = textPaint("#D9D9E6", w * 0.034f, serif = true)
        val topBaseline = pad + datePaint.textSize
        val dateText = ShareCardPolicy.formatDate(
            memory.createdAt,
            options.dateStyle,
            options.hideSpecificTime
        )
        canvas.drawText(dateText, pad, topBaseline, datePaint)
        var headerBottom = topBaseline + w * 0.022f

        val meta = ShareCardPolicy.metaLine(memory, options)
        if (meta != null) {
            val locPaint = textPaint("#B9B3D6", w * 0.027f)
            val locBaseline = headerBottom + locPaint.textSize
            canvas.drawText(
                ellipsize(meta, locPaint, w - pad * 2f),
                pad,
                locBaseline,
                locPaint
            )
            headerBottom = locBaseline + w * 0.02f
        }

        val people = ShareCardPolicy.visiblePeople(memory, options)
        val footerReserve = (if (options.showWatermark) w * 0.075f else w * 0.03f) +
            (if (people.isNotEmpty()) w * 0.075f else 0f)
        val contentTop = headerBottom + w * 0.02f
        val contentBottom = h - pad - footerReserve

        var bodyTop = contentTop
        if (cover != null) {
            val usable = (contentBottom - contentTop).coerceAtLeast(w * 0.3f)
            val photoHeight = minOf(usable * 0.58f, w * 0.72f)
            val photoRect = RectF(pad, contentTop, w - pad, contentTop + photoHeight)
            drawCoverPhoto(
                canvas, cover, photoRect, w * 0.04f,
                intArrayOf(
                    Color.parseColor("#2A2448"),
                    Color.parseColor("#4A3B78"),
                    Color.parseColor("#1E1A33")
                )
            )
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = w * 0.004f
                color = Color.parseColor("#33FFFFFF")
            }
            canvas.drawRoundRect(photoRect, w * 0.04f, w * 0.04f, borderPaint)
            bodyTop = photoRect.bottom + w * 0.045f
        }

        if (memory.text.isNotBlank() && contentBottom - bodyTop > w * 0.04f) {
            val bodyPaint = textPaint("#FFFFFF", w * 0.052f, bold = true, serif = true)
            val bodyLayout = buildBodyLayout(
                text = MarkdownFormat.plainText(memory.text),
                paint = bodyPaint,
                maxWidth = (w - pad * 2f).toInt(),
                availableHeight = contentBottom - bodyTop,
                maxLinesCap = if (cover != null) 8 else 14,
                lineSpacingExtra = w * 0.012f
            )
            val y = if (cover == null) {
                bodyTop + ((contentBottom - bodyTop - bodyLayout.height) / 2f).coerceAtLeast(0f)
            } else {
                bodyTop
            }
            canvas.save()
            canvas.translate(pad, y)
            bodyLayout.draw(canvas)
            canvas.restore()
        }

        if (people.isNotEmpty()) {
            val brandReserve = if (options.showWatermark) w * 0.055f else 0f
            val centerY = h - pad - brandReserve - w * 0.028f
            drawPeopleRow(
                canvas = canvas,
                people = people,
                left = pad,
                centerY = centerY,
                maxWidth = w - pad * 2f,
                textColor = "#D9D9E6",
                avatarBgColors = intArrayOf(
                    Color.parseColor("#6C5CE7"),
                    Color.parseColor("#E17055"),
                    Color.parseColor("#00A8A8")
                ),
                textSize = w * 0.024f,
                avatarRadius = w * 0.019f
            )
        }

        if (options.showWatermark) {
            val brandPaint = textPaint("#99FFFFFF", w * 0.022f, serif = true)
            canvas.drawText("✨ 拾忆", pad, h - pad, brandPaint)
        }
    }

    private fun renderPolaroid(
        canvas: Canvas,
        memory: Memory,
        options: ShareCardOptions,
        layout: CardLayout,
        cover: Bitmap?
    ) {
        val w = layout.width
        val h = layout.height
        val pad = layout.pad
        drawGradientBackground(
            canvas, w, h,
            intArrayOf(
                Color.parseColor("#FFF6EA"),
                Color.parseColor("#F0E0CA"),
                Color.parseColor("#E8D3B8")
            )
        )
        drawGlow(canvas, w * 0.15f, h * 0.15f, w * 0.55f, Color.parseColor("#33FFC79A"))

        val frameLeft = pad * 0.9f
        val frameTop = w * 0.085f
        val frameRight = w - pad * 0.9f
        val frameBottom = h - pad * 0.85f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16000000")
        }
        canvas.drawRoundRect(
            RectF(frameLeft + w * 0.008f, frameTop + w * 0.02f, frameRight + w * 0.008f, frameBottom + w * 0.02f),
            18f, 18f, shadowPaint
        )
        canvas.drawRoundRect(
            RectF(frameLeft, frameTop, frameRight, frameBottom),
            18f, 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )

        val innerPad = w * 0.042f
        val innerLeft = frameLeft + innerPad
        val innerRight = frameRight - innerPad
        val innerTop = frameTop + innerPad
        val innerWidth = (innerRight - innerLeft).coerceAtLeast(1f)
        val gap = w * 0.012f

        val textPaint = textPaint("#D9000000", w * 0.032f)
        val bodyLayout = if (memory.text.isNotBlank()) {
            buildBodyLayout(
                text = MarkdownFormat.plainText(memory.text),
                paint = textPaint,
                maxWidth = innerWidth.toInt(),
                availableHeight = w * 0.16f,
                maxLinesCap = 2,
                lineSpacingExtra = w * 0.008f
            )
        } else {
            null
        }
        val datePaint = textPaint("#80000000", w * 0.022f)
        val meta = ShareCardPolicy.metaLine(memory, options)
        val locPaint = textPaint("#99000000", w * 0.021f)
        val people = ShareCardPolicy.visiblePeople(memory, options)
        val brandPaint = textPaint("#80000000", w * 0.020f, serif = true)
        val avatarRadius = w * 0.015f
        val peopleRowHeight = maxOf(avatarRadius * 2f, w * 0.024f * 1.4f)

        var captionHeight = 0f
        if (bodyLayout != null) captionHeight += bodyLayout.height + gap
        captionHeight += datePaint.textSize * 1.35f
        if (meta != null) captionHeight += locPaint.textSize * 1.35f
        if (people.isNotEmpty()) captionHeight += peopleRowHeight + gap
        if (options.showWatermark) captionHeight += brandPaint.textSize * 1.45f

        val innerBottom = frameBottom - innerPad
        val photoBottom = (innerBottom - captionHeight - gap).coerceAtLeast(innerTop + w * 0.22f)
        val photoRect = RectF(innerLeft, innerTop, innerRight, photoBottom)
        drawCoverPhoto(
            canvas, cover, photoRect, w * 0.012f,
            intArrayOf(
                Color.parseColor("#F6C8A8"),
                Color.parseColor("#D99A8E"),
                Color.parseColor("#B47B9E")
            )
        )

        var y = photoBottom + gap
        if (bodyLayout != null) {
            canvas.save()
            canvas.translate(innerLeft, y)
            bodyLayout.draw(canvas)
            canvas.restore()
            y += bodyLayout.height + gap
        }

        val dateText = ShareCardPolicy.formatDate(
            memory.createdAt,
            options.dateStyle,
            options.hideSpecificTime
        )
        val dateBaseline = y + datePaint.textSize * 0.95f
        canvas.drawText(ellipsize(dateText, datePaint, innerWidth), innerLeft, dateBaseline, datePaint)
        y = dateBaseline + gap * 0.4f

        if (meta != null) {
            val locBaseline = y + locPaint.textSize * 1.1f
            canvas.drawText(
                ellipsize(meta, locPaint, innerWidth),
                innerLeft,
                locBaseline,
                locPaint
            )
            y = locBaseline + gap * 0.2f
        }

        if (people.isNotEmpty()) {
            val centerY = minOf(y + peopleRowHeight / 2f, innerBottom - brandPaint.textSize * 1.5f)
            drawPeopleRow(
                canvas = canvas,
                people = people,
                left = innerLeft,
                centerY = centerY,
                maxWidth = innerWidth,
                textColor = "#99000000",
                avatarBgColors = intArrayOf(
                    Color.parseColor("#D99A8E"),
                    Color.parseColor("#B47B9E"),
                    Color.parseColor("#8CA89B")
                ),
                textSize = w * 0.022f,
                avatarRadius = avatarRadius
            )
            y += peopleRowHeight + gap * 0.4f
        }

        if (options.showWatermark) {
            val brandText = "— 拾忆 —"
            val bx = innerLeft + (innerWidth - brandPaint.measureText(brandText)) / 2f
            val by = minOf(y + brandPaint.textSize, innerBottom - brandPaint.textSize * 0.2f)
            canvas.drawText(brandText, bx, by, brandPaint)
        }
    }

    private fun renderKraft(
        canvas: Canvas,
        memory: Memory,
        options: ShareCardOptions,
        layout: CardLayout,
        cover: Bitmap?
    ) {
        val w = layout.width
        val h = layout.height
        val pad = layout.pad
        drawGradientBackground(
            canvas, w, h,
            intArrayOf(
                Color.parseColor("#F2E4CA"),
                Color.parseColor("#E6D2AE"),
                Color.parseColor("#DCC49C")
            )
        )

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.005f
            color = Color.parseColor("#4D523828")
        }
        val inset = pad * 0.45f
        canvas.drawRect(inset, inset, w - inset, h - inset, borderPaint)

        val datePaint = textPaint("#523828", w * 0.05f, bold = true, serif = true)
        val dateText = ShareCardPolicy.formatDate(
            memory.createdAt,
            options.dateStyle,
            options.hideSpecificTime
        )
        val dateBaseline = pad + datePaint.textSize * 0.85f
        canvas.drawText(ellipsize(dateText, datePaint, w - pad * 2f), pad, dateBaseline, datePaint)
        var headerBottom = dateBaseline + datePaint.textSize * 0.35f

        val meta = ShareCardPolicy.metaLine(memory, options)
        if (meta != null) {
            val locPaint = textPaint("#99523828", w * 0.026f)
            val locBaseline = headerBottom + locPaint.textSize
            canvas.drawText(
                ellipsize(meta, locPaint, w - pad * 2f),
                pad,
                locBaseline,
                locPaint
            )
            headerBottom = locBaseline + w * 0.02f
        }

        val people = ShareCardPolicy.visiblePeople(memory, options)
        val brandPaint = textPaint("#99523828", w * 0.022f, serif = true)
        val footerReserve = (if (options.showWatermark) w * 0.07f else w * 0.025f) +
            (if (people.isNotEmpty()) w * 0.08f else 0f)
        val contentTop = headerBottom + w * 0.03f
        val contentBottom = h - pad - footerReserve

        var bodyTop = contentTop
        if (cover != null) {
            val usable = (contentBottom - contentTop).coerceAtLeast(w * 0.3f)
            val photoHeight = minOf(usable * 0.50f, w * 0.54f)
            val photoRect = RectF(pad, contentTop, w - pad, contentTop + photoHeight)
            val photoBack = RectF(
                photoRect.left - w * 0.012f,
                photoRect.top - w * 0.012f,
                photoRect.right + w * 0.012f,
                photoRect.bottom + w * 0.012f
            )
            canvas.drawRoundRect(
                photoBack, w * 0.018f, w * 0.018f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6FFF8EC") }
            )
            drawCoverPhoto(
                canvas, cover, photoRect, w * 0.01f,
                intArrayOf(
                    Color.parseColor("#D8B98A"),
                    Color.parseColor("#B98D63"),
                    Color.parseColor("#9A6E4B")
                )
            )
            bodyTop = photoRect.bottom + w * 0.045f
        }

        if (memory.text.isNotBlank() && contentBottom - bodyTop > w * 0.04f) {
            val bodyPaint = textPaint("#2E1F14", w * 0.046f, serif = true)
            val bodyLayout = buildBodyLayout(
                text = MarkdownFormat.plainText(memory.text),
                paint = bodyPaint,
                maxWidth = (w - pad * 2f).toInt(),
                availableHeight = contentBottom - bodyTop,
                maxLinesCap = if (cover != null) 7 else 12,
                lineSpacingExtra = w * 0.012f
            )
            canvas.save()
            canvas.translate(pad, bodyTop)
            bodyLayout.draw(canvas)
            canvas.restore()
        }

        if (people.isNotEmpty()) {
            val brandReserve = if (options.showWatermark) w * 0.055f else 0f
            val centerY = h - pad - brandReserve - w * 0.03f
            drawPeopleRow(
                canvas = canvas,
                people = people,
                left = pad,
                centerY = centerY,
                maxWidth = w - pad * 2f,
                textColor = "#99523828",
                avatarBgColors = intArrayOf(
                    Color.parseColor("#A87555"),
                    Color.parseColor("#8C6A5D"),
                    Color.parseColor("#7D8C68")
                ),
                textSize = w * 0.024f,
                avatarRadius = w * 0.018f
            )
        }

        if (options.showWatermark) {
            canvas.drawText("— 拾忆 RecallingMemories —", pad, h - pad, brandPaint)
        }
    }

    private fun drawGradientBackground(canvas: Canvas, width: Float, height: Float, colors: IntArray) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width * 0.35f, height,
                colors, null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }

    private fun drawGlow(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, radius, color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private fun drawCoverPhoto(
        canvas: Canvas,
        cover: Bitmap?,
        rect: RectF,
        cornerRadius: Float,
        fallbackColors: IntArray
    ) {
        if (rect.width() <= 1f || rect.height() <= 1f) return
        canvas.save()
        val path = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.clipPath(path)
        if (cover != null && !cover.isRecycled) {
            val src = centerCropRect(cover.width, cover.height, rect.width(), rect.height())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(cover, src, rect, paint)
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    fallbackColors, null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, paint)
        }
        canvas.restore()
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

    private fun decodeScaledBitmap(path: String, maxDimension: Int): Bitmap? {
        return try {
            val uri = Uri.parse(path)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)?.use {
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
            if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOptions)
                }
            } else {
                BitmapFactory.decodeFile(resolveAttachmentFile(path).absolutePath, decodeOptions)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun resolveAttachmentFile(path: String): java.io.File {
        val file = java.io.File(path)
        if (file.isAbsolute) return file
        val underAttachments = java.io.File(java.io.File(context.filesDir, "Attachments"), path)
        return if (underAttachments.exists()) underAttachments else java.io.File(context.filesDir, path)
    }

    private fun drawPeopleRow(
        canvas: Canvas,
        people: List<Person>,
        left: Float,
        centerY: Float,
        maxWidth: Float,
        textColor: String,
        avatarBgColors: IntArray,
        textSize: Float,
        avatarRadius: Float
    ): Float {
        val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val initialPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = avatarRadius * 0.95f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val spacing = avatarRadius * 2f + 10f
        val shownPeople = people.take(3)
        var x = left
        shownPeople.forEachIndexed { index, person ->
            avatarPaint.color = avatarBgColors[index % avatarBgColors.size]
            canvas.drawCircle(x + avatarRadius, centerY, avatarRadius, avatarPaint)
            val initial = person.name.trim().firstOrNull()?.toString() ?: "?"
            val baseline = centerY - (initialPaint.ascent() + initialPaint.descent()) / 2f
            canvas.drawText(initial, x + avatarRadius, baseline, initialPaint)
            x += spacing
        }

        val summary = ShareCardPolicy.peopleSummary(people)
        val namesStart = left + shownPeople.size * spacing + 6f
        val available = (left + maxWidth - namesStart).coerceAtLeast(0f)
        if (summary.isNotEmpty() && available > 24f) {
            val namePaint = textPaint(textColor, textSize)
            val text = ellipsize(summary, namePaint, available)
            val baseline = centerY - (namePaint.ascent() + namePaint.descent()) / 2f
            canvas.drawText(text, namesStart, baseline, namePaint)
        }
        return centerY + avatarRadius
    }

    private fun textPaint(
        colorHex: String,
        size: Float,
        bold: Boolean = false,
        serif: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): TextPaint = TextPaint().apply {
        color = Color.parseColor(colorHex)
        textSize = size
        isAntiAlias = true
        textAlign = align
        typeface = Typeface.create(
            if (serif) "serif" else "sans-serif",
            if (bold) Typeface.BOLD else Typeface.NORMAL
        )
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    private fun buildBodyLayout(
        text: String,
        paint: TextPaint,
        maxWidth: Int,
        availableHeight: Float,
        maxLinesCap: Int,
        lineSpacingExtra: Float
    ): StaticLayout {
        val safeWidth = maxWidth.coerceAtLeast(1)
        val lineHeight = (paint.descent() - paint.ascent() + lineSpacingExtra).coerceAtLeast(1f)
        val maxLines = (availableHeight / lineHeight).toInt().coerceIn(1, maxLinesCap)
        val safeText = if (text.length > 1000) text.take(1000) + "…" else text
        return StaticLayout.Builder.obtain(safeText, 0, safeText.length, paint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(lineSpacingExtra, 1f)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    enum class Template(val displayName: String) {
        MINIMAL("极简"),
        POLAROID("拍立得"),
        KRAFT("卡纸")
    }
}