package com.recallingmemories.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File

/**
 * 照片缩略图生成：照片导入时按最长边 512px 采样解码并写入 files/thumbnails，
 * 原图保持不变。旧记忆没有缩略图时由界面在 IO 线程按需补生成，同一源文件只生成一次。
 */
object ThumbnailGenerator {
    const val MAX_DIMENSION = 512
    private const val THUMB_DIR = "thumbnails"
    private const val JPEG_QUALITY = 82

    fun thumbnailFile(context: Context, source: File): File {
        val safeKey = source.nameWithoutExtension
            .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { "photo" }
        val dir = File(context.filesDir, THUMB_DIR).apply { mkdirs() }
        return File(dir, "${safeKey}.jpg")
    }

    fun ensureForAttachment(
        context: Context,
        source: File,
        thumbnailPath: String?
    ): File? {
        if (!source.exists() || source.length() <= 0L) return null
        val stored = thumbnailPath?.takeIf { it.isNotBlank() }?.let { raw ->
            if (File(raw).isAbsolute) File(raw) else File(AttachmentStore.getRootDir(), raw)
        }
        if (stored != null && stored.exists() && stored.length() > 0L) return stored
        return ensurePhotoThumbnail(context, source)
    }

    fun ensurePhotoThumbnail(context: Context, source: File): File? {
        if (!source.exists() || source.length() <= 0L) return null
        val target = thumbnailFile(context, source)
        if (target.exists() && target.length() > 0L) return target

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        val outWidth = bounds.outWidth
        val outHeight = bounds.outHeight
        if (outWidth <= 0 || outHeight <= 0) return null

        var sampleSize = 1
        while (maxOf(outWidth / sampleSize, outHeight / sampleSize) > MAX_DIMENSION * 2) {
            sampleSize *= 2
        }
        val decoded = try {
            BitmapFactory.decodeFile(
                source.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
            )
        } catch (_: Throwable) {
            null
        } ?: return null

        var working = applyExifOrientation(decoded, source)
        if (working !== decoded) decoded.recycle()
        val longest = maxOf(working.width, working.height)
        if (longest > MAX_DIMENSION) {
            val scale = MAX_DIMENSION.toFloat() / longest.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                working,
                (working.width * scale).toInt().coerceAtLeast(1),
                (working.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (scaled !== working) working.recycle()
            working = scaled
        }

        val temp = File(target.parentFile, "${target.name}.tmp")
        return try {
            val ok = temp.outputStream().buffered().use { out ->
                working.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (!ok) {
                temp.delete()
                return null
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            if (target.exists() && target.length() > 0L) target else null
        } catch (_: Throwable) {
            temp.delete()
            null
        } finally {
            if (!working.isRecycled) working.recycle()
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, source: File): Bitmap {
        val orientation = try {
            ExifInterface(source.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Throwable) {
            bitmap
        }
    }

    fun deleteThumbnail(context: Context, source: File) {
        runCatching {
            val target = thumbnailFile(context, source)
            if (target.exists()) target.delete()
        }
    }
}
