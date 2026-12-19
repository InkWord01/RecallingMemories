package com.recallingmemories.ui.component

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

enum class PermissionType(val permission: String, val rationale: String) {
    LOCATION_FINE(Manifest.permission.ACCESS_FINE_LOCATION, "需要获取您的位置信息以记录地点"),
    LOCATION_COARSE(Manifest.permission.ACCESS_COARSE_LOCATION, "需要获取您的大致位置以记录地点"),
    CAMERA(Manifest.permission.CAMERA, "需要使用相机拍摄照片或视频"),
    RECORD_AUDIO(Manifest.permission.RECORD_AUDIO, "需要使用麦克风进行语音输入或录制语音附件"),
    READ_CONTACTS(Manifest.permission.READ_CONTACTS, "需要读取联系人以添加人物"),
    READ_MEDIA_IMAGES(Manifest.permission.READ_MEDIA_IMAGES, "需要访问相册以选择照片"),
    READ_MEDIA_VIDEO(Manifest.permission.READ_MEDIA_VIDEO, "需要访问相册以选择视频"),
    POST_NOTIFICATIONS(Manifest.permission.POST_NOTIFICATIONS, "需要发送通知以提醒您记录")
}

@Composable
fun PermissionHandler(
    permissions: List<PermissionType>,
    onAllGranted: () -> Unit,
    onDenied: ((List<PermissionType>) -> Unit)? = null
) {
    val context = LocalContext.current
    var showRationaleDialog by remember { mutableStateOf<PermissionType?>(null) }
    var pendingPermissions by remember { mutableStateOf<List<PermissionType>>(emptyList()) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val denied = results.filter { !it.value }.keys.mapNotNull { perm ->
            permissions.find { it.permission == perm }
        }
        if (denied.isEmpty()) {
            onAllGranted()
        } else {
            onDenied?.invoke(denied)
        }
    }

    LaunchedEffect(permissions) {
        val notGranted = permissions.filter {
            ContextCompat.checkSelfPermission(context, it.permission) != PackageManager.PERMISSION_GRANTED
        }

        if (notGranted.isEmpty()) {
            onAllGranted()
            return@LaunchedEffect
        }

        val shouldShowRationale = notGranted.any {
            (context as? Activity)?.let { act ->
                ActivityCompat.shouldShowRequestPermissionRationale(act, it.permission)
            } ?: false
        }

        if (shouldShowRationale) {
            showRationaleDialog = notGranted.first()
            pendingPermissions = notGranted
        } else {
            launcher.launch(notGranted.map { it.permission }.toTypedArray())
        }
    }

    showRationaleDialog?.let { permission ->
        AlertDialog(
            onDismissRequest = {
                showRationaleDialog = null
                onDenied?.invoke(pendingPermissions)
            },
            title = { Text("需要权限") },
            text = { Text(permission.rationale) },
            confirmButton = {
                TextButton(onClick = {
                    showRationaleDialog = null
                    launcher.launch(pendingPermissions.map { it.permission }.toTypedArray())
                }) {
                    Text("授予权限")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRationaleDialog = null
                    onDenied?.invoke(pendingPermissions)
                }) {
                    Text("取消")
                }
            }
        )
    }
}

fun Context.hasPermission(permission: String): Boolean {
    return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}

fun Context.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
    }
    startActivity(intent)
}