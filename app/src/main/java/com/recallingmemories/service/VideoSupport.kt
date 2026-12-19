package com.recallingmemories.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** 视频时长读取、缩略图生成与系统播放器打开，所有耗时操作由调用方放在 IO 线程。 */
object VideoSupport {

    fun readDurationMs(file: File): Long {
        if (!file.exists() || file.length() <= 0L) return 0L
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** 生成并缓存视频首帧缩略图；已存在直接复用，失败返回 null。 */
    fun ensureThumbnail(context: Context, file: File, key: String): File? {
        if (!file.exists() || file.length() <= 0L) return null
        val safeKey = key.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { file.nameWithoutExtension.ifBlank { "video" } }
        val dir = File(context.filesDir, "video_thumbnails").apply { mkdirs() }
        val target = File(dir, "v_${safeKey}.jpg")
        if (target.exists() && target.length() > 0L) return target

        val retriever = MediaMetadataRetriever()
        var frame: Bitmap? = null
        val temp = File(dir, "v_${safeKey}.tmp.jpg")
        return try {
            retriever.setDataSource(file.absolutePath)
            frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame == null) return null
            // 缩略图限制在 640px 宽以内，避免大视频首帧占内存。
            val scaled = if (frame.width > 640) {
                val h = (frame.height * 640f / frame.width).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(frame, 640, h, true)
            } else {
                frame
            }
            temp.outputStream().buffered().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            }
            if (scaled !== frame) scaled.recycle()
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target
        } catch (_: Throwable) {
            temp.delete()
            null
        } finally {
            frame?.takeIf { !it.isRecycled }?.recycle()
            runCatching { retriever.release() }
        }
    }

    /** 用系统播放器打开内部附件目录中的视频，返回是否成功拉起。 */
    fun openWithSystemPlayer(context: Context, file: File): Boolean {
        if (!file.exists() || file.length() <= 0L) return false
        return try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
