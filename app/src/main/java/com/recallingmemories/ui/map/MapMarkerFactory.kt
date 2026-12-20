package com.recallingmemories.ui.map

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
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.recallingmemories.domain.usecase.MapMarkerPolicy
import java.io.File

/**
 * 绘制高德地图上的打卡卡片标记：白色圆角卡片 + 品牌色小指针，
 * 左侧展示照片缩略图（无照片时展示地点/记忆首字），右侧展示地点名与记忆文字摘要。
 *
 * 注意：高德 SDK 的 BitmapDescriptor 不保证持有底层 Bitmap 的强引用，
 * 必须由调用方通过 MarkerVisual 一并缓存，否则地图瓦片加载或 GC 后标记会消失。
 */
object MapMarkerFactory {

    data class MarkerVisual(
        val descriptor: BitmapDescriptor,
        val bitmap: Bitmap
    )

    private const val CARD_WIDTH_DP = 126f
    private const val CARD_HEIGHT_DP = 46f
    private const val TAIL_DP = 8f
    private const val SHADOW_MARGIN_DP = 3f

    fun createMarker(
        context: Context,
        accentColor: Int,
        title: String,
        subtitle: String,
        photoFile: File?
    ): MarkerVisual {
        val density = context.resources.displayMetrics.density
        val margin = SHADOW_MARGIN_DP * density
        val width = ((CARD_WIDTH_DP + SHADOW_MARGIN_DP * 2) * density).toInt().coerceAtLeast(64)
        val height = ((CARD_HEIGHT_DP + TAIL_DP + SHADOW_MARGIN_DP * 2) * density)
            .toInt().coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cardLeft = margin
        val cardTop = margin
        val cardRight = width - margin
        val cardBottom = cardTop + CARD_HEIGHT_DP * density
        val corner = 15f * density
        val centerX = width / 2f

        // 卡片底部地面投影
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 20, 28, 45)
        }
        canvas.drawRoundRect(
            RectF(cardLeft + density, cardTop + 2.5f * density, cardRight + density, cardBottom + 3f * density),
            corner,
            corner,
            shadowPaint
        )

        // 品牌色指针（先画，让顶部被卡片自然盖住）
        val tailPath = Path().apply {
            moveTo(centerX - 6.5f * density, cardBottom - density)
            lineTo(centerX, cardBottom + TAIL_DP * density)
            lineTo(centerX + 6.5f * density, cardBottom - density)
            close()
        }
        canvas.drawPath(tailPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })

        // 白色卡片与细描边
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        canvas.drawRoundRect(
            cardRect,
            corner,
            corner,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(
            cardRect,
            corner,
            corner,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(34, 40, 52, 72)
                style = Paint.Style.STROKE
                strokeWidth = density
            }
        )

        // 左侧头像：有照片时显示圆形缩略图，否则显示首字
        val avatarRadius = 15.5f * density
        val avatarCx = cardLeft + 22.5f * density
        val avatarCy = cardTop + CARD_HEIGHT_DP * density / 2f
        val thumbnail = photoFile?.let { decodeThumbnail(it, (avatarRadius * 2).toInt()) }
        if (thumbnail != null) {
            val saveCount = canvas.save()
            val clipPath = Path().apply {
                addCircle(avatarCx, avatarCy, avatarRadius - density, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val side = minOf(thumbnail.width, thumbnail.height).coerceAtLeast(1)
            val src = Rect(
                (thumbnail.width - side) / 2,
                (thumbnail.height - side) / 2,
                (thumbnail.width + side) / 2,
                (thumbnail.height + side) / 2
            )
            val dst = RectF(
                avatarCx - avatarRadius,
                avatarCy - avatarRadius,
                avatarCx + avatarRadius,
                avatarCy + avatarRadius
            )
            canvas.drawBitmap(thumbnail, src, dst, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                isFilterBitmap = true
            })
            canvas.restoreToCount(saveCount)
            thumbnail.recycle()
            // 白色描边 + 品牌色细环
            canvas.drawCircle(
                avatarCx,
                avatarCy,
                avatarRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 2f * density
                }
            )
            canvas.drawCircle(
                avatarCx,
                avatarCy,
                avatarRadius + 0.5f * density,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    alpha = 110
                    style = Paint.Style.STROKE
                    strokeWidth = density
                }
            )
        } else {
            canvas.drawCircle(
                avatarCx,
                avatarCy,
                avatarRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            )
            val avatarText = MapMarkerPolicy.markerAvatarChar(title)
            val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 15f * density
            }
            val avatarTextY = avatarCy - (avatarPaint.descent() + avatarPaint.ascent()) / 2f
            canvas.drawText(avatarText, avatarCx, avatarTextY, avatarPaint)
        }

        // 右侧文字：地点名 + 记忆摘要
        val textLeft = avatarCx + avatarRadius + 7f * density
        val textRight = cardRight - 8f * density
        val maxTextWidth = (textRight - textLeft).coerceAtLeast(8f * density)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(43, 47, 54)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 12f * density
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(122, 130, 144)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 9.5f * density
        }
        val titleLine = ellipsize(title, titlePaint, maxTextWidth)
        val subtitleLine = ellipsize(subtitle, subtitlePaint, maxTextWidth)
        val titleBaseline = cardTop + 19.5f * density
        val subtitleBaseline = cardTop + 34.5f * density
        canvas.drawText(titleLine, textLeft, titleBaseline, titlePaint)
        canvas.drawText(subtitleLine, textLeft, subtitleBaseline, subtitlePaint)

        return MarkerVisual(
            descriptor = BitmapDescriptorFactory.fromBitmap(bitmap),
            bitmap = bitmap
        )
    }

    /** 按宽度截断并补省略号，避免文字溢出卡片；截断时不会把 emoji 等代理对切成半个字符。 */
    internal fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isEmpty() || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1) {
            var safeEnd = end
            if (safeEnd < text.length && text[safeEnd - 1].isHighSurrogate() &&
                text[safeEnd].isLowSurrogate()
            ) {
                safeEnd -= 1
            }
            val candidate = text.substring(0, safeEnd).trimEnd()
            if (candidate.isNotEmpty() && paint.measureText(candidate + ellipsis) <= maxWidth) {
                return candidate + ellipsis
            }
            end = safeEnd - 1
        }
        return ellipsis
    }

    /** 解码小尺寸缩略图，失败时返回 null（标记退回首字头像）。 */
    private fun decodeThumbnail(file: File, targetSizePx: Int): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            val target = targetSizePx.coerceAtLeast(32) * 2
            while (bounds.outWidth / sampleSize > target || bounds.outHeight / sampleSize > target) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }
}