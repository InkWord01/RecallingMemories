package com.recallingmemories.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.service.BackupService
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
    private val backupService: BackupService
) : ViewModel() {

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    /** 导出完整备份，返回 zip 路径（供 UI 分享/保存）；失败返回 null。 */
    fun exportBackup(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val path = backupService.exportBackup()
            _backupBusy.value = false
            onResult(path)
        }
    }

    /**
     * 从 zip 恢复。成功后需重启应用（App.onCreate 检测待恢复标记并替换 DB/附件）。
     */
    fun restoreBackup(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _backupBusy.value = true
            val ok = backupService.restoreBackup(uri)
            _backupBusy.value = false
            onResult(ok)
        }
    }
}
