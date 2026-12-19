package com.recallingmemories.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.domain.model.CloudDownloadOutcome
import com.recallingmemories.domain.model.CloudSyncResult
import com.recallingmemories.domain.usecase.CloudSyncPolicy
import com.recallingmemories.service.BackupInspection
import com.recallingmemories.service.BackupService
import com.recallingmemories.service.CloudSyncManager
import com.recallingmemories.service.CloudSyncService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CloudSyncSettingsViewModel @Inject constructor(
    val cloudSyncService: CloudSyncService,
    private val backupService: BackupService,
    private val cloudSyncManager: CloudSyncManager
) : ViewModel() {

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    /**
     * 导出完整备份，返回 zip 路径（供 UI 分享/保存）；失败返回 null。
     * @param password 非空时导出加密备份。
     */
    fun exportBackup(password: String? = null, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val path = backupService.exportBackup(password)
            _backupBusy.value = false
            onResult(path)
        }
    }

    /**
     * 恢复前检查备份：普通备份直接返回摘要；加密备份未提供口令时返回需输入口令；
     * 提供口令后会先解密并校验文件完整性再返回摘要。
     */
    fun inspectBackup(uri: Uri, password: String? = null, onResult: (BackupInspection) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = backupService.inspectBackup(uri, password)
            _backupBusy.value = false
            onResult(result)
        }
    }

    /**
     * 从 zip 恢复。成功后需重启应用（App.onCreate 检测待恢复标记并替换 DB/附件）。
     * @param password 加密备份的口令；普通备份为空。
     */
    fun restoreBackup(uri: Uri, password: String? = null, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val ok = backupService.restoreBackup(uri, password)
            _backupBusy.value = false
            onResult(ok)
        }
    }

    /** 保存 WebDAV 配置；password 留空时沿用本机已加密保存的密码。成功返回 null，否则返回错误文案。 */
    fun saveWebDavConfig(url: String, username: String, password: String, onResult: (String?) -> Unit) {
        val effectivePassword = password.ifBlank {
            cloudSyncService.loadWebDavConfig()?.takeIf {
                it.serverUrl == url.trim() && it.username == username.trim()
            }?.password.orEmpty()
        }
        CloudSyncPolicy.validateCredentials(url, username, effectivePassword)?.let {
            onResult(it)
            return
        }
        if (cloudSyncService.saveWebDavConfig(url, username, effectivePassword)) {
            onResult(null)
        } else {
            onResult("凭据加密保存失败，请重试")
        }
    }

    fun clearWebDavConfig() {
        cloudSyncService.clearWebDavConfig()
        cloudSyncManager.clearCache()
    }

    fun testWebDavConnection(url: String, username: String, password: String, onResult: (CloudSyncResult) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = cloudSyncManager.testConnection(url, username, password)
            _backupBusy.value = false
            onResult(result)
        }
    }

    fun uploadCloudBackup(passphrase: String, onResult: (CloudSyncResult) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = cloudSyncManager.uploadBackup(passphrase)
            _backupBusy.value = false
            onResult(result)
        }
    }

    fun downloadCloudBackup(passphrase: String, onResult: (CloudDownloadOutcome) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = cloudSyncManager.downloadBackupForRestore(passphrase)
            _backupBusy.value = false
            onResult(result)
        }
    }

    fun restoreCloudBackup(passphrase: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val ok = cloudSyncManager.restoreDownloadedBackup(passphrase)
            _backupBusy.value = false
            onResult(ok)
        }
    }
}
