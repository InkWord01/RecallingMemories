package com.recallingmemories.service

import android.content.Context
import com.recallingmemories.domain.model.BackupPreviewData
import com.recallingmemories.domain.model.CloudDownloadOutcome
import com.recallingmemories.domain.model.CloudSyncResult
import com.recallingmemories.domain.model.WebDavConfig
import com.recallingmemories.domain.model.WebDavResult
import com.recallingmemories.domain.usecase.CloudSyncPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 云同步编排：所有网络请求统一在此检查开关。
 * 关闭云同步时绝不会调用 WebDavClient；上传前用同步口令在本地完成 AES-256-GCM 加密，
 * 口令与明文数据库均不写入服务器，也不落盘保存。
 */
@Singleton
class CloudSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cloudSyncService: CloudSyncService,
    private val backupService: BackupService,
    private val webDavClient: WebDavClient
) {
    private val cloudDir: File
        get() = File(context.cacheDir, "cloud_sync").apply { mkdirs() }

    fun hasConfig(): Boolean = cloudSyncService.loadWebDavConfig() != null

    /** 测试尚未保存的配置；password 为空时沿用已保存的应用密码。 */
    suspend fun testConnection(url: String, username: String, password: String): CloudSyncResult {
        networkGate()?.let { return it }
        val effectivePassword = password.ifBlank {
            if (url.trim() == cloudSyncService.serverUrl && username.trim() == cloudSyncService.username) {
                cloudSyncService.loadWebDavConfig()?.password.orEmpty()
            } else {
                ""
            }
        }
        CloudSyncPolicy.validateCredentials(url, username, effectivePassword)?.let {
            return CloudSyncResult.Error(it)
        }
        return when (val result = webDavClient.testConnection(WebDavConfig(url.trim(), username.trim(), effectivePassword))) {
            is WebDavResult.Success -> CloudSyncResult.Success("WebDAV 连接成功")
            is WebDavResult.Error -> CloudSyncResult.Error(result.message)
        }
    }

    suspend fun uploadBackup(passphrase: String): CloudSyncResult {
        if (!cloudSyncService.isEnabled) {
            return CloudSyncResult.Error("云同步已关闭，未发起任何网络请求")
        }
        if (!cloudSyncService.hasAgreed) return CloudSyncResult.Error("请先开启云同步以同意同步说明")
        val config = cloudSyncService.loadWebDavConfig()
            ?: return CloudSyncResult.Error("请先配置 WebDAV 地址、账号和应用密码")
        CloudSyncPolicy.validateSyncPassphrase(passphrase)?.let { return CloudSyncResult.Error(it) }
        val path = backupService.exportBackup(
            password = passphrase,
            includeAttachments = cloudSyncService.includeMedia
        ) ?: return CloudSyncResult.Error("本地备份生成失败，请检查存储空间后重试")
        val file = File(path)
        return try {
            when (val result = webDavClient.upload(config, file)) {
                is WebDavResult.Success -> CloudSyncResult.Success(
                    "已上传端到端加密备份（${formatBytes(result.bytes ?: file.length())}）"
                )
                is WebDavResult.Error -> CloudSyncResult.Error(result.message)
            }
        } finally {
            file.delete()
        }
    }

    suspend fun downloadBackupForRestore(passphrase: String): CloudDownloadOutcome {
        if (!cloudSyncService.isEnabled) {
            return CloudDownloadOutcome.Error("云同步已关闭，未发起任何网络请求")
        }
        if (!cloudSyncService.hasAgreed) return CloudDownloadOutcome.Error("请先开启云同步以同意同步说明")
        val config = cloudSyncService.loadWebDavConfig()
            ?: return CloudDownloadOutcome.Error("请先配置 WebDAV 地址、账号和应用密码")
        CloudSyncPolicy.validateSyncPassphrase(passphrase)?.let { return CloudDownloadOutcome.Error(it) }
        val target = File(cloudDir, WebDavConfig.DEFAULT_REMOTE_FILE)
        when (val result = webDavClient.download(config, target)) {
            is WebDavResult.Error -> return CloudDownloadOutcome.Error(result.message)
            is WebDavResult.Success -> Unit
        }
        return when (val inspection = backupService.inspectBackupFile(target, passphrase)) {
            is BackupInspection.Ready -> {
                val p = inspection.preview
                CloudDownloadOutcome.Ready(
                    target.absolutePath,
                    BackupPreviewData(
                        createdAt = p.createdAt,
                        appVersionName = p.appVersionName,
                        appVersionCode = p.appVersionCode,
                        memoryCount = p.memoryCount,
                        attachmentCount = p.attachmentCount,
                        attachmentTotalBytes = p.attachmentTotalBytes,
                        dbSizeBytes = p.dbSizeBytes,
                        encrypted = p.encrypted
                    )
                )
            }
            BackupInspection.PasswordRequired,
            is BackupInspection.Error -> {
                target.delete()
                CloudDownloadOutcome.Error("同步口令不正确，或云端备份已损坏")
            }
        }
    }

    suspend fun restoreDownloadedBackup(passphrase: String): Boolean {
        val target = File(cloudDir, WebDavConfig.DEFAULT_REMOTE_FILE)
        if (!target.exists()) return false
        val ok = backupService.restoreBackupFromFile(target, passphrase)
        target.delete()
        return ok
    }

    fun clearCache() {
        cloudDir.listFiles()?.forEach { it.delete() }
    }

    private fun networkGate(): CloudSyncResult? {
        if (!cloudSyncService.isEnabled) return CloudSyncResult.Error("云同步已关闭，未发起任何网络请求")
        if (!cloudSyncService.hasAgreed) return CloudSyncResult.Error("请先开启云同步以同意同步说明")
        return null
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024 -> String.format(Locale.CHINA, "%.1f MB", bytes / (1024.0 * 1024))
        bytes >= 1024L -> String.format(Locale.CHINA, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
