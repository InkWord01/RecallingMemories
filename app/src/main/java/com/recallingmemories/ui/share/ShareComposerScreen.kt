package com.recallingmemories.ui.share

import android.content.Intent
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
import androidx.compose.material.icons.filled.ArrowBack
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("分享卡片") },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "关闭")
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
                // WeChat share buttons (placeholder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { /* TODO: Share to WeChat friend */ },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.recallingmemories.ui.theme.WeChatGreen
                        )
                    ) {
                        Text("好友")
                    }
                    Button(
                        onClick = { /* TODO: Share to WeChat timeline */ },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.recallingmemories.ui.theme.WeChatGreen
                        )
                    ) {
                        Text("朋友圈")
                    }
                    Button(
                        onClick = { /* TODO: Share to WeChat favorite */ },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.recallingmemories.ui.theme.WeChatGreen
                        )
                    ) {
                        Text("收藏")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            // TODO: Save to album
                            Toast.makeText(context, "已保存到相册", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("保存到相册")
                    }
                    Button(
                        onClick = {
                            // System share
                            renderedImage?.let { data ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/jpeg"
                                    putExtra(Intent.EXTRA_STREAM, data)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "分享到"))
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("更多")
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
