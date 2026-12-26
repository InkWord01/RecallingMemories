package com.recallingmemories.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** 背景音乐封面本地缓存：仅保存缩小后的缩略图，文件名存入数据库，便于备份恢复。 */
object MusicArtworkCache {
    private const val DIR_NAME = "music_covers"
    private const val MAX_SIDE_PX = 192

    fun save(context: Context, bitmap: Bitmap, key: String): String? {
        return runCatching {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val maxSide = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
            val scaled = if (maxSide > MAX_SIDE_PX) {
                val scale = MAX_SIDE_PX.toFloat() / maxSide
                val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, width, height, true)
            } else {
                bitmap
            }
            val fileName = "${UUID.nameUUIDFromBytes(key.toByteArray(Charsets.UTF_8))}.jpg"
            val target = File(dir, fileName)
            val temp = File(dir, "$fileName.tmp")
            FileOutputStream(temp).use { output ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                    throw IllegalStateException("compress failed")
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            if (scaled !== bitmap) scaled.recycle()
            fileName
        }.getOrNull()
    }

    fun resolve(context: Context, artworkPath: String?): File? {
        val name = artworkPath?.trim().orEmpty()
        if (name.isEmpty()) return null
        val safeName = name.substringAfterLast('/').substringAfterLast('\\')
        if (safeName.isEmpty()) return null
        val file = File(File(context.filesDir, DIR_NAME), safeName)
        return file.takeIf { it.isFile && it.length() > 0L }
    }

    fun decode(context: Context, artworkPath: String?): Bitmap? {
        val file = resolve(context, artworkPath) ?: return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }
}