package com.recallingmemories.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.service.BackupInspection
import com.recallingmemories.service.BackupPreview
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var toastMsg by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    // 导出弹窗状态
    var showBackupDialog by remember { mutableStateOf(false) }
    var backupEncrypt by remember { mutableStateOf(true) }
    var backupPassword by remember { mutableStateOf("") }
    var backupPasswordConfirm by remember { mutableStateOf("") }
    var backupError by remember { mutableStateOf<String?>(null) }
    var exportStarted by remember { mutableStateOf(false) }

    // 恢复流程状态
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var restorePassword by remember { mutableStateOf<String?>(null) }
    var restoreChecked by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    fun resetRestoreState() {
        pendingRestoreUri = null
        restorePreview = null
        restorePassword = null
        restoreChecked = false
        showPasswordDialog = false
        passwordInput = ""
        passwordError = null
    }

    fun startInspect(uri: Uri, password: String?, fromPasswordDialog: Boolean) {
        viewModel.inspectBackup(uri, password) { result ->
            when (result) {
                is BackupInspection.Ready -> {
                    pendingRestoreUri = uri
                    restorePassword = password
                    restorePreview = result.preview
                    restoreChecked = false
                    showPasswordDialog = false
                    passwordError = null
                    passwordInput = ""
                }
                BackupInspection.PasswordRequired -> {
                    pendingRestoreUri = uri
                    restorePassword = null
                    restorePreview = null
                    passwordInput = ""
                    passwordError = null
                    showPasswordDialog = true
                }
                is BackupInspection.Error -> {
                    if (fromPasswordDialog) {
                        passwordError = result.message
                    } else {
                        toastMsg = result.message
                        resetRestoreState()
                    }
                }
            }
        }
    }

    // 备份文件选择器（恢复用）
    val restorePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            startInspect(uri, null, fromPasswordDialog = false)
        }
    }

    fun shareBackupFile(path: String) {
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
            context.startActivity(android.content.Intent.createChooser(intent, "保存或分享备份文件"))
        }.onFailure {
            toastMsg = "已生成备份，但无法打开分享面板"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("数据与备份") },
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
            Spacer(modifier = Modifier.height(8.dp))

            // 本地完整备份/恢复：数据安全的核心入口，放在页面最上方，减少用户寻找成本。
            SectionHeader(title = "本地备份与恢复")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !backupBusy) {
                        backupEncrypt = true
                        backupPassword = ""
                        backupPasswordConfirm = ""
                        backupError = null
                        showBackupDialog = true
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "备份全部数据", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "导出数据库与附件为 zip，可选口令加密后保存到网盘、文件或发给新手机",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (backupBusy && exportStarted) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )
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
                        text = "选择备份 zip，先预览内容再确认恢复；恢复将覆盖当前数据并退出应用",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (backupBusy && !exportStarted) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 云同步（尚未上线）：仅保留偏好设置，明确告知不会上传数据。
            SectionHeader(title = "云同步（开发中）")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .background(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "云同步功能尚未上线，当前仅在本机保存偏好设置，不会实际上传任何记忆或附件。换机或备份请优先使用上方本地备份。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            SettingToggleItem(
                title = "启用云同步",
                subtitle = "保存同步偏好（功能未上线，不会上传数据）",
                checked = syncEnabled,
                onCheckedChange = {
                    syncEnabled = it
                    cloudSyncService.setEnabled(it)
                    if (it && !cloudSyncService.hasAgreed) {
                        cloudSyncService.recordAgreement()
                    }
                }
            )
            SettingToggleItem(
                title = "包含媒体文件",
                subtitle = "保存同步选项偏好（当前不会上传媒体）",
                checked = includeMedia,
                onCheckedChange = {
                    includeMedia = it
                    cloudSyncService.setIncludeMedia(it)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 隐私说明 Section
            SectionHeader(title = "隐私说明")
            Text(
                text = "您的记忆与附件默认只保存在本机，应用不会主动上传。安装包已关闭 Android 系统自动云备份；如需迁移或防止误删，请定期使用上方「备份全部数据」。加密备份使用 AES-256-GCM，口令仅用于本次加密，不会保存。",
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

    // 导出选项：是否加密 + 设置口令
    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { if (!backupBusy) showBackupDialog = false },
            title = { Text("备份全部数据") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "备份会打包全部记忆、人物、标签与附件（含照片、语音与视频）。视频文件体积可能较大，请确保设备有足够剩余存储空间。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !backupBusy) { backupEncrypt = !backupEncrypt }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = backupEncrypt,
                            onCheckedChange = { backupEncrypt = it },
                            enabled = !backupBusy
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("加密备份（推荐）", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "使用口令进行 AES-256-GCM 加密，备份文件即使被他人拿到也无法查看",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (backupEncrypt) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = backupPassword,
                            onValueChange = {
                                backupPassword = it
                                backupError = null
                            },
                            label = { Text("设置口令（至少 6 位）") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !backupBusy
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = backupPasswordConfirm,
                            onValueChange = {
                                backupPasswordConfirm = it
                                backupError = null
                            },
                            label = { Text("再次输入口令") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !backupBusy
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "请牢记口令：忘记口令将无法恢复此备份。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    backupError?.let { error ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        val validationError = when {
                            !backupEncrypt -> null
                            backupPassword.length < 6 -> "口令至少需要 6 位"
                            backupPassword != backupPasswordConfirm -> "两次输入的口令不一致"
                            else -> null
                        }
                        if (validationError != null) {
                            backupError = validationError
                        } else {
                            val passwordToUse = if (backupEncrypt) backupPassword else null
                            backupPassword = ""
                            backupPasswordConfirm = ""
                            backupError = null
                            showBackupDialog = false
                            exportStarted = true
                            viewModel.exportBackup(passwordToUse) { path ->
                                exportStarted = false
                                if (path != null) {
                                    shareBackupFile(path)
                                } else {
                                    toastMsg = "备份失败，请重试"
                                }
                            }
                        }
                    }
                ) {
                    Text("开始备份")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        showBackupDialog = false
                        backupPassword = ""
                        backupPasswordConfirm = ""
                        backupError = null
                    }
                ) {
                    Text("取消")
                }
            }
        )
    }

    // 加密备份口令输入框
    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { if (!backupBusy) resetRestoreState() },
            title = { Text("输入备份口令") },
            text = {
                Column {
                    Text(
                        text = "这是一个加密备份，请输入备份时设置的口令。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            passwordError = null
                        },
                        label = { Text("备份口令") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !backupBusy,
                        isError = passwordError != null
                    )
                    passwordError?.let { error ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        val uri = pendingRestoreUri
                        if (uri == null) {
                            resetRestoreState()
                        } else if (passwordInput.isBlank()) {
                            passwordError = "请输入备份口令"
                        } else {
                            startInspect(uri, passwordInput, fromPasswordDialog = true)
                        }
                    }
                ) {
                    Text(if (backupBusy) "校验中…" else "下一步")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = { resetRestoreState() }
                ) {
                    Text("取消")
                }
            }
        )
    }

    // 恢复前预览确认：先展示备份内容，勾选确认后才允许覆盖
    val preview = restorePreview
    val restoreUri = pendingRestoreUri
    if (preview != null && restoreUri != null) {
        AlertDialog(
            onDismissRequest = { if (!backupBusy) resetRestoreState() },
            title = { Text("恢复备份") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    PreviewRow("备份类型", if (preview.encrypted) "加密备份（AES-256-GCM）" else "普通备份")
                    PreviewRow("导出时间", formatBackupTime(preview.createdAt))
                    PreviewRow(
                        "应用版本",
                        buildString {
                            append(preview.appVersionName.ifBlank { "未知" })
                            if (preview.appVersionCode > 0) append("（${preview.appVersionCode}）")
                        }
                    )
                    PreviewRow(
                        "记忆数量",
                        preview.memoryCount?.let { "$it 条" } ?: "旧版备份未记录"
                    )
                    PreviewRow(
                        "附件",
                        "${preview.attachmentCount} 个 · ${formatBackupBytes(preview.attachmentTotalBytes)}"
                    )
                    PreviewRow("数据库大小", formatBackupBytes(preview.dbSizeBytes))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "恢复将覆盖当前所有记忆与附件。备份验证通过后应用会退出，请重新打开应用以完成数据替换。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !backupBusy) { restoreChecked = !restoreChecked }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = restoreChecked,
                            onCheckedChange = { restoreChecked = it },
                            enabled = !backupBusy
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "我已知晓将覆盖当前数据",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (backupBusy) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "正在校验并准备恢复…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val enabled = restoreChecked && !backupBusy
                TextButton(
                    enabled = enabled,
                    onClick = {
                        viewModel.restoreBackup(restoreUri, restorePassword) { ok ->
                            if (ok) {
                                // 待恢复标记已同步落盘；退出进程，用户重新打开后由 App 启动阶段替换数据。
                                android.os.Process.killProcess(android.os.Process.myPid())
                            } else {
                                toastMsg = "恢复失败，备份文件可能已损坏"
                                resetRestoreState()
                            }
                        }
                    }
                ) {
                    Text(
                        text = "恢复并退出",
                        color = if (enabled) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = { resetRestoreState() }
                ) {
                    Text("取消")
                }
            }
        )
    }

    if (showRevokeDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeDialog = false },
            title = { Text("撤销授权") },
            text = {
                Text("撤销授权将关闭云同步开关并清除本机的同步授权记录，不会影响您的本地记忆。")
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

    toastMsg?.let { msg ->
        LaunchedEffect(msg) {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            toastMsg = null
        }
    }
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun formatBackupTime(millis: Long): String {
    if (millis <= 0L) return "未知"
    return runCatching {
        SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(Date(millis))
    }.getOrDefault("未知")
}

private fun formatBackupBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024
    val gb = mb * 1024
    return when {
        bytes >= gb -> String.format(Locale.CHINA, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.CHINA, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.CHINA, "%.1f KB", bytes / kb)
        else -> "$bytes B"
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