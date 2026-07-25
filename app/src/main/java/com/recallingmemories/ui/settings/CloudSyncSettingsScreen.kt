package com.recallingmemories.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudSyncSettingsScreen(
    onBackClick: () -> Unit = {},
    viewModel: CloudSyncSettingsViewModel = hiltViewModel()
) {
    val cloudSyncService = viewModel.cloudSyncService
    val backupBusy by viewModel.backupBusy.collectAsState()
    var syncEnabled by remember { mutableStateOf(cloudSyncService.isEnabled) }
    var includeMedia by remember { mutableStateOf(cloudSyncService.includeMedia) }
    var showRevokeDialog by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    // 备份文件选择器（恢复用）
    val restorePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showRestoreConfirm = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("云同步设置") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // 开发中提示：云同步尚未实装，避免用户误以为数据已上云
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .background(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⏳",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "云同步功能正在开发中，当前开启仅保存偏好设置，暂不会实际上传数据。请以本地备份为准。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 同步状态 Section
            SectionHeader(title = "同步状态")
            SettingToggleItem(
                title = "启用云同步",
                subtitle = "开启后自动同步记忆到云端",
                checked = syncEnabled,
                onCheckedChange = {
                    syncEnabled = it
                    cloudSyncService.setEnabled(it)
                    if (it && !cloudSyncService.hasAgreed) {
                        cloudSyncService.recordAgreement()
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 同步选项 Section
            SectionHeader(title = "同步选项")
            SettingToggleItem(
                title = "包含媒体文件",
                subtitle = "同步照片、视频等媒体文件（消耗更多流量）",
                checked = includeMedia,
                onCheckedChange = {
                    includeMedia = it
                    cloudSyncService.setIncludeMedia(it)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 数据管理 Section：本地完整备份/恢复（云同步尚未实装，以此作为数据安全核心）
            SectionHeader(title = "数据管理")
            // 备份
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !backupBusy) {
                        viewModel.exportBackup { path ->
                            if (path != null) {
                                // 通过系统分享面板把 zip 发出去（可存到网盘/文件等）
                                runCatching {
                                    val file = java.io.File(path)
                                    val uri = androidx.core.content.FileProvider.getUriForFile(
                                        context, "${context.packageName}.fileprovider", file
                                    )
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "application/zip"
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(intent, "分享备份文件"))
                                }
                            } else {
                                toastMsg = "备份失败，请重试"
                            }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "备份全部数据", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "导出数据库与附件为 zip，可保存到网盘或文件",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (backupBusy) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.height(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )
            // 恢复
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !backupBusy) { restorePicker.launch("*/*") }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "从备份恢复", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "选择备份 zip 恢复，将覆盖当前数据并重启应用",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 隐私说明 Section
            SectionHeader(title = "隐私说明")
            Text(
                text = "您的数据将加密存储在安全的云服务器上。我们不会将您的数据用于广告或其他商业用途。您可以随时撤销同步授权并删除云端数据。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 撤销授权
            SectionHeader(title = "授权管理")
            TextButton(
                onClick = { showRevokeDialog = true },
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "撤销云同步授权",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showRevokeDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeDialog = false },
            title = { Text("撤销授权") },
            text = {
                Text("撤销授权后，云端数据将被删除，且同步功能将被关闭。此操作不可逆。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        cloudSyncService.revokeAgreement()
                        syncEnabled = false
                        showRevokeDialog = false
                    }
                ) {
                    Text("确认撤销", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // 恢复确认：覆盖当前数据并重启
    if (showRestoreConfirm) {
        pendingRestoreUri?.let { uri ->
            AlertDialog(
                onDismissRequest = {
                    showRestoreConfirm = false
                    pendingRestoreUri = null
                },
                title = { Text("从备份恢复") },
                text = { Text("恢复将覆盖当前所有记忆与附件，且应用会立即重启以应用备份。确定继续吗？") },
                confirmButton = {
                    TextButton(onClick = {
                        showRestoreConfirm = false
                        viewModel.restoreBackup(uri) { ok ->
                            if (ok) {
                                // 重启应用以触发 App.onCreate 中的待恢复替换。
                                android.os.Process.killProcess(android.os.Process.myPid())
                            } else {
                                toastMsg = "恢复失败，请检查备份文件"
                                pendingRestoreUri = null
                            }
                        }
                    }) {
                        Text("恢复并重启", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showRestoreConfirm = false
                        pendingRestoreUri = null
                    }) {
                        Text("取消")
                    }
                }
            )
        }
    }

    toastMsg?.let { msg ->
        LaunchedEffect(msg) {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            toastMsg = null
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun SettingToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    )
}