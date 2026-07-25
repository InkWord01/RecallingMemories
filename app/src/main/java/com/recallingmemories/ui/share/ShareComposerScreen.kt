package com.recallingmemories.ui.share

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.service.ShareCardRenderer
import com.recallingmemories.service.ShareSheetHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareComposerScreen(
    memoryId: String,
    onDismiss: () -> Unit = {},
    viewModel: ShareComposerViewModel = hiltViewModel()
) {
    var selectedTemplate by remember { mutableStateOf(ShareCardRenderer.Template.MINIMAL) }
    var renderedImage by remember { mutableStateOf<ByteArray?>(null) }
    val context = LocalContext.current

    LaunchedEffect(memoryId, selectedTemplate) {
        viewModel.renderCard(memoryId, selectedTemplate) { image ->
            renderedImage = image
        }
    }

    fun shareViaSystem(title: String = "分享到") {
        renderedImage?.let { data ->
            val ok = ShareSheetHelper.shareImage(
                context = context,
                imageData = data,
                title = title
            )
            if (!ok) {
                Toast.makeText(context, "暂无可分享的内容", Toast.LENGTH_SHORT).show()
            }
        } ?: run {
            Toast.makeText(context, "卡片生成中，请稍候", Toast.LENGTH_SHORT).show()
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
            renderedImage?.let { data ->
                val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
                Image(
                    bitmap = bitmap.asImageBitmap(),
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
                    modifier = Modifier.fillMaxWidth().height(48.dp),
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
                            // 真正写入系统相册 MediaStore（Pictures/拾忆分享），而非弹分享面板
                            val data = renderedImage
                            if (data == null) {
                                Toast.makeText(context, "卡片生成中，请稍候", Toast.LENGTH_SHORT).show()
                            } else {
                                val ok = ShareSheetHelper.saveToGallery(context, data)
                                ShareSheetHelper.toastSaveResult(context, ok)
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
