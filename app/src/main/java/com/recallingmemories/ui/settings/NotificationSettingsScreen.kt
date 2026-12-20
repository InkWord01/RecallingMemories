package com.recallingmemories.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.recallingmemories.domain.model.NotificationPermissionStatus
import com.recallingmemories.domain.usecase.ReminderPolicy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    onBackClick: () -> Unit = {},
    viewModel: NotificationSettingsViewModel = hiltViewModel()
) {
    val onThisDayEnabled by viewModel.onThisDayEnabled.collectAsState()
    val dailyReminderEnabled by viewModel.dailyReminderEnabled.collectAsState()
    val weeklyDigestEnabled by viewModel.weeklyDigestEnabled.collectAsState()
    val dailyHour by viewModel.dailyReminderHour.collectAsState()
    val dailyMinute by viewModel.dailyReminderMinute.collectAsState()
    val skipWhenRecorded by viewModel.skipWhenRecorded.collectAsState()
    val catchUpEnabled by viewModel.catchUpEnabled.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingEnableAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var permissionStatus by remember {
        mutableStateOf(computePermissionStatus(context, viewModel))
    }

    fun refreshPermissionStatus() {
        permissionStatus = computePermissionStatus(context, viewModel)
    }

    fun openSystemNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(intent) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissionStatus()
        if (granted) {
            pendingEnableAction?.invoke()
        } else {
            showPermissionDeniedDialog = true
        }
        pendingEnableAction = null
    }

    fun launchNotificationPermissionRequest(onGranted: (() -> Unit)? = null) {
        viewModel.markPermissionRequested()
        pendingEnableAction = onGranted
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun enableWithNotificationPermission(action: () -> Unit) {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (!needsPermission) {
            action()
        } else {
            launchNotificationPermissionRequest(action)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allRemindersOff = !onThisDayEnabled && !dailyReminderEnabled && !weeklyDigestEnabled && !catchUpEnabled
    val timeLabel = formatReminderTime(dailyHour, dailyMinute)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("通知与推送") },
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
            NotificationPermissionStatusCard(
                status = permissionStatus,
                allRemindersOff = allRemindersOff,
                onRequestPermission = { launchNotificationPermissionRequest() },
                onOpenSettings = { openSystemNotificationSettings() }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 那年今日 Section
            SectionHeader(title = "那年今日")
            SettingToggleItem(
                title = "那年今日提醒",
                subtitle = "每天提醒你查看历史记忆",
                checked = onThisDayEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) enableWithNotificationPermission { viewModel.setOnThisDay(true) }
                    else viewModel.setOnThisDay(false)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 日常提醒 Section
            SectionHeader(title = "日常提醒")
            SettingToggleItem(
                title = "每日记录提醒",
                subtitle = "每天 $timeLabel 带上今日一问，点击自动带入记录模板",
                checked = dailyReminderEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) enableWithNotificationPermission { viewModel.setDailyReminder(true) }
                    else viewModel.setDailyReminder(false)
                }
            )
            ReminderTimeItem(
                timeLabel = timeLabel,
                onClick = { showTimePicker = true }
            )
            SettingToggleItem(
                title = "已记录则跳过当日提醒",
                subtitle = "当天已写过记忆后，不再发送每日记录提醒",
                checked = skipWhenRecorded,
                onCheckedChange = { viewModel.setSkipWhenRecorded(it) }
            )
            SettingToggleItem(
                title = "连续 3 天未记录补记提醒",
                subtitle = "连续 3 天没有记录时，在每天 $timeLabel 提醒一次",
                checked = catchUpEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) enableWithNotificationPermission { viewModel.setCatchUpEnabled(true) }
                    else viewModel.setCatchUpEnabled(false)
                }
            )
            SettingToggleItem(
                title = "每周回顾",
                subtitle = "每周日提醒回顾本周记忆",
                checked = weeklyDigestEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) enableWithNotificationPermission { viewModel.setWeeklyDigest(true) }
                    else viewModel.setWeeklyDigest(false)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 通知渠道 Section
            SectionHeader(title = "通知渠道")
            // 跳转系统通知设置：让用户管理静音/振动/重要级/关闭通知等。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openSystemNotificationSettings() }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "系统通知设置",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "管理静音、振动、重要级等",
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
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Text(
                    text = "也可在系统设置中按渠道分别控制「那年今日」「每日记录提醒」「每周回顾」「补记提醒」「生日提醒」通知。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showTimePicker) {
        ReminderTimePickerDialog(
            initialHour = dailyHour,
            initialMinute = dailyMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                viewModel.setDailyReminderTime(hour, minute)
                showTimePicker = false
            }
        )
    }

    if (showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDeniedDialog = false },
            title = { Text("需要通知权限") },
            text = { Text("未获得通知权限，系统会拦截本地提醒。请前往系统设置开启通知权限后重试。") },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDeniedDialog = false
                    openSystemNotificationSettings()
                }) {
                    Text("去设置")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDeniedDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun NotificationPermissionStatusCard(
    status: NotificationPermissionStatus,
    allRemindersOff: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val (container, content) = when (status) {
        NotificationPermissionStatus.GRANTED ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        NotificationPermissionStatus.CAN_REQUEST ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        NotificationPermissionStatus.REQUIRES_SETTINGS ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    val title = when (status) {
        NotificationPermissionStatus.GRANTED -> "通知权限已开启"
        NotificationPermissionStatus.CAN_REQUEST -> "通知权限已关闭"
        NotificationPermissionStatus.REQUIRES_SETTINGS -> "通知权限被系统拒绝"
    }
    val subtitle = when (status) {
        NotificationPermissionStatus.GRANTED -> "提醒可以正常送达，点击下方开关管理各类提醒。"
        NotificationPermissionStatus.CAN_REQUEST -> "点击申请通知权限，避免本地提醒被系统拦截。"
        NotificationPermissionStatus.REQUIRES_SETTINGS -> "系统已不再弹出授权框，请前往系统设置开启「拾忆」的通知权限。"
    }
    val actionLabel = when (status) {
        NotificationPermissionStatus.GRANTED -> null
        NotificationPermissionStatus.CAN_REQUEST -> "申请权限"
        NotificationPermissionStatus.REQUIRES_SETTINGS -> "去设置"
    }
    val onClick: (() -> Unit)? = when (status) {
        NotificationPermissionStatus.GRANTED -> null
        NotificationPermissionStatus.CAN_REQUEST -> onRequestPermission
        NotificationPermissionStatus.REQUIRES_SETTINGS -> onOpenSettings
    }
    val icon = when (status) {
        NotificationPermissionStatus.GRANTED -> Icons.Default.NotificationsActive
        NotificationPermissionStatus.CAN_REQUEST -> Icons.Default.NotificationsOff
        NotificationPermissionStatus.REQUIRES_SETTINGS -> Icons.Default.Warning
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.85f)
                )
                if (status != NotificationPermissionStatus.GRANTED && allRemindersOff) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "当前提醒开关均已关闭；若未修复通知权限，之后直接开启开关提醒也不会弹出。",
                        style = MaterialTheme.typography.bodySmall,
                        color = content
                    )
                }
            }
            if (actionLabel != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = content
                )
            }
        }
    }
}

@Composable
private fun ReminderTimeItem(
    timeLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "每日提醒时间",
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "修改后立即按新时间重新调度，重启后仍生效",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择每日提醒时间") },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimeInput(state = state)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

private fun formatReminderTime(hour: Int, minute: Int): String =
    "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

private fun computePermissionStatus(
    context: Context,
    viewModel: NotificationSettingsViewModel
): NotificationPermissionStatus {
    val sdkInt = Build.VERSION.SDK_INT
    val permissionGranted = sdkInt < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    val activity = context.findActivity()
    val shouldShowRationale = sdkInt >= Build.VERSION_CODES.TIRAMISU &&
        activity != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.POST_NOTIFICATIONS
        )
    return ReminderPolicy.evaluatePermission(
        sdkInt = sdkInt,
        permissionGranted = permissionGranted,
        notificationsEnabled = notificationsEnabled,
        requestedBefore = viewModel.wasPermissionRequested(),
        shouldShowRationale = shouldShowRationale
    )
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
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
