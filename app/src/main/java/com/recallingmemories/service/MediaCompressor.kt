package com.recallingmemories.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaCompressor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val MAX_DIMENSION = 2048f
        private const val JPEG_QUALITY = 85
        private const val MAX_VIDEO_DURATION_MS = 30_000L
    }

    fun compressImage(data: ByteArray): ByteArray? {
        return try {
            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size) ?: return null

            val width = bitmap.width.toFloat()
            val height = bitmap.height.toFloat()
            val scale = if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
                minOf(MAX_DIMENSION / width, MAX_DIMENSION / height)
            } else {
                1f
            }

            val newWidth = (width * scale).toInt()
            val newHeight = (height * scale).toInt()

            val scaledBitmap = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)

            val outputStream = java.io.ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)

            // createScaledBitmap 在 scale==1f 时返回同一实例，原来 if(scaledBitmap!=bitmap)
            // 会两个 recycle 都跳过导致泄漏。这里分别处理：仅当不是同一实例时回收源 bitmap，
            // 缩放后的 bitmap 用完总是回收。
            if (scaledBitmap !== bitmap) bitmap.recycle()
            scaledBitmap.recycle()

            outputStream.toByteArray()
        } catch (e: Exception) {
            null
        }
    }
}
