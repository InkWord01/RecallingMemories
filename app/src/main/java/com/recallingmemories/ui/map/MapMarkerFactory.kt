package com.recallingmemories.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.recallingmemories.domain.usecase.MapMarkerPolicy

/** 绘制高德地图上的打卡点小指针：水滴形品牌色指针 + 白色圆形徽标内显示打卡条数。 */
object MapMarkerFactory {

    fun createPin(
        context: Context,
        accentColor: Int,
        count: Int
    ): BitmapDescriptor {
        val density = context.resources.displayMetrics.density
        val width = (44f * density).toInt().coerceAtLeast(48)
        val height = (54f * density).toInt().coerceAtLeast(56)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = width / 2f
        val circleCy = height * 0.37f
        val radius = width * 0.36f

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 0, 0, 0)
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = density * 1.6f
        }

        // 地面投影
        canvas.drawOval(
            cx - radius * 0.72f,
            height - density * 7f,
            cx + radius * 0.72f,
            height - density * 1.5f,
            shadow
        )

        // 水滴形指针：圆形与下方三角合并为一条路径，描边干净无内部交线
        val circlePath = Path().apply { addCircle(cx, circleCy, radius, Path.Direction.CW) }
        val tipPath = Path().apply {
            moveTo(cx - radius * 0.64f, circleCy + radius * 0.58f)
            lineTo(cx, height - density * 1.5f)
            lineTo(cx + radius * 0.64f, circleCy + radius * 0.58f)
            close()
        }
        val pinPath = Path().apply {
            op(circlePath, tipPath, Path.Op.UNION)
        }
        canvas.drawPath(pinPath, fill)
        canvas.drawPath(pinPath, stroke)

        // 白色内圈
        val innerRadius = radius * 0.68f
        canvas.drawCircle(cx, circleCy, innerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        // 打卡条数
        val text = MapMarkerPolicy.badgeText(count)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (text.length >= 3) innerRadius * 0.82f else innerRadius * 1.12f
        }
        val textY = circleCy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, cx, textY, textPaint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}