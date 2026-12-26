package com.recallingmemories.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 首次启动隐私说明与同意页：在初始化任何 SDK 之前让用户明确选择。
 */
@Composable
fun PrivacyConsentScreen(
    onAccept: () -> Boolean,
    onDeclineLocalOnly: () -> Unit
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = "欢迎使用拾忆",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "在开始记录之前，请了解以下数据说明：",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))

            ConsentSection(
                title = "本地优先存储",
                body = "您记录的文字、照片、语音、人物与标签默认保存在本机；应用不主动上传记忆内容，系统自动云备份已关闭。"
            )
            ConsentSection(
                title = "地图与定位（高德 SDK）",
                body = "只有您点击下方「同意并启用地图定位」后，应用才会初始化高德地图与定位 SDK，用于展示地图、获取当前位置与地址。记录页会在您授权定位后，用当前经纬度向 Open-Meteo 查询本地天气（仅发送坐标，不包含记忆内容），也可手动选择天气。高德 SDK 为提供上述服务可能处理设备信息、网络信息与位置信息，详见应用内《隐私协议》。"
            )
            ConsentSection(
                title = "权限与本地功能",
                body = "照片通过系统选择器读取您主动选择的文件，语音输入需要麦克风权限；您可以随时在系统设置中撤回权限。"
            )
            ConsentSection(
                title = "云同步默认关闭",
                body = "云同步默认关闭且不会自动联网。只有你开启云同步、配置自己的 WebDAV 并手动上传时，应用才会先在本机用同步口令加密备份再上传；关闭后不发起云同步网络请求，也可随时撤销授权并清除配置。"
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    if (!onAccept()) {
                        errorMessage = "启用失败，请稍后重试，或先选择仅使用本地功能。"
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("同意并启用地图定位")
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onDeclineLocalOnly,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("仅使用本地功能（不启用地图定位）")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "您可以稍后在地图页重新同意并启用地图定位。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConsentSection(title: String, body: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}