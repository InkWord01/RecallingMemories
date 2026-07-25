package com.recallingmemories.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 展示长文本（隐私协议 / 用户协议 / 帮助中心 等）的通用页。
 * 替代原来的空 PlaceholderScreen，提供真实可读内容。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalTextScreen(
    title: String,
    paragraphs: List<String>,
    onBackClick: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            paragraphs.forEachIndexed { index, paragraph ->
                if (paragraph.startsWith("# ")) {
                    Text(
                        text = paragraph.removePrefix("# "),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                    )
                }
                if (index < paragraphs.lastIndex) {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

object LegalContent {

    val privacyPolicy: List<String> = listOf(
        "# 拾忆 隐私协议",
        "更新日期：2026年6月19日",
        "拾忆（以下简称「本应用」）非常重视您的隐私。本协议说明本应用如何收集、使用与保护您的信息。",
        "# 我们收集的信息",
        "本应用以「本地优先」为原则：您记录的文字、照片、语音、位置、心情、标签等记忆内容默认仅存储在您的设备本地，不上传至任何服务器。",
        "在您主动授权后，本应用可能访问以下能力以完善记录：位置（用于标记地点）、相机/麦克风（用于拍照与语音）、通讯录（用于关联人物）、媒体文件（用于添加照片）。这些数据同样保存在本地。",
        "# 云同步",
        "云同步功能当前仍在开发中。未来上线时，同步将经过加密传输，且您可随时在「云同步设置」中关闭或撤销授权并删除云端数据。",
        "# 通知",
        "「那年今日」提醒为本地定时通知，仅在您的设备上触发，不涉及服务端推送。",
        "# 信息安全",
        "本应用不会将您的记忆内容用于广告或任何商业用途，也不会出售给第三方。",
        "# 联系我们",
        "如对本协议有任何疑问，可通过应用内「帮助中心」的反馈渠道与我们联系。"
    )

    val termsOfService: List<String> = listOf(
        "# 拾忆 用户协议",
        "更新日期：2026年6月19日",
        "欢迎使用拾忆。使用本应用即表示您同意以下条款。",
        "# 服务内容",
        "本应用为您提供轻量级的「此刻」记忆记录与管理能力，包括文字、媒体、人物、标签、心情、时间与位置，以及时间线、搜索、地图、那年今日等功能。",
        "# 使用规范",
        "您应合法、合理地使用本应用，不得利用本应用存储或传播违法、侵权内容。因您记录内容产生的责任由您自行承担。",
        "# 知识产权",
        "本应用的软件、界面、图标等知识产权归开发者所有；您记录的内容归您本人所有。",
        "# 免责声明",
        "本应用按「现状」提供。因设备故障、系统升级、误操作等导致的数据丢失，开发者不承担赔偿责任，建议您定期通过「导出」功能备份重要记忆。",
        "# 协议变更",
        "本协议可能随版本更新而调整，更新后继续使用即视为您接受新版协议。"
    )

    val helpCenter: List<String> = listOf(
        "# 帮助中心",
        "# 如何记录一条记忆",
        "点击底部「记录」标签，输入此刻的想法，可选择添加照片、语音、位置、标签与心情，完成后点击「保存此刻」。",
        "# 如何查找过去的记忆",
        "在「时间线」中按月份浏览，或点击右上角搜索图标按关键词、地点、心情检索。",
        "# 如何分享记忆",
        "在记忆详情页点击分享，生成卡片后通过系统分享面板发送到微信、相册或其它应用。",
        "# 数据备份",
        "在「我的 - 导出」中可将记忆导出为文件保存，建议定期备份以防数据丢失。",
        "# 那年今日",
        "应用每天会检查历史记忆，若今天与某条记忆的月日相同，将收到本地提醒。",
        "# 反馈",
        "如遇问题或有建议，请通过应用商店评论或开发者邮箱反馈。"
    )
}
