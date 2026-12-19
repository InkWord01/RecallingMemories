package com.recallingmemories.ui.share

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.service.ShareCardRenderer
import com.recallingmemories.service.ShareSheetHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareComposerScreen(
    memoryId: String,
    onDismiss: () -> Unit = {},
    viewModel: ShareComposerViewModel = hiltViewModel()
) {
    var selectedTemplate by remember { mutableStateOf(ShareCardRenderer.Template.MINIMAL) }
    var renderedImage by remember { mutableStateOf<ByteArray?>(null) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var renderFailed by remember { mutableStateOf(false) }
    var pendingGalleryData by remember { mutableStateOf<ByteArray?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val galleryPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val data = pendingGalleryData
        pendingGalleryData = null
        if (granted && data != null) {
            scope.launch {
                val ok = ShareSheetHelper.saveToGallery(context, data)
                ShareSheetHelper.toastSaveResult(context, ok)
            }
        } else if (!granted) {
            Toast.makeText(context, "未授予存储权限，无法保存到相册", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(memoryId, selectedTemplate) {
        renderFailed = false
        viewModel.renderCard(memoryId, selectedTemplate) { image ->
            renderedImage = image
            renderFailed = image == null
            if (image == null) {
                Toast.makeText(context, "无法生成分享卡片，请返回重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 预览解码只做一次并放到 Default 线程，避免每次重组都 decode 1080×1440 位图。
    LaunchedEffect(renderedImage) {
        val data = renderedImage
        previewBitmap = if (data == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
            }
        }
    }

    fun shareViaSystem(title: String = "分享到") {
        val data = renderedImage
        if (data == null) {
            Toast.makeText(
                context,
                if (renderFailed) "无法生成分享卡片，请返回重试" else "卡片生成中，请稍候",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        scope.launch {
            val ok = ShareSheetHelper.shareImage(
                context = context,
                imageData = data,
                title = title
            )
            if (!ok) {
                Toast.makeText(context, "分享失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun saveToGalleryWithPermission(data: ByteArray) {
        val needsLegacyPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            pendingGalleryData = data
            galleryPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            scope.launch {
                val ok = ShareSheetHelper.saveToGallery(context, data)
                ShareSheetHelper.toastSaveResult(context, ok)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("分享卡片") },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "关闭")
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
            // Preview
            previewBitmap?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = "卡片预览",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.FillWidth
                )
            }

            // Template selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(
                    ShareCardRenderer.Template.MINIMAL to "极简",
                    ShareCardRenderer.Template.POLAROID to "拍立得",
                    ShareCardRenderer.Template.KRAFT to "卡纸"
                ).forEach { (template, name) ->
                    val isSelected = template == selectedTemplate
                    Button(
                        onClick = { selectedTemplate = template },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                    ) {
                        Text(
                            text = name,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 统一走系统分享面板：可分享到微信、QQ、微博等任意支持图片的目标 App。
                Button(
                    onClick = { shareViaSystem() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("分享到…")
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val data = renderedImage
                            if (data == null) {
                                Toast.makeText(
                                    context,
                                    if (renderFailed) "无法生成分享卡片，请返回重试" else "卡片生成中，请稍候",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                saveToGalleryWithPermission(data)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("保存到相册")
                    }
                    OutlinedButton(
                        onClick = { shareViaSystem() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("更多方式")
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}