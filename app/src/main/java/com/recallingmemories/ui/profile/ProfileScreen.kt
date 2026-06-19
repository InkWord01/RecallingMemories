package com.recallingmemories.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.recallingmemories.service.CloudSyncService
import com.recallingmemories.service.EasterEggService
import com.recallingmemories.service.WeChatService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onAboutClick: () -> Unit = {},
    onNotificationSettingsClick: () -> Unit = {},
    onPeopleManagementClick: () -> Unit = {},
    onCloudSyncClick: () -> Unit = {},
    onExportClick: () -> Unit = {},
    onOnThisDayClick: () -> Unit = {},
    onUserManualClick: () -> Unit = {},
    onHelpCenterClick: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    onTermsOfServiceClick: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("我的") })
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // 回忆 Section
            SectionHeader(title = "回忆")
            ProfileMenuItem(
                icon = Icons.Default.DateRange,
                title = "那年今日",
                onClick = onOnThisDayClick
            )

            // 账号 Section
            SectionHeader(title = "账号")
            ProfileMenuItem(
                icon = Icons.Default.Person,
                title = "微信登录",
                subtitle = "未安装",
                onClick = { /* TODO: WeChat login */ }
            )

            // 偏好 Section
            SectionHeader(title = "偏好")
            ProfileMenuItem(
                icon = Icons.Default.List,
                title = "通知与推送",
                onClick = onNotificationSettingsClick
            )
            ProfileMenuItem(
                icon = Icons.Default.Person,
                title = "人物管理",
                onClick = onPeopleManagementClick
            )

            // 数据 Section
            SectionHeader(title = "数据")
            ProfileMenuItem(
                icon = Icons.Default.LocationOn,
                title = "云同步设置",
                onClick = onCloudSyncClick
            )
            ProfileMenuItem(
                icon = Icons.Default.List,
                title = "数据导出",
                onClick = onExportClick
            )

            // 关于 Section
            SectionHeader(title = "关于")
            ProfileMenuItem(
                icon = Icons.Default.List,
                title = "操作手册",
                onClick = onUserManualClick
            )
            ProfileMenuItem(
                icon = Icons.Default.List,
                title = "帮助中心",
                onClick = onHelpCenterClick
            )
            ProfileMenuItem(
                icon = Icons.Default.List,
                title = "隐私协议",
                onClick = onPrivacyPolicyClick
            )
            ProfileMenuItem(
                icon = Icons.Default.List,
                title = "用户协议",
                onClick = onTermsOfServiceClick
            )
            ProfileMenuItem(
                icon = Icons.Default.Star,
                title = "关于拾忆",
                onClick = onAboutClick
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "版本",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "0.1.0 (1)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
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
private fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    )
}
