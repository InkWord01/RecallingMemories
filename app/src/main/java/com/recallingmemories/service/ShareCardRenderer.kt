package com.recallingmemories.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.recallingmemories.domain.model.Memory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShareCardRenderer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val CARD_WIDTH = 1080
        private const val CARD_HEIGHT = 1440
        private const val PADDING = 80f
    }

    fun render(memory: Memory, template: Template = Template.MINIMAL): ByteArray? {
        return try {
            val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            when (template) {
                Template.MINIMAL -> renderMinimal(canvas, memory)
                Template.POLAROID -> renderPolaroid(canvas, memory)
                Template.KRAFT -> renderKraft(canvas, memory)
                else -> renderMinimal(canvas, memory)
            }

            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            bitmap.recycle()
            outputStream.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    private fun renderMinimal(canvas: Canvas, memory: Memory) {
        canvas.drawColor(Color.parseColor("#141426"))

        val datePaint = TextPaint().apply {
            color = Color.parseColor("#D9D9D9")
            textSize = 36f
            typeface = Typeface.create("serif", Typeface.NORMAL)
            isAntiAlias = true
        }

        val sdf = SimpleDateFormat("yyyy 年 M 月 d 日", Locale.CHINA)
        canvas.drawText(sdf.format(memory.createdAt), PADDING, PADDING + 40f, datePaint)

        memory.locationName?.let { location ->
            val locationPaint = TextPaint().apply {
                color = Color.parseColor("#D9D9D9")
                textSize = 28f
                isAntiAlias = true
            }
            canvas.drawText("📍 $location", PADDING, PADDING + 80f, locationPaint)
        }

        if (memory.text.isNotEmpty()) {
            val textPaint = TextPaint().apply {
                color = Color.WHITE
                textSize = 56f
                typeface = Typeface.create("serif", Typeface.BOLD)
                isAntiAlias = true
            }

            val textLayout = StaticLayout.Builder.obtain(
                memory.text, 0, memory.text.length, textPaint, (CARD_WIDTH - PADDING * 2).toInt()
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(14f, 1f)
                .build()

            canvas.save()
            canvas.translate(PADDING, CARD_HEIGHT / 2f - textLayout.height / 2f)
            textLayout.draw(canvas)
            canvas.restore()
        }

        val brandPaint = TextPaint().apply {
            color = Color.parseColor("#99FFFFFF")
            textSize = 22f
            typeface = Typeface.create("serif", Typeface.NORMAL)
            isAntiAlias = true
        }
        canvas.drawText("✨ 拾忆", PADDING, CARD_HEIGHT - PADDING, brandPaint)
    }

    private fun renderPolaroid(canvas: Canvas, memory: Memory) {
        canvas.drawColor(Color.parseColor("#F5F0E6"))

        val framePaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            setShadowLayer(20f, 0f, 12f, Color.parseColor("#26000000"))
        }

        val frameLeft = 80f
        val frameTop = 120f
        val frameRight = CARD_WIDTH - 80f
        val frameBottom = CARD_HEIGHT - 160f
        canvas.drawRoundRect(frameLeft, frameTop, frameRight, frameBottom, 12f, 12f, framePaint)

        val textPaint = TextPaint().apply {
            color = Color.parseColor("#D9000000")
            textSize = 32f
            isAntiAlias = true
        }

        val textY = frameBottom - 100f
        if (memory.text.isNotEmpty()) {
            val displayText = if (memory.text.length > 100) memory.text.substring(0, 100) + "…" else memory.text
            canvas.drawText(displayText, frameLeft + 24f, textY, textPaint)
        }

        val datePaint = TextPaint().apply {
            color = Color.parseColor("#80000000")
            textSize = 22f
            isAntiAlias = true
        }
        val sdf = SimpleDateFormat("拾忆 · yyyy/M/d", Locale.CHINA)
        canvas.drawText(sdf.format(memory.createdAt), frameLeft + 24f, frameBottom - 60f, datePaint)
    }

    private fun renderKraft(canvas: Canvas, memory: Memory) {
        canvas.drawColor(Color.parseColor("#EBDBC0"))

        val titlePaint = TextPaint().apply {
            color = Color.parseColor("#523828")
            textSize = 56f
            typeface = Typeface.create("serif", Typeface.BOLD)
            isAntiAlias = true
        }

        val sdf = SimpleDateFormat("M 月 d 日", Locale.CHINA)
        canvas.drawText(sdf.format(memory.createdAt), PADDING, PADDING + 60f, titlePaint)

        if (memory.text.isNotEmpty()) {
            val textPaint = TextPaint().apply {
                color = Color.parseColor("#2E1F14")
                textSize = 48f
                typeface = Typeface.create("serif", Typeface.NORMAL)
                isAntiAlias = true
            }

            val textLayout = StaticLayout.Builder.obtain(
                memory.text, 0, memory.text.length, textPaint, (CARD_WIDTH - PADDING * 2).toInt()
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(12f, 1f)
                .build()

            canvas.save()
            canvas.translate(PADDING, 200f)
            textLayout.draw(canvas)
            canvas.restore()
        }

        val metaPaint = TextPaint().apply {
            color = Color.parseColor("#523828")
            textSize = 26f
            isAntiAlias = true
        }

        memory.locationName?.let { location ->
            canvas.drawText("📍 $location", PADDING, CARD_HEIGHT - 160f, metaPaint)
        }

        val brandPaint = TextPaint().apply {
            color = Color.parseColor("#99523828")
            textSize = 22f
            typeface = Typeface.create("serif", Typeface.NORMAL)
            isAntiAlias = true
        }
        canvas.drawText("— 拾忆 RecallingMemories —", PADDING, CARD_HEIGHT - PADDING, brandPaint)
    }

    enum class Template(val displayName: String, val isPro: Boolean) {
        MINIMAL("极简", false),
        POLAROID("拍立得", false),
        KRAFT("卡纸", false),
        MAGAZINE("杂志", true),
        FILM("胶片", true),
        INK("水墨", true),
        NEON("霓虹", true)
    }
}
