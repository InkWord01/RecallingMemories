package com.recallingmemories.domain.model

/** WebDAV 连接配置（password 仅在内存中使用，持久化时经 Android Keystore 加密）。 */
data class WebDavConfig(
    val serverUrl: String,
    val username: String,
    val password: String,
    val remoteFileName: String = WebDavConfig.DEFAULT_REMOTE_FILE
) {
    companion object {
        const val DEFAULT_REMOTE_FILE = "recallingmemories-backup.zip"
    }
}

/** WebDAV 请求结果。 */
sealed interface WebDavResult {
    data class Success(val bytes: Long? = null) : WebDavResult
    data class Error(val message: String, val httpCode: Int? = null) : WebDavResult
}

/** 云同步界面操作结果。 */
sealed interface CloudSyncResult {
    data class Success(val message: String) : CloudSyncResult
    data class Error(val message: String) : CloudSyncResult
}

/** 从云端下载并解密检查后的恢复候选。 */
sealed interface CloudDownloadOutcome {
    data class Ready(val filePath: String, val preview: BackupPreviewData) : CloudDownloadOutcome
    data class Error(val message: String) : CloudDownloadOutcome
}

/** 备份预览的轻量模型，避免 domain 层依赖 service 包。 */
data class BackupPreviewData(
    val createdAt: Long,
    val appVersionName: String,
    val appVersionCode: Long,
    val memoryCount: Int?,
    val attachmentCount: Int,
    val attachmentTotalBytes: Long,
    val dbSizeBytes: Long,
    val encrypted: Boolean
)
