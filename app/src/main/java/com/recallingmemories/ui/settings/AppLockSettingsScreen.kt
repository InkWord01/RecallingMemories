package com.recallingmemories.ui.settings

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import com.recallingmemories.service.AppLockService
import com.recallingmemories.service.PasswordVerifyResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLockSettingsScreen(
    onBackClick: () -> Unit = {},
    viewModel: AppLockSettingsViewModel = hiltViewModel()
) {
    val config by viewModel.config.collectAsState()
    val biometricAvailable = viewModel.biometricAvailable
    val context = LocalContext.current
    var toastMsg by remember { mutableStateOf<String?>(null) }

    // 开启应用锁：设置 4-6 位数字密码
    var showSetupDialog by remember { mutableStateOf(false) }
    var setupPassword by remember { mutableStateOf("") }
    var setupConfirm by remember { mutableStateOf("") }
    var setupError by remember { mutableStateOf<String?>(null) }
    var setupBusy by remember { mutableStateOf(false) }

    // 关闭应用锁：先验证当前密码
    var showDisableDialog by remember { mutableStateOf(false) }
    var disablePassword by remember { mutableStateOf("") }
    var disableError by remember { mutableStateOf<String?>(null) }
    var disableBusy by remember { mutableStateOf(false) }

    // 修改密码：先验证当前密码，再设置新密码
    var showChangeVerifyDialog by remember { mutableStateOf(false) }
    var changeVerifyPassword by remember { mutableStateOf("") }
    var changeVerifyError by remember { mutableStateOf<String?>(null) }
    var changeVerifyBusy by remember { mutableStateOf(false) }

    var showChangeNewDialog by remember { mutableStateOf(false) }
    var newPassword by remember { mutableStateOf("") }
    var newPasswordConfirm by remember { mutableStateOf("") }
    var changeNewError by remember { mutableStateOf<String?>(null) }
    var changeNewBusy by remember { mutableStateOf(false) }

    var showAutoLockDialog by remember { mutableStateOf(false) }

    fun filterDigits(value: String): String =
        value.filter { it in '0'..'9' }.take(6)

    fun verifyErrorMessage(result: PasswordVerifyResult): String? = when (result) {
        PasswordVerifyResult.Success, PasswordVerifyResult.Disabled -> null
        is PasswordVerifyResult.Wrong -> "密码错误，还可尝试 ${result.remainingAttempts} 次"
        is PasswordVerifyResult.LockedOut -> {
            val seconds = ((result.remainingMs + 999) / 1000).coerceAtLeast(1)
            "尝试次数过多，请 $seconds 秒后再试"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("应用锁") },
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
            SectionHeader(title = "应用锁")
            SettingToggleItem(
                title = "应用锁",
                subtitle = if (config.enabled) {
                    "已开启 · 自动锁定：${AppLockService.autoLockLabel(config.autoLockDelayMs)}"
                } else {
                    "打开应用或从后台返回时需要验证身份"
                },
                checked = config.enabled,
                onCheckedChange = { checked ->
                    if (checked) {
                        setupPassword = ""
                        setupConfirm = ""
                        setupError = null
                        setupBusy = false
                        showSetupDialog = true
                    } else {
                        disablePassword = ""
                        disableError = null
                        disableBusy = false
                        showDisableDialog = true
                    }
                }
            )

            if (!config.enabled) {
                Text(
                    text = "开启后，每次打开拾忆或从后台返回时都需要验证指纹/面容或应用密码，保护你的私密记忆。密码仅以加盐哈希保存在本机，不会上传。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(16.dp))
                SectionHeader(title = "解锁方式")
                SettingToggleItem(
                    title = "生物识别解锁",
                    subtitle = if (biometricAvailable) {
                        "优先使用指纹/面容，失败时可使用应用密码"
                    } else {
                        "当前设备不支持或未录入指纹/面容"
                    },
                    checked = config.bioEnabled && biometricAvailable,
                    enabled = biometricAvailable,
                    onCheckedChange = { checked ->
                        if (!viewModel.setBiometricEnabled(checked)) {
                            toastMsg = if (checked) "无法开启生物识别，请先在系统设置中录入指纹或面容" else "设置失败，请重试"
                        }
                    }
                )
                ClickableSettingRow(
                    title = "修改应用密码",
                    subtitle = "用于未开启生物识别或验证失败时解锁",
                    status = "修改",
                    onClick = {
                        changeVerifyPassword = ""
                        changeVerifyError = null
                        changeVerifyBusy = false
                        showChangeVerifyDialog = true
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
                SectionHeader(title = "自动锁定")
                ClickableSettingRow(
                    title = "进入后台后锁定",
                    subtitle = "从后台返回应用时是否需要再次验证",
                    status = AppLockService.autoLockLabel(config.autoLockDelayMs),
                    onClick = { showAutoLockDialog = true }
                )
                SettingToggleItem(
                    title = "隐藏最近任务预览",
                    subtitle = "开启后禁止截屏，最近任务列表中也不显示应用内容",
                    checked = config.hideRecentPreview,
                    onCheckedChange = { checked ->
                        if (!viewModel.setHideRecentPreview(checked)) {
                            toastMsg = "设置失败，请重试"
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
                SectionHeader(title = "安全提示")
                Text(
                    text = "• 忘记应用密码只能通过清除应用数据重置，清除前请先在「数据与备份」中备份。\n• 连续输错 5 次密码将冷却 30 秒。\n• 应用密码仅保存加盐哈希，不保存明文，也不会随备份或云同步上传。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }

    // 开启应用锁：设置密码
    if (showSetupDialog) {
        AlertDialog(
            onDismissRequest = { if (!setupBusy) showSetupDialog = false },
            title = { Text("开启应用锁") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "请设置 4-6 位数字密码。忘记密码只能通过清除应用数据重置，请先备份并牢记密码。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = setupPassword,
                        onValueChange = {
                            setupPassword = filterDigits(it)
                            setupError = null
                        },
                        label = { Text("应用密码（4-6 位数字）") },
                        singleLine = true,
                        enabled = !setupBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = setupConfirm,
                        onValueChange = {
                            setupConfirm = filterDigits(it)
                            setupError = null
                        },
                        label = { Text("再次输入密码") },
                        singleLine = true,
                        enabled = !setupBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    setupError?.let { error ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "忘记密码将无法查看应用内记忆，只能清除应用数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !setupBusy,
                    onClick = {
                        val validationError = when {
                            setupPassword.length !in 4..6 -> "请输入 4-6 位数字密码"
                            setupPassword != setupConfirm -> "两次输入的密码不一致"
                            else -> null
                        }
                        if (validationError != null) {
                            setupError = validationError
                        } else {
                            setupBusy = true
                            setupError = null
                            viewModel.enableAppLock(setupPassword) { ok ->
                                setupBusy = false
                                if (ok) {
                                    showSetupDialog = false
                                    setupPassword = ""
                                    setupConfirm = ""
                                    toastMsg = "应用锁已开启"
                                } else {
                                    setupError = "开启失败，请重试"
                                }
                            }
                        }
                    }
                ) {
                    Text(if (setupBusy) "开启中…" else "开启")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !setupBusy,
                    onClick = { showSetupDialog = false }
                ) {
                    Text("取消")
                }
            }
        )
    }

    // 关闭应用锁：验证当前密码
    if (showDisableDialog) {
        AlertDialog(
            onDismissRequest = { if (!disableBusy) showDisableDialog = false },
            title = { Text("关闭应用锁") },
            text = {
                Column {
                    Text(
                        text = "请输入当前应用密码以确认关闭。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = disablePassword,
                        onValueChange = {
                            disablePassword = filterDigits(it)
                            disableError = null
                        },
                        label = { Text("应用密码（${config.passwordLength} 位）") },
                        singleLine = true,
                        enabled = !disableBusy,
                        isError = disableError != null,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    disableError?.let { error ->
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
                    enabled = !disableBusy,
                    onClick = {
                        if (disablePassword.length != config.passwordLength) {
                            disableError = "请输入 ${config.passwordLength} 位应用密码"
                        } else {
                            disableBusy = true
                            disableError = null
                            viewModel.verifyPassword(disablePassword) { result ->
                                disableBusy = false
                                when (result) {
                                    PasswordVerifyResult.Success, PasswordVerifyResult.Disabled -> {
                                        viewModel.disableAppLock()
                                        showDisableDialog = false
                                        disablePassword = ""
                                        toastMsg = "应用锁已关闭"
                                    }
                                    else -> {
                                        disablePassword = ""
                                        disableError = verifyErrorMessage(result)
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (disableBusy) "验证中…" else "验证并关闭",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !disableBusy,
                    onClick = { showDisableDialog = false }
                ) {
                    Text("取消")
                }
            }
        )
    }

    // 修改密码：第一步验证当前密码
    if (showChangeVerifyDialog) {
        AlertDialog(
            onDismissRequest = { if (!changeVerifyBusy) showChangeVerifyDialog = false },
            title = { Text("验证当前密码") },
            text = {
                Column {
                    Text(
                        text = "请输入当前应用密码，验证通过后设置新密码。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = changeVerifyPassword,
                        onValueChange = {
                            changeVerifyPassword = filterDigits(it)
                            changeVerifyError = null
                        },
                        label = { Text("当前应用密码（${config.passwordLength} 位）") },
                        singleLine = true,
                        enabled = !changeVerifyBusy,
                        isError = changeVerifyError != null,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    changeVerifyError?.let { error ->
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
                    enabled = !changeVerifyBusy,
                    onClick = {
                        if (changeVerifyPassword.length != config.passwordLength) {
                            changeVerifyError = "请输入 ${config.passwordLength} 位应用密码"
                        } else {
                            changeVerifyBusy = true
                            changeVerifyError = null
                            viewModel.verifyPassword(changeVerifyPassword) { result ->
                                changeVerifyBusy = false
                                when (result) {
                                    PasswordVerifyResult.Success -> {
                                        showChangeVerifyDialog = false
                                        changeVerifyPassword = ""
                                        newPassword = ""
                                        newPasswordConfirm = ""
                                        changeNewError = null
                                        changeNewBusy = false
                                        showChangeNewDialog = true
                                    }
                                    PasswordVerifyResult.Disabled -> {
                                        showChangeVerifyDialog = false
                                        toastMsg = "应用锁未开启"
                                    }
                                    else -> {
                                        changeVerifyPassword = ""
                                        changeVerifyError = verifyErrorMessage(result)
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text(if (changeVerifyBusy) "验证中…" else "下一步")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !changeVerifyBusy,
                    onClick = { showChangeVerifyDialog = false }
                ) {
                    Text("取消")
                }
            }
        )
    }

    // 修改密码：第二步设置新密码
    if (showChangeNewDialog) {
        AlertDialog(
            onDismissRequest = { if (!changeNewBusy) showChangeNewDialog = false },
            title = { Text("设置新密码") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = filterDigits(it)
                            changeNewError = null
                        },
                        label = { Text("新应用密码（4-6 位数字）") },
                        singleLine = true,
                        enabled = !changeNewBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPasswordConfirm,
                        onValueChange = {
                            newPasswordConfirm = filterDigits(it)
                            changeNewError = null
                        },
                        label = { Text("再次输入新密码") },
                        singleLine = true,
                        enabled = !changeNewBusy,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    changeNewError?.let { error ->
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
                    enabled = !changeNewBusy,
                    onClick = {
                        val validationError = when {
                            newPassword.length !in 4..6 -> "请输入 4-6 位数字密码"
                            newPassword != newPasswordConfirm -> "两次输入的密码不一致"
                            else -> null
                        }
                        if (validationError != null) {
                            changeNewError = validationError
                        } else {
                            changeNewBusy = true
                            changeNewError = null
                            viewModel.changePassword(newPassword) { ok ->
                                changeNewBusy = false
                                if (ok) {
                                    showChangeNewDialog = false
                                    newPassword = ""
                                    newPasswordConfirm = ""
                                    toastMsg = "应用密码已修改"
                                } else {
                                    changeNewError = "修改失败，请重试"
                                }
                            }
                        }
                    }
                ) {
                    Text(if (changeNewBusy) "保存中…" else "保存")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !changeNewBusy,
                    onClick = { showChangeNewDialog = false }
                ) {
                    Text("取消")
                }
            }
        )
    }

    // 自动锁定延迟选择
    if (showAutoLockDialog) {
        AlertDialog(
            onDismissRequest = { showAutoLockDialog = false },
            title = { Text("进入后台后锁定") },
            text = {
                Column {
                    AppLockService.AUTO_LOCK_OPTIONS.forEach { (delayMs, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!viewModel.setAutoLockDelay(delayMs)) {
                                        toastMsg = "设置失败，请重试"
                                    }
                                    showAutoLockDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = config.autoLockDelayMs == delayMs,
                                onClick = {
                                    if (!viewModel.setAutoLockDelay(delayMs)) {
                                        toastMsg = "设置失败，请重试"
                                    }
                                    showAutoLockDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAutoLockDialog = false }) {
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
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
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
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.55f)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    )
}

@Composable
private fun ClickableSettingRow(
    title: String,
    subtitle: String,
    status: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        status?.let {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    )
}