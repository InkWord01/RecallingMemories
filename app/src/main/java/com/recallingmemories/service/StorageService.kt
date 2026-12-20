package com.recallingmemories.service

import android.content.Context
import com.recallingmemories.data.db.AttachmentDao
import com.recallingmemories.domain.usecase.StorageBreakdown
import com.recallingmemories.domain.usecase.StoragePolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 本地存储占用统计与安全清理：
 * - 清理缓存只处理可重新生成的临时目录（备份/云同步/分享缓存与解密临时文件），不触碰附件与缩略图；
 * - 清理导出文件只清空 files/exports；
 * - 清理孤立缩略图仅删除数据库中已无附件引用的缩略图文件，被引用的文件绝不删除。
 */
@Singleton
class StorageService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val attachmentDao: AttachmentDao
) {
    companion object {
        private const val ATTACHMENTS_DIR = "Attachments"
        private const val THUMBNAILS_DIR = "thumbnails"
        private const val VIDEO_THUMBNAILS_DIR = "video_thumbnails"
        private const val EXPORTS_DIR = "exports"
        private val CACHE_SUBDIRS = listOf("backups", "backup_snapshot", "cloud_sync", "share_cards")
        private const val DECRYPT_TEMP_PREFIX = "backup_decrypt_"
    }

    private fun attachmentsDir() = File(context.filesDir, ATTACHMENTS_DIR)
    private fun thumbnailsDirs() = listOf(
        File(context.filesDir, THUMBNAILS_DIR),
        File(context.filesDir, VIDEO_THUMBNAILS_DIR)
    )
    private fun exportsDir() = File(context.filesDir, EXPORTS_DIR)

    private fun cacheTempDirs(): List<File> =
        CACHE_SUBDIRS.map { File(context.cacheDir, it) }

    private fun decryptTempFiles(): List<File> =
        context.cacheDir.listFiles()?.filter {
            it.isFile && it.name.startsWith(DECRYPT_TEMP_PREFIX)
        }.orEmpty()

    suspend fun scan(): StorageBreakdown = withContext(Dispatchers.IO) {
        val attachments = StoragePolicy.sizeOf(attachmentsDir())
        val thumbnails = thumbnailsDirs().sumOf { StoragePolicy.sizeOf(it) }
        val exports = StoragePolicy.sizeOf(exportsDir())
        val cache = cacheTempDirs().sumOf { StoragePolicy.sizeOf(it) } +
            decryptTempFiles().sumOf { StoragePolicy.sizeOf(it) }
        val filesTotal = StoragePolicy.sizeOf(context.filesDir)
        val filesOther = (filesTotal - attachments - thumbnails - exports).coerceAtLeast(0L)
        val databases = StoragePolicy.sizeOf(File(context.dataDir, "databases"))
        val prefs = StoragePolicy.sizeOf(File(context.dataDir, "shared_prefs"))
        StorageBreakdown(
            attachmentsBytes = attachments,
            thumbnailsBytes = thumbnails,
            exportsBytes = exports,
            cacheBytes = cache,
            otherBytes = filesOther + databases + prefs
        )
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        cacheTempDirs().forEach { dir ->
            freed += StoragePolicy.clearDirectoryContents(dir)
        }
        decryptTempFiles().forEach { file ->
            val size = StoragePolicy.sizeOf(file)
            if (file.delete()) freed += size
        }
        freed
    }

    suspend fun clearExports(): Long = withContext(Dispatchers.IO) {
        StoragePolicy.clearDirectoryContents(exportsDir())
    }

    suspend fun clearOrphanThumbnails(): Long = withContext(Dispatchers.IO) {
        val referenced = attachmentDao.getAllThumbnailPaths().mapNotNull { raw ->
            runCatching {
                if (File(raw).isAbsolute) File(raw).canonicalPath
                else AttachmentStore.resolveFile(raw).canonicalPath
            }.getOrNull()
        }.toSet()
        var freed = 0L
        for (dir in thumbnailsDirs()) {
            if (!dir.isDirectory) continue
            val files = dir.listFiles() ?: continue
            for (file in files) {
                if (!file.isFile) continue
                val canonical = runCatching { file.canonicalPath }.getOrNull() ?: continue
                if (canonical !in referenced) {
                    val size = StoragePolicy.sizeOf(file)
                    if (file.delete()) freed += size
                }
            }
        }
        freed
    }
}