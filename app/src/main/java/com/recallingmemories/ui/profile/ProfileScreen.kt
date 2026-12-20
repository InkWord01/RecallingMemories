package com.recallingmemories.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.BuildConfig
import com.recallingmemories.domain.usecase.BirthdayPerson
import com.recallingmemories.domain.usecase.BirthdayPolicy
import com.recallingmemories.ui.component.RecordHeader
import com.recallingmemories.ui.component.SettingsDivider
import com.recallingmemories.ui.component.SettingsGroupCard
import com.recallingmemories.ui.component.SettingsRow
import com.recallingmemories.ui.component.UserCard
import com.recallingmemories.ui.component.recappBackground
import com.recallingmemories.ui.onthistday.OnThisDayViewModel
import com.recallingmemories.ui.people.PeopleManagementViewModel
import com.recallingmemories.ui.settings.AppLockSettingsViewModel
import com.recallingmemories.ui.theme.AppSpacing
import com.recallingmemories.ui.theme.ThemeManager
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onAboutClick: () -> Unit = {},
    onNotificationSettingsClick: () -> Unit = {},
    onPeopleManagementClick: () -> Unit = {},
    onTagManagementClick: () -> Unit = {},
    onCloudSyncClick: () -> Unit = {},
    onStorageSettingsClick: () -> Unit = {},
    onExportClick: () -> Unit = {},
    onOnThisDayClick: () -> Unit = {},
    onUserManualClick: () -> Unit = {},
    onHelpCenterClick: () -> Unit = {},
    onPrivacyPolicyClick: () -> Unit = {},
    onTermsOfServiceClick: () -> Unit = {},
    onThemeSettingsClick: () -> Unit = {},
    onAppLockClick: () -> Unit = {},
    onFavoritesClick: () -> Unit = {},
    onMonthlyReportClick: (Int, Int) -> Unit = { _, _ -> },
    onSearchClick: (() -> Unit)? = null,
    onUpcomingBirthdayClick: (String) -> Unit = { onPeopleManagementClick() },
    onThisDayViewModel: OnThisDayViewModel = hiltViewModel(),
    peopleViewModel: PeopleManagementViewModel = hiltViewModel(),
    appLockViewModel: AppLockSettingsViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel()
) {
    val currentTheme by ThemeManager.currentTheme.collectAsState()
    val onThisDayCount by onThisDayViewModel.todayMatchCount.collectAsState()
    val peopleCount by peopleViewModel.people.collectAsState()
    val appLockConfig by appLockViewModel.config.collectAsState()
    val summary by profileViewModel.summary.collectAsState()
    val today = remember { LocalDate.now() }
    val nextBirthday = remember(peopleCount) {
        BirthdayPolicy.nextReminder(
            peopleCount.map { BirthdayPerson(it.id, it.name, it.birthday) },
            LocalDate.now()
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .recappBackground()
    ) {
        RecordHeader(onSearchClick = onSearchClick)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
        ) {
            // 用户卡片：点击查看关于
            UserCard(
                userName = "拾忆用户",
                subtitle = "本地存储 · 数据只留在本机",
                onClick = onAboutClick
            )

            // 回忆
            SettingsGroupCard(title = "回忆") {
                SettingsRow(
                    icon = Icons.Default.CalendarMonth,
                    title = "那年今日",
                    subtitle = "重温历史上的今天",
                    status = if (onThisDayCount > 0) "${onThisDayCount}条" else null,
                    onClick = onOnThisDayClick
                )

                SettingsDivider()

                SettingsRow(
                    icon = Icons.Default.Star,
                    title = "我的收藏",
                    subtitle = "快速重温标记为收藏的记忆",
                    status = if (summary.favoriteCount > 0) "${summary.favoriteCount}条" else null,
                    onClick = onFavoritesClick
                )

                SettingsDivider()

                SettingsRow(
                    icon = Icons.Default.DateRange,
                    title = "本月回忆报告",
                    subtitle = if (summary.totalCount == 0) {
                        "记录第一条回忆后生成专属月报"
                    } else {
                        "${today.monthValue} 月概览 · 今年 ${summary.currentYearCount} 条 · 最长连续 ${summary.longestStreak} 天"
                    },
                    status = if (summary.currentMonthCount > 0) "${summary.currentMonthCount}条" else null,
                    onClick = { onMonthlyReportClick(today.year, today.monthValue) }
                )

                if (nextBirthday != null) {
                    SettingsDivider()
                    val days = nextBirthday.status.daysUntil
                    SettingsRow(
                        icon = Icons.Default.People,
                        title = if (days <= 30) "近期生日" else "最近生日",
                        subtitle = "${nextBirthday.name} ${nextBirthday.status.descriptionWithAge}",
                        status = when (days) {
                            0 -> "今天"
                            1 -> "明天"
                            else -> "${days}天后"
                        },
                        onClick = { onUpcomingBirthdayClick(nextBirthday.personId) }
                    )
                }
            }

            // 偏好
            SettingsGroupCard(title = "偏好") {
                SettingsRow(
                    icon = Icons.Default.Palette,
                    title = "主题设置",
                    subtitle = "切换视觉风格",
                    status = currentTheme.displayName,
                    onClick = onThemeSettingsClick
                )

                SettingsDivider()

                // 通知设置入口（跳转到通知与推送设置页，含那年今日/日常提醒开关）
                SettingsRow(
                    icon = Icons.Default.Notifications,
                    title = "通知与推送",
                    subtitle = "管理提醒与推送",
                    onClick = onNotificationSettingsClick
                )

                SettingsDivider()

                SettingsRow(
                    icon = Icons.Default.People,
                    title = "人物管理",
                    subtitle = "维护记忆中的人",
                    status = if (peopleCount.isNotEmpty()) "${peopleCount.size}人" else null,
                    onClick = onPeopleManagementClick
                )

                SettingsDivider()

                SettingsRow(
                    icon = Icons.Default.LocalOffer,
                    title = "标签管理",
                    subtitle = "重命名、合并或删除标签",
                    onClick = onTagManagementClick
                )
            }

            // 隐私与安全
            SettingsGroupCard(title = "隐私与安全") {
                SettingsRow(
                    icon = Icons.Default.Lock,
                    title = "应用锁",
                    subtitle = "打开应用或从后台返回时验证身份",
                    status = if (appLockConfig.enabled) "已开启" else null,
                    onClick = onAppLockClick
                )
            }

            // 我的
            SettingsGroupCard(title = "我的") {
                SettingsRow(
                    icon = Icons.Default.FileDownload,
                    title = "数据导出",
                    subtitle = "导出 Markdown 或 PDF",
                    onClick = onExportClick
                )

                SettingsDivider()

                SettingsRow(
                    icon = Icons.Default.Backup,
                    title = "数据与备份",
                    subtitle = "本地完整备份与恢复",
                    onClick = onCloudSyncClick
                )

                SettingsDivider()

                SettingsRow(
                    icon = Icons.Default.DeleteOutline,
                    title = "存储与缓存",
                    subtitle = "查看占用并清理缓存 / 导出文件",
                    onClick = onStorageSettingsClick
                )
            }

            // 关于
            SettingsGroupCard(title = "关于") {
                SettingsRow(
                    icon = Icons.AutoMirrored.Filled.Help,
                    title = "操作手册",
                    onClick = onUserManualClick
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.Info,
                    title = "帮助中心",
                    onClick = onHelpCenterClick
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.PrivacyTip,
                    title = "隐私协议",
                    onClick = onPrivacyPolicyClick
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.VerifiedUser,
                    title = "用户协议",
                    onClick = onTermsOfServiceClick
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.Star,
                    title = "关于拾忆",
                    status = "v${BuildConfig.VERSION_NAME}",
                    onClick = onAboutClick
                )
            }

            // 版本信息
            Text(
                text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            // 底部标语
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "拾忆，留住每一个值得被记住的瞬间。",
                    fontSize = 12.sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }
}
