package com.recallingmemories.ui.settings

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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudSyncSettingsScreen(
    onBackClick: () -> Unit = {},
    viewModel: CloudSyncSettingsViewModel = hiltViewModel()
) {
    val cloudSyncService = viewModel.cloudSyncService
    var syncEnabled by remember { mutableStateOf(cloudSyncService.isEnabled) }
    var includeMedia by remember { mutableStateOf(cloudSyncService.includeMedia) }
    var showRevokeDialog by remember { mutableStateOf(false) }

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

            // 数据管理 Section
            SectionHeader(title = "数据管理")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "立即同步", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "功能开发中，敬请期待",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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