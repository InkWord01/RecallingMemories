package com.recallingmemories.ui.share

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.ShareCardAspect
import com.recallingmemories.domain.model.ShareCardOptions
import com.recallingmemories.domain.model.ShareDateStyle
import com.recallingmemories.domain.usecase.ShareCardPolicy
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.ShareCardRenderer
import com.recallingmemories.service.ShareSheetHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShareComposerScreen(
    memoryId: String,
    onDismiss: () -> Unit = {},
    onEditClick: () -> Unit = {},
    viewModel: ShareComposerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val memory = uiState.memory
    var selectedTemplate by remember { mutableStateOf(ShareCardRenderer.Template.MINIMAL) }
    var options by remember { mutableStateOf(ShareCardOptions()) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var pendingGalleryData by remember { mutableStateOf<ByteArray?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photos = remember(memory) {
        memory?.let { ShareCardPolicy.coverPhotos(it) }.orEmpty()
    }
    val selectedCoverId = if (options.usePhotoCover) {
        options.coverPhotoId ?: photos.firstOrNull()?.id?.toString()
    } else {
        null
    }

    LaunchedEffect(memoryId) {
        viewModel.prepare(memoryId, force = true)
    }

    // 记忆加载完成、模板或任意选项变化时重新渲染；force 刷新后的 memory 变化也会触发。
    LaunchedEffect(memoryId, selectedTemplate, options, memory) {
        if (memory != null) {
            viewModel.renderCard(memoryId, selectedTemplate, options)
        }
    }

    // 预览解码放到 Default 线程，避免每次重组都 decode 1080×1440/1920 位图。
    LaunchedEffect(uiState.renderedImage) {
        val data = uiState.renderedImage
        previewBitmap = if (data == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
            }
        }
    }

    LaunchedEffect(uiState.renderFailed) {
        if (uiState.renderFailed && memory != null) {
            Toast.makeText(context, "无法生成分享卡片，请重试", Toast.LENGTH_SHORT).show()
        }
    }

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

    fun shareViaSystem(title: String = "分享到") {
        val data = uiState.renderedImage
        if (data == null) {
            Toast.makeText(
                context,
                if (uiState.renderFailed) "无法生成分享卡片，请重试" else "卡片生成中，请稍候",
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

    // 切换模板/选项时旧预览仍在显示，此时 toast 会过于频繁；仅在没有可展示预览时提示。
    fun showUnavailableToast() {
        Toast.makeText(
            context,
            if (uiState.renderFailed) "无法生成分享卡片，请重试" else "卡片生成中，请稍候",
            Toast.LENGTH_SHORT
        ).show()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("分享卡片") },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "关闭")
                    }
                },
                actions = {
                    IconButton(onClick = onEditClick, enabled = memory != null) {
                        Icon(Icons.Default.Edit, contentDescription = "编辑记忆")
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
                .padding(horizontal = 16.dp)
        ) {
            if (uiState.isMemoryLoaded && memory == null) {
                Text(
                    text = "未找到这条记忆，它可能已被删除",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp)
                )
            } else {
                // 预览
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = previewBitmap
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "卡片预览",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 440.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!uiState.isMemoryLoaded || uiState.isRendering ||
                                uiState.renderedImage != null
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            } else {
                                Text(
                                    text = if (uiState.renderFailed) "预览生成失败" else "预览生成中",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (uiState.isRendering && bitmap != null) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.45f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    }
                }

                // 模板
                SectionTitle("模板")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    ShareCardRenderer.Template.entries.forEach { template ->
                        FilterChip(
                            selected = template == selectedTemplate,
                            onClick = { selectedTemplate = template },
                            label = { Text(template.displayName) }
                        )
                    }
                }

                // 画幅
                SectionTitle("画幅")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    ShareCardAspect.entries.forEach { aspect ->
                        FilterChip(
                            selected = options.aspect == aspect,
                            onClick = { options = options.copy(aspect = aspect) },
                            label = { Text(aspect.label) }
                        )
                    }
                }

                // 封面照片
                SectionTitle("封面照片")
                if (photos.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        item {
                            val selected = !options.usePhotoCover
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFF241D3D),
                                                Color(0xFF6C5CE7),
                                                Color(0xFFE8D3B8)
                                            )
                                        )
                                    )
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .semantics {
                                        contentDescription = "使用渐变背景"
                                        this.selected = selected
                                    }
                                    .clickable {
                                        options = options.copy(usePhotoCover = false, coverPhotoId = null)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "渐变",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "已选渐变背景",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(16.dp)
                                    )
                                }
                            }
                        }
                        itemsIndexed(photos, key = { _, photo -> photo.id.toString() }) { index, photo ->
                            val selected = options.usePhotoCover &&
                                selectedCoverId == photo.id.toString()
                            val imagePath = photo.thumbnailPath?.takeIf { it.isNotBlank() } ?: photo.path
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .semantics {
                                        contentDescription = "使用第 ${index + 1} 张照片作为封面"
                                        this.selected = selected
                                    }
                                    .clickable {
                                        options = options.copy(
                                            usePhotoCover = true,
                                            coverPhotoId = photo.id.toString()
                                        )
                                    }
                            ) {
                                val imageModel = remember(imagePath) {
                                    if (imagePath.startsWith("content://")) {
                                        Uri.parse(imagePath)
                                    } else {
                                        AttachmentStore.resolveFile(imagePath)
                                    }
                                }
                                AsyncImage(
                                    model = imageModel,
                                    contentDescription = "封面照片 ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "已选照片",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "这条记忆没有照片，将使用主题渐变背景",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                // 隐私
                SectionTitle("隐私")
                SwitchSettingRow(
                    title = "隐藏地点",
                    subtitle = "不显示位置名称",
                    checked = options.hideLocation,
                    onCheckedChange = { options = options.copy(hideLocation = it) }
                )
                SwitchSettingRow(
                    title = "隐藏天气",
                    subtitle = "不显示天气图标与文字",
                    checked = options.hideWeather,
                    onCheckedChange = { options = options.copy(hideWeather = it) }
                )
                SwitchSettingRow(
                    title = "隐藏人物",
                    subtitle = "不显示同行人姓名与头像",
                    checked = options.hidePeople,
                    onCheckedChange = { options = options.copy(hidePeople = it) }
                )
                SwitchSettingRow(
                    title = "隐藏具体时间",
                    subtitle = "只保留日期，不显示时分",
                    checked = options.hideSpecificTime,
                    onCheckedChange = { options = options.copy(hideSpecificTime = it) }
                )

                // 日期样式
                SectionTitle("日期样式")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    ShareDateStyle.entries.forEach { style ->
                        FilterChip(
                            selected = options.dateStyle == style,
                            onClick = { options = options.copy(dateStyle = style) },
                            label = { Text(style.label) }
                        )
                    }
                }

                // 水印
                SectionTitle("水印")
                SwitchSettingRow(
                    title = "显示「拾忆」水印",
                    subtitle = "关闭后卡片底部不显示品牌署名",
                    checked = options.showWatermark,
                    onCheckedChange = { options = options.copy(showWatermark = it) }
                )

                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onEditClick,
                    enabled = memory != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("编辑记忆")
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 操作按钮
                Column(
                    modifier = Modifier.fillMaxWidth(),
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val data = uiState.renderedImage
                                if (data == null) {
                                    showUnavailableToast()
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
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}