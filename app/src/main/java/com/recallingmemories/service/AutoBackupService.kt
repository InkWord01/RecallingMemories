package com.recallingmemories.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.recallingmemories.domain.usecase.AutoBackupPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class AutoBackupOutcome(
    val success: Boolean,
    val message: String,
    val retryable: Boolean = false
)

/**
 * 自动备份到用户通过 SAF 选择的文件夹：
 * 复用 BackupService 导出完整加密备份，写入所选目录并只保留最近 7 份自动备份。
 * 备份口令使用 Android Keystore 加密保存在本机（不落明文），恢复时需由用户手动输入。
 */
@Singleton
class AutoBackupService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupService: BackupService
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val mutex = Mutex()

    companion object {
        private const val PREFS_NAME = "auto_backup_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_TREE_URI = "tree_uri"
        private const val KEY_FOLDER_LABEL = "folder_label"
        private const val KEY_PASSWORD_ENC = "password_enc"
        private const val KEY_LAST_BACKUP_AT = "last_backup_at"
        private const val KEY_LAST_MESSAGE = "last_message"
        private const val KEY_LAST_SUCCESS = "last_success"
    }

    val isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)

    val treeUriString: String?
        get() = prefs.getString(KEY_TREE_URI, null)?.takeIf { it.isNotBlank() }

    val folderLabel: String
        get() = prefs.getString(KEY_FOLDER_LABEL, "").orEmpty()

    val hasFolder: Boolean
        get() = treeUriString != null

    val hasPassword: Boolean
        get() = !prefs.getString(KEY_PASSWORD_ENC, null).isNullOrBlank() && storedPassword() != null

    val lastBackupAt: Long
        get() = prefs.getLong(KEY_LAST_BACKUP_AT, 0L)

    val lastMessage: String
        get() = prefs.getString(KEY_LAST_MESSAGE, "").orEmpty()

    val lastSuccess: Boolean
        get() = prefs.getBoolean(KEY_LAST_SUCCESS, false)

    val isConfigured: Boolean
        get() = hasFolder && hasPassword

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun savePassword(password: String): Boolean {
        val encrypted = DeviceSecretCipher.encrypt(password) ?: return false
        return prefs.edit().putString(KEY_PASSWORD_ENC, encrypted).commit()
    }

    /** 保存用户通过系统文件夹选择器选中的目录，并持久化读写授权。 */
    fun saveFolder(uri: Uri, label: String): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        }.getOrDefault(false)
        if (!persisted) return false
        val display = label.trim().ifBlank {
            DocumentsContract.getTreeDocumentId(uri).substringAfter(':').ifBlank { "已选择的文件夹" }
        }
        return prefs.edit()
            .putString(KEY_TREE_URI, uri.toString())
            .putString(KEY_FOLDER_LABEL, display)
            .commit()
    }

    fun clearConfig() {
        prefs.edit().clear().apply()
    }

    fun storedPassword(): String? = DeviceSecretCipher.decrypt(prefs.getString(KEY_PASSWORD_ENC, null))

    /** 执行一次自动/手动备份；同一时间仅允许一个任务运行。 */
    suspend fun backupNow(): AutoBackupOutcome = mutex.withLock {
        val treeString = treeUriString
        val password = storedPassword()
        if (treeString == null || !hasFolder) {
            return@withLock recordFailure("请先选择自动备份文件夹")
        }
        if (password.isNullOrBlank()) {
            return@withLock recordFailure("自动备份口令已失效，请重新设置")
        }
        val now = System.currentTimeMillis()
        var exportedPath: String? = null
        return@withLock withContext(Dispatchers.IO) {
            try {
                val path = backupService.exportBackup(password = password, includeAttachments = true)
                    ?: throw IOException("导出本地备份失败")
                exportedPath = path
                val source = File(path)
                if (!source.exists() || source.length() <= 0L) {
                    throw IOException("导出的备份文件为空")
                }
                val treeUri = Uri.parse(treeString)
                val resolver = context.contentResolver
                val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentDocumentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val fileName = AutoBackupPolicy.buildFileName(now)
                val created = DocumentsContract.createDocument(
                    resolver,
                    parentDocumentUri,
                    "application/zip",
                    fileName
                ) ?: throw IOException("无法在所选文件夹创建备份文件")
                try {
                    resolver.openOutputStream(created, "w")?.use { output ->
                        source.inputStream().buffered().use { input -> input.copyTo(output) }
                    } ?: throw IOException("无法写入所选文件夹")
                } catch (e: Exception) {
                    runCatching { DocumentsContract.deleteDocument(resolver, created) }
                    throw e
                }
                pruneOldBackups(treeUri, parentDocId)
                val message = "已备份 ${formatSize(source.length())} 至 ${folderLabel.ifBlank { "所选文件夹" }}（保留最近 ${AutoBackupPolicy.DEFAULT_KEEP_COUNT} 份）"
                recordSuccess(now, message)
                AutoBackupOutcome(true, message)
            } catch (e: SecurityException) {
                recordFailure("文件夹访问权限已失效，请重新选择备份文件夹").copy(retryable = false)
            } catch (e: IOException) {
                recordFailure(friendlyMessage(e)).copy(retryable = true)
            } catch (e: Exception) {
                recordFailure("自动备份失败，请稍后重试").copy(retryable = true)
            } finally {
                exportedPath?.let { runCatching { File(it).delete() } }
            }
        }
    }

    private fun pruneOldBackups(treeUri: Uri, parentDocId: String) {
        runCatching {
            val resolver = context.contentResolver
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )
            val idByName = mutableMapOf<String, String>()
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    idByName[name] = id
                }
            }
            AutoBackupPolicy.obsoleteNames(idByName.keys.toList()).forEach { name ->
                idByName[name]?.let { docId ->
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    runCatching { DocumentsContract.deleteDocument(resolver, docUri) }
                }
            }
        }
    }

    private fun friendlyMessage(e: IOException): String {
        val raw = e.message.orEmpty()
        return when {
            raw.contains("空间", ignoreCase = true) || raw.contains("No space", ignoreCase = true) ->
                "设备或网盘空间不足，自动备份失败"
            raw.contains("导出本地备份失败") -> "导出本地备份失败，请检查存储空间"
            raw.isNotBlank() -> raw
            else -> "写入备份文件夹失败，请检查文件夹是否可写"
        }
    }

    private fun recordSuccess(timestamp: Long, message: String): AutoBackupOutcome {
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_AT, timestamp)
            .putString(KEY_LAST_MESSAGE, message)
            .putBoolean(KEY_LAST_SUCCESS, true)
            .apply()
        return AutoBackupOutcome(true, message)
    }

    private fun recordFailure(message: String): AutoBackupOutcome {
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_AT, System.currentTimeMillis())
            .putString(KEY_LAST_MESSAGE, message)
            .putBoolean(KEY_LAST_SUCCESS, false)
            .apply()
        return AutoBackupOutcome(false, message)
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1024L * 1024 -> String.format(java.util.Locale.CHINA, "%.1f MB", bytes / (1024.0 * 1024))
        bytes >= 1024L -> String.format(java.util.Locale.CHINA, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}