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
import com.recallingmemories.domain.model.BackupPreviewData
import com.recallingmemories.domain.model.CloudDownloadOutcome
import com.recallingmemories.domain.model.CloudSyncResult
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

    // WebDAV 云同步配置与手动同步状态
    var webDavUrl by remember { mutableStateOf(cloudSyncService.serverUrl) }
    var webDavUser by remember { mutableStateOf(cloudSyncService.username) }
    var hasStoredPassword by remember { mutableStateOf(cloudSyncService.hasStoredPassword) }
    var showWebDavDialog by remember { mutableStateOf(false) }
    var configUrl by remember { mutableStateOf("") }
    var configUser by remember { mutableStateOf("") }
    var configPassword by remember { mutableStateOf("") }
    var configError by remember { mutableStateOf<String?>(null) }
    // 同步口令弹窗：true=上传，false=下载并恢复
    var syncDialogAction by remember { mutableStateOf<Boolean?>(null) }
    var syncPassphrase by remember { mutableStateOf("") }
    var syncPassphraseError by remember { mutableStateOf<String?>(null) }
    var cloudPreview by remember { mutableStateOf<BackupPreviewData?>(null) }
    var cloudRestorePassphrase by remember { mutableStateOf("") }
    var cloudRestoreChecked by remember { mutableStateOf(false) }

    // 自动备份到指定文件夹状态
    val autoBackupService = viewModel.autoBackupService
    var autoBackupEnabled by remember { mutableStateOf(autoBackupService.isEnabled) }
    var autoBackupFolderLabel by remember { mutableStateOf(autoBackupService.folderLabel) }
    var hasAutoBackupFolder by remember { mutableStateOf(autoBackupService.hasFolder) }
    var hasAutoBackupPassword by remember { mutableStateOf(autoBackupService.hasPassword) }
    var lastAutoBackupAt by remember { mutableStateOf(autoBackupService.lastBackupAt) }
    var lastAutoBackupMessage by remember { mutableStateOf(autoBackupService.lastMessage) }
    var lastAutoBackupSuccess by remember { mutableStateOf(autoBackupService.lastSuccess) }
    var showAutoPassDialog by remember { mutableStateOf(false) }
    var autoPassInput by remember { mutableStateOf("") }
    var autoPassConfirmInput by remember { mutableStateOf("") }
    var autoPassError by remember { mutableStateOf<String?>(null) }

    val autoBackupFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val label = uri.lastPathSegment
                ?.substringAfterLast(':')
                ?.takeIf { it.isNotBlank() }
                ?: "已选择的文件夹"
            viewModel.saveAutoBackupFolder(uri, label) { error ->
                if (error == null) {
                    hasAutoBackupFolder = true
                    autoBackupFolderLabel = autoBackupService.folderLabel
                    toastMsg = "已选择自动备份文件夹：${autoBackupService.folderLabel}"
                } else {
                    toastMsg = error
                }
            }
        }
    }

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

            // WebDAV 云同步（手动端到端加密同步）
            SectionHeader(title = "WebDAV 云同步")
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
                    text = "手动同步到你自己的 WebDAV（坚果云 / Nextcloud / 自建均可）：上传前在本机用同步口令做 AES-256-GCM 加密，服务器只保存密文，口令不上传也不保存。关闭开关后不会发起云同步网络请求。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            SettingToggleItem(
                title = "启用云同步",
                subtitle = if (syncEnabled) "已开启：仅在你点击按钮时访问 WebDAV" else "已关闭：不发起云同步网络请求",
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
                subtitle = "关闭时仅同步文字与数据库，不打包照片、视频与语音",
                checked = includeMedia,
                onCheckedChange = {
                    includeMedia = it
                    cloudSyncService.setIncludeMedia(it)
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { 
                        configUrl = cloudSyncService.serverUrl
                        configUser = cloudSyncService.username
                        configPassword = ""
                        configError = null
                        showWebDavDialog = true
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "WebDAV 配置", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    val configured = webDavUrl.isNotBlank() && webDavUser.isNotBlank() && hasStoredPassword
                    Text(
                        text = if (configured) "$webDavUrl · $webDavUser" else "未配置服务器地址与账号",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CloudActionRow(
                title = "测试连接",
                subtitle = "检查 WebDAV 地址、账号与应用密码是否可用",
                enabled = syncEnabled && webDavUrl.isNotBlank() && webDavUser.isNotBlank() && hasStoredPassword,
                busy = backupBusy,
                onClick = {
                    viewModel.testWebDavConnection(cloudSyncService.serverUrl, cloudSyncService.username, "") { result ->
                        toastMsg = when (result) {
                            is CloudSyncResult.Success -> result.message
                            is CloudSyncResult.Error -> result.message
                        }
                    }
                }
            )
            CloudActionRow(
                title = "上传加密备份",
                subtitle = "导出一份加密备份并覆盖远端 ${com.recallingmemories.domain.model.WebDavConfig.DEFAULT_REMOTE_FILE}",
                enabled = syncEnabled && webDavUrl.isNotBlank() && webDavUser.isNotBlank() && hasStoredPassword,
                busy = backupBusy,
                onClick = {
                    syncPassphrase = ""
                    syncPassphraseError = null
                    syncDialogAction = true
                }
            )
            CloudActionRow(
                title = "从云端下载并恢复",
                subtitle = "下载远端备份，校验并预览后确认覆盖本机数据",
                enabled = syncEnabled && webDavUrl.isNotBlank() && webDavUser.isNotBlank() && hasStoredPassword,
                busy = backupBusy,
                onClick = {
                    syncPassphrase = ""
                    syncPassphraseError = null
                    syncDialogAction = false
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 自动备份到指定文件夹（本地/网盘同步目录）
            SectionHeader(title = "自动备份到指定文件夹")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .background(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "开启后每天自动生成一份完整加密备份并写入你选择的文件夹（如手机文档或网盘同步目录），只保留最近 7 份自动备份，不会删除该文件夹中的其他文件。恢复时请在「从备份恢复」选择对应 zip 并输入下方设置的备份口令。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !backupBusy) { autoBackupFolderPicker.launch(null) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "备份文件夹", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (hasAutoBackupFolder) autoBackupFolderLabel.ifBlank { "已选择的文件夹" } else "未选择，点击选择文件夹",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !backupBusy) {
                        autoPassInput = ""
                        autoPassConfirmInput = ""
                        autoPassError = null
                        showAutoPassDialog = true
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "自动备份口令", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (hasAutoBackupPassword) "已设置（Android Keystore 加密保存）" else "未设置，点击设置至少 6 位口令",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SettingToggleItem(
                title = "启用每日自动备份",
                subtitle = if (autoBackupEnabled) "已开启：每天后台自动备份一次" else "已关闭：仍可点击下方「立即备份」手动执行",
                checked = autoBackupEnabled,
                onCheckedChange = { checked ->
                    viewModel.setAutoBackupEnabled(checked) { error ->
                        if (error == null) {
                            autoBackupEnabled = checked
                            toastMsg = if (checked) "已开启每日自动备份" else "已关闭自动备份"
                        } else {
                            toastMsg = error
                        }
                    }
                }
            )
            CloudActionRow(
                title = "立即备份",
                subtitle = "立即生成加密备份写入所选文件夹，可用来验证文件夹权限",
                enabled = hasAutoBackupFolder && hasAutoBackupPassword,
                busy = backupBusy,
                disabledHint = "请先选择备份文件夹并设置自动备份口令",
                onClick = {
                    viewModel.runAutoBackupNow { outcome ->
                        lastAutoBackupAt = autoBackupService.lastBackupAt
                        lastAutoBackupMessage = outcome.message
                        lastAutoBackupSuccess = outcome.success
                        toastMsg = outcome.message
                    }
                }
            )
            if (lastAutoBackupAt > 0L) {
                Text(
                    text = "上次备份：${formatBackupTime(lastAutoBackupAt)} · $lastAutoBackupMessage",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lastAutoBackupSuccess) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 隐私说明 Section
            SectionHeader(title = "隐私说明")
            Text(
                text = "您的记忆与附件默认只保存在本机，应用不会主动上传。只有你开启「启用云同步」并点击上传/下载时才会访问你配置的 WebDAV；关闭开关后不会发起云同步网络请求。WebDAV 应用密码使用 Android Keystore 加密保存在本机，同步口令仅用于本次端到端加密、不落盘。自动备份仅写入你通过系统文件夹选择器指定的目录，备份文件同样使用 AES-256-GCM 加密，自动备份口令加密保存在本机。安装包已关闭 Android 系统自动云备份。",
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

    if (showAutoPassDialog) {
        AlertDialog(
            onDismissRequest = { if (!backupBusy) showAutoPassDialog = false },
            title = { Text("设置自动备份口令") },
            text = {
                Column {
                    Text(
                        text = "自动备份会用该口令在本机完成 AES-256-GCM 加密，口令本身经 Android Keystore 加密保存在本机。换机恢复时必须手动输入同一口令，请自行妥善记住，忘记后无法解密自动备份。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = autoPassInput,
                        onValueChange = {
                            autoPassInput = it
                            autoPassError = null
                        },
                        label = { Text("备份口令（至少 6 位）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !backupBusy,
                        isError = autoPassError != null
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = autoPassConfirmInput,
                        onValueChange = {
                            autoPassConfirmInput = it
                            autoPassError = null
                        },
                        label = { Text("再次输入口令") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !backupBusy,
                        isError = autoPassError != null
                    )
                    autoPassError?.let { error ->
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
                        viewModel.saveAutoBackupPassword(autoPassInput, autoPassConfirmInput) { error ->
                            if (error == null) {
                                hasAutoBackupPassword = true
                                showAutoPassDialog = false
                                autoPassInput = ""
                                autoPassConfirmInput = ""
                                autoPassError = null
                                toastMsg = "已保存自动备份口令"
                            } else {
                                autoPassError = error
                            }
                        }
                    }
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        showAutoPassDialog = false
                        autoPassInput = ""
                        autoPassConfirmInput = ""
                        autoPassError = null
                    }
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
                Text("撤销授权将关闭云同步开关，并清除本机保存的 WebDAV 地址、账号与加密应用密码，不会影响您的本地记忆。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        cloudSyncService.revokeAgreement()
                        viewModel.clearWebDavConfig()
                        syncEnabled = false
                        webDavUrl = ""
                        webDavUser = ""
                        hasStoredPassword = false
                        cloudPreview = null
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

    if (showWebDavDialog) {
        AlertDialog(
            onDismissRequest = { if (!backupBusy) showWebDavDialog = false },
            title = { Text("WebDAV 配置") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "填写你自己的 WebDAV 目录地址（例如坚果云 https://dav.jianguoyun.com/dav/拾忆/，需先在网盘中创建该目录）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = configUrl,
                        onValueChange = {
                            configUrl = it
                            configError = null
                        },
                        label = { Text("WebDAV 目录地址") },
                        placeholder = { Text("https://dav.example.com/dav/拾忆/") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !backupBusy,
                        isError = configError != null
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = configUser,
                        onValueChange = {
                            configUser = it
                            configError = null
                        },
                        label = { Text("WebDAV 账号") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !backupBusy
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = configPassword,
                        onValueChange = {
                            configPassword = it
                            configError = null
                        },
                        label = { Text(if (hasStoredPassword) "应用密码（留空保留已保存密码）" else "应用密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !backupBusy
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "应用密码通过 Android Keystore 加密后保存在本机，不会明文落盘；建议使用坚果云等服务的应用密码而非登录密码。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    configError?.let { error ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (backupBusy) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "正在处理…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        enabled = !backupBusy && syncEnabled,
                        onClick = {
                            viewModel.testWebDavConnection(configUrl, configUser, configPassword) { result ->
                                when (result) {
                                    is CloudSyncResult.Success -> {
                                        configError = null
                                        toastMsg = result.message
                                    }
                                    is CloudSyncResult.Error -> configError = result.message
                                }
                            }
                        }
                    ) {
                        Text("测试连接")
                    }
                    TextButton(
                        enabled = !backupBusy,
                        onClick = {
                            viewModel.saveWebDavConfig(configUrl, configUser, configPassword) { error ->
                                if (error == null) {
                                    webDavUrl = configUrl.trim()
                                    webDavUser = configUser.trim()
                                    hasStoredPassword = cloudSyncService.hasStoredPassword
                                    showWebDavDialog = false
                                    toastMsg = "已保存 WebDAV 配置"
                                } else {
                                    configError = error
                                }
                            }
                        }
                    ) {
                        Text("保存")
                    }
                }
            },
            dismissButton = {
                Row {
                    if (webDavUrl.isNotBlank() || webDavUser.isNotBlank() || hasStoredPassword) {
                        TextButton(
                            enabled = !backupBusy,
                            onClick = {
                                viewModel.clearWebDavConfig()
                                webDavUrl = ""
                                webDavUser = ""
                                hasStoredPassword = false
                                configUrl = ""
                                configUser = ""
                                configPassword = ""
                                configError = null
                                showWebDavDialog = false
                                toastMsg = "已清除 WebDAV 配置"
                            }
                        ) {
                            Text("清除", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        enabled = !backupBusy,
                        onClick = { showWebDavDialog = false }
                    ) {
                        Text("取消")
                    }
                }
            }
        )
    }

    val pendingSyncAction = syncDialogAction
    if (pendingSyncAction != null) {
        val isUpload = pendingSyncAction
        AlertDialog(
            onDismissRequest = { if (!backupBusy) syncDialogAction = null },
            title = { Text(if (isUpload) "上传加密备份" else "从云端下载并恢复") },
            text = {
                Column {
                    Text(
                        text = if (isUpload) {
                            "请输入同步加密口令。备份会在本机用该口令加密（AES-256-GCM）后再上传，服务器只能看到密文；口令不会上传或保存在本机，忘记后无法解密云端备份。"
                        } else {
                            "请输入上传时设置的同步加密口令。应用会先下载远端备份到本机临时目录并校验解密，随后预览内容再确认是否恢复本机数据。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = syncPassphrase,
                        onValueChange = {
                            syncPassphrase = it
                            syncPassphraseError = null
                        },
                        label = { Text("同步加密口令（至少 6 位）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !backupBusy,
                        isError = syncPassphraseError != null
                    )
                    syncPassphraseError?.let { error ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (backupBusy) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isUpload) "正在导出并上传…" else "正在下载并校验…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        val pass = syncPassphrase
                        if (isUpload) {
                            viewModel.uploadCloudBackup(pass) { result ->
                                when (result) {
                                    is CloudSyncResult.Success -> {
                                        syncDialogAction = null
                                        syncPassphrase = ""
                                        toastMsg = result.message
                                    }
                                    is CloudSyncResult.Error -> syncPassphraseError = result.message
                                }
                            }
                        } else {
                            viewModel.downloadCloudBackup(pass) { outcome ->
                                when (outcome) {
                                    is CloudDownloadOutcome.Ready -> {
                                        syncDialogAction = null
                                        cloudRestorePassphrase = pass
                                        cloudRestoreChecked = false
                                        cloudPreview = outcome.preview
                                        syncPassphrase = ""
                                    }
                                    is CloudDownloadOutcome.Error -> syncPassphraseError = outcome.message
                                }
                            }
                        }
                    }
                ) {
                    Text(if (backupBusy) "处理中…" else if (isUpload) "上传" else "下载并校验")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        syncDialogAction = null
                        syncPassphrase = ""
                        syncPassphraseError = null
                    }
                ) {
                    Text("取消")
                }
            }
        )
    }

    // 云端备份恢复前预览确认：与本地恢复一样先预览，勾选确认后才覆盖本地数据
    cloudPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = {
                if (!backupBusy) {
                    cloudPreview = null
                    cloudRestoreChecked = false
                    cloudRestorePassphrase = ""
                }
            },
            title = { Text("从云端恢复备份") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    PreviewRow("备份来源", "WebDAV · ${webDavUrl}")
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
                            .clickable(enabled = !backupBusy) { cloudRestoreChecked = !cloudRestoreChecked }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = cloudRestoreChecked,
                            onCheckedChange = { cloudRestoreChecked = it },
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
                val enabled = cloudRestoreChecked && !backupBusy
                TextButton(
                    enabled = enabled,
                    onClick = {
                        viewModel.restoreCloudBackup(cloudRestorePassphrase) { ok ->
                            if (ok) {
                                android.os.Process.killProcess(android.os.Process.myPid())
                            } else {
                                toastMsg = "恢复失败，云端备份可能已损坏"
                                cloudPreview = null
                                cloudRestoreChecked = false
                                cloudRestorePassphrase = ""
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
                    onClick = {
                        cloudPreview = null
                        cloudRestoreChecked = false
                        cloudRestorePassphrase = ""
                    }
                ) {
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
private fun CloudActionRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    busy: Boolean,
    disabledHint: String = "请先开启云同步并完成 WebDAV 配置",
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled && !busy) { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (enabled) subtitle else disabledHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f)
        )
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