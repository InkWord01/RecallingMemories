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
        "更新日期：2026年12月26日",
        "拾忆（以下简称「本应用」）非常重视您的隐私。本协议说明本应用如何收集、使用与保护您的信息。",
        "# 我们收集的信息",
        "本应用以「本地优先」为原则：您记录的文字、照片、语音、位置、心情、标签等记忆内容默认仅存储在您的设备本地，应用不会主动上传至任何云服务器。",
        "在您主动授权后，本应用可能访问以下能力以完善记录：位置（用于标记地点与地图展示）、照片选择器（读取您主动选择的照片）、麦克风（用于本机离线语音转文字与录音附件）、通知使用权（可选，用于读取当前正在播放的歌曲信息）。这些数据同样保存在本地。",
        "离线语音听写使用随应用安装的本地模型，在设备上完成识别，不上传录音或识别文本；背景音乐识别与歌曲推荐同样在本地完成，不读取您的通知内容，也不会上传记忆文字。",
        "# 第三方 SDK",
        "地图与定位功能由高德地图与定位 SDK（高德软件有限公司）提供。仅在您于隐私说明页或地图页主动点击同意后，应用才会初始化高德 SDK；其为了提供地图展示、当前位置与地址解析服务，可能处理设备信息、网络信息与位置信息。高德 SDK 的信息处理规则以其官方隐私政策为准。若您选择仅使用本地功能，应用不会初始化高德 SDK。",
        "# 权限说明",
        "位置权限仅在您使用记录地点或地图定位功能时申请；麦克风权限仅在离线语音听写或录音附件时申请；通知使用权为可选权限，仅在您主动点击「去开启」读取正在播放的歌曲时跳转系统设置开启；通知权限仅用于本地定时提醒。您可随时在系统设置中撤回授权。",
        "# 背景音乐与第三方音乐 App",
        "背景音乐为可选功能：您可在音乐面板手动搜索或输入歌名，也可在授权通知使用权后读取系统媒体会话中正在播放的歌曲（仅歌名、歌手、专辑、播放状态与专辑封面信息）。点击「去音乐 App 听」仅会尝试打开您已安装的网易云音乐、QQ 音乐、酷狗音乐或汽水音乐，或在未安装时仅复制歌名到剪贴板，本应用不在应用内播放完整歌曲，也不与上述平台共享您的记忆内容。",
        "# 系统备份与本地备份",
        "本应用已关闭 Android 系统自动云备份，避免记忆与附件被系统上传到设备厂商或系统云备份服务。如需备份或换机迁移，请在「我的 - 数据与备份」中使用应用内本地备份与恢复功能；也可通过系统文件夹选择器指定文件夹并开启每日自动备份，自动备份文件使用 AES-256-GCM 加密保存在所选文件夹，仅保留最近 7 份本应用生成的自动备份，备份口令经 Android Keystore 加密保存在本机。",
        "# 云同步（可选，默认关闭）",
        "云同步默认关闭，关闭时不会发起云同步相关网络请求。仅当您主动开启云同步、填写自己的 WebDAV 服务器地址与账号并点击上传或下载时，应用才会连接该 WebDAV 服务器：上传前会在本机使用您输入的同步口令对完整备份做 AES-256-GCM 端到端加密，服务器只保存密文，同步口令不会上传也不保存在本机；WebDAV 应用密码使用 Android Keystore 加密后保存在本机。您可随时关闭开关、清除配置或撤销授权，不会影响本地记忆。",
        "# 自动天气",
        "记录页的天气支持手动选择，也会在您已同意隐私说明并授权定位权限后，根据当前经纬度向天气服务 Open-Meteo（api.open-meteo.com）请求实时天气，仅发送坐标与必要网络信息，不包含您的记忆内容、账号或设备标识；未授权定位、未同意隐私说明或网络不可用时自动跳过，不会影响您手动选择天气。",
        "# 检查更新",
        "检查更新为可选联网功能：仅在您于「关于拾忆」手动点击「检查更新」，或自行开启「启动时检查更新」（默认关闭）时，应用会请求 GitHub Releases API 获取最新版本号、更新说明与下载链接；该请求不包含您的记忆内容或设备标识，也不会在应用内静默下载或安装安装包。",
        "# 通知",
        "「那年今日」、每日记录提醒与每周回顾均为本地定时通知，仅在您的设备上触发，不涉及服务端推送。",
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
        "点击底部「记录」标签，在首屏输入此刻的想法，并直接点选人物、标签、心情、天气与附件，完成后点击底部「保存此刻」。输入框支持记事本式撤销/重做，草稿会在输入时自动保存，离开页面也会立即保存；键盘弹出时「保存此刻」会贴在键盘上方，方便随时提交。",
        "# 如何 @ 提及人物",
        "在记录页输入框输入 @ 会弹出人物候选，默认展示最近使用与高频出现的前三位；继续输入姓名可筛选，点选后自动补全为 @人名。",
        "# 天气如何获取与修改",
        "在已同意隐私说明并授权定位后，进入记录页会根据当前位置自动获取本机天气；直接点选天气标签即可手动修改，点「自动获取」可重新拉取。未授权定位或网络不可用时仍可手动选择天气。",
        "# 语音转文字",
        "点击记录页编辑工具条上的麦克风即可开始离线听写，识别文字会实时显示在输入框内；底部可随时「取消」或点「完成」结束，听写结果会插入到光标位置并支持一步撤销。首次使用会自动准备本地语音模型（需数秒），听写最长 60 秒、最多 500 字，需要麦克风权限。",
        "# 背景音乐与歌曲推荐",
        "点击记录页工具条的音乐入口打开背景音乐面板：可手动搜索或输入「歌名 - 歌手」选歌；也可开启系统「通知使用权」后读取音乐 App 正在播放的歌曲并一键设为背景音乐。应用还会根据正文、标签、心情、天气与时段在本地推荐合适的歌曲。点击「去音乐 App 听」会尝试打开已安装的网易云音乐、QQ 音乐、酷狗音乐或汽水音乐，未安装时仅复制歌名；拾忆本身不播放完整歌曲。",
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
