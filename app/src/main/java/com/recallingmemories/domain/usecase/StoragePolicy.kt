package com.recallingmemories.domain.usecase

import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/** 存储占用统计与安全清理的纯逻辑（不依赖 Android，可 JVM 单测）。 */
data class StorageBreakdown(
    val attachmentsBytes: Long = 0L,
    val thumbnailsBytes: Long = 0L,
    val exportsBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val otherBytes: Long = 0L
) {
    val totalBytes: Long
        get() = attachmentsBytes + thumbnailsBytes + exportsBytes + cacheBytes + otherBytes
}

object StoragePolicy {

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val units = arrayOf("KB", "MB", "GB")
        var value = safe.toDouble() / 1024.0
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        val text = if (value >= 100.0) {
            value.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
        return "$text ${units[index]}"
    }

    /** 递归统计目录/文件字节数；不存在或读取失败返回 0。 */
    fun sizeOf(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length().coerceAtLeast(0L)
        val children = file.listFiles() ?: return 0L
        var total = 0L
        for (child in children) {
            total += sizeOf(child)
        }
        return total
    }

    /**
     * 清空目录内容但保留目录本身，返回释放的字节数；目录不存在或不是目录时返回 0。
     * 只应传入缓存/导出等可重新生成的安全目录，绝不能传入附件目录。
     */
    fun clearDirectoryContents(dir: File?): Long {
        if (dir == null || !dir.isDirectory) return 0L
        val children = dir.listFiles() ?: return 0L
        var freed = 0L
        for (child in children) {
            freed += sizeOf(child)
            child.deleteRecursively()
        }
        if (!dir.exists()) dir.mkdirs()
        return freed
    }
}