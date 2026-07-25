package com.recallingmemories.service

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 本地完整备份/恢复：把 Room 数据库文件 + Attachments 目录打包为 zip，反之恢复。
 *
 * 真正的远程云同步（WebDAV/对象存储）需服务端配置与加密/冲突处理，暂未实现；
 * 这里提供可离线、可验证的完整数据备份，作为数据安全的核心能力。
 *
 * 恢复策略：Room 在 App 进程内常驻连接，无法热替换 .db 文件，故采用「待恢复」标记 +
 * 重启应用：恢复时把 zip 解压到 pending 目录并设标记，App.onCreate 在打开 DB 前检测标记、
 * 替换 DB 文件与附件、清标记，随后正常启动。
 */
@Singleton
class BackupService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val PREFS = "recalling_memories_prefs"
        private const val KEY_PENDING_RESTORE = "pending_restore_path"
        private const val DB_NAME = "recalling_memories.db"
        private const val BACKUP_DIR = "backups"
        private const val PENDING_DIR = "restore_pending"
    }

    /** 导出完整备份（DB + 附件）为 zip，返回文件路径；失败返回 null。 */
    suspend fun exportBackup(): String? = withContext(Dispatchers.IO) {
        try {
            // 写到 cacheDir：file_paths.xml 已声明 cache-path，便于 FileProvider 分享。
            val dir = File(context.cacheDir, BACKUP_DIR).apply { mkdirs() }
            val fileName = "拾忆备份_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())}.zip"
            val zipFile = File(dir, fileName)
            ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
                // 1) 数据库文件（.db / .db-wal / .db-shm）
                val dbFile = context.getDatabasePath(DB_NAME)
                listOf("$DB_NAME", "$DB_NAME-wal", "$DB_NAME-shm").forEach { name ->
                    val f = File(dbFile.parentFile, name)
                    if (f.exists()) addFileToZip(zos, f, "db/$name")
                }
                // 2) 附件目录
                val attachmentsDir = AttachmentStore.getRootDir()
                if (attachmentsDir.exists()) {
                    attachmentsDir.listFiles()?.forEach { f ->
                        if (f.isFile) addFileToZip(zos, f, "attachments/${f.name}")
                    }
                }
            }
            zipFile.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 从 zip Uri 恢复：解压到 pending 目录并设标记，随后由调用方重启应用，
     * App.onCreate 检测标记后真正替换 DB/附件。
     */
    suspend fun restoreBackup(zipUri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val pendingDir = File(context.filesDir, PENDING_DIR).apply { deleteRecursively(); mkdirs() }
            context.contentResolver.openInputStream(zipUri).use { input ->
                if (input == null) return@withContext false
                ZipInputStream(input.buffered()).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val target = File(pendingDir, entry.name)
                        // 防 zip 路径穿越：确保目标在 pendingDir 内。
                        if (!target.canonicalPath.startsWith(pendingDir.canonicalPath)) {
                            zis.closeEntry(); entry = zis.nextEntry; continue
                        }
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            target.outputStream().buffered().use { zis.copyTo(it) }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            // 标记待恢复，App 下次启动时执行替换。
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_PENDING_RESTORE, pendingDir.absolutePath).apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * App.onCreate 早期调用：若存在待恢复标记，替换 DB 文件与附件，清标记。
     * 此时 Room 尚未打开，可安全替换 .db 文件。
     * @return true 表示执行了恢复（建议重启后继续）。
     */
    fun applyPendingRestoreIfAny(): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pendingPath = prefs.getString(KEY_PENDING_RESTORE, null) ?: return false
        val pendingDir = File(pendingPath)
        try {
            // 替换 DB 文件
            val dbFile = context.getDatabasePath(DB_NAME)
            val dbPendingDir = File(pendingDir, "db")
            if (dbPendingDir.exists()) {
                dbFile.parentFile?.mkdirs()
                listOf("$DB_NAME-wal", "$DB_NAME-shm", DB_NAME).forEach { name ->
                    val src = File(dbPendingDir, name)
                    val dst = File(dbFile.parentFile, name)
                    if (src.exists()) {
                        dst.delete()
                        src.copyTo(dst, overwrite = true)
                    } else {
                        dst.delete()
                    }
                }
            }
            // 替换附件目录
            val attachmentsDir = AttachmentStore.getRootDir()
            val attPendingDir = File(pendingDir, "attachments")
            if (attPendingDir.exists()) {
                attachmentsDir.deleteRecursively()
                attachmentsDir.mkdirs()
                attPendingDir.listFiles()?.forEach { f ->
                    if (f.isFile) f.copyTo(File(attachmentsDir, f.name), overwrite = true)
                }
            }
        } catch (e: Exception) {
            // 失败也清标记，避免反复尝试
        } finally {
            prefs.edit().remove(KEY_PENDING_RESTORE).apply()
            File(pendingPath).deleteRecursively()
        }
        return true
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        zos.putNextEntry(ZipEntry(entryName))
        file.inputStream().buffered().use { it.copyTo(zos) }
        zos.closeEntry()
    }
}
