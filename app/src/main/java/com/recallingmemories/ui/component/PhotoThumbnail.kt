package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.fillMaxSize
import coil.compose.AsyncImage
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.service.ThumbnailGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 照片加载：优先已有缩略图，缺失时显示原图并在 IO 线程补生成 512px 缩略图后切换，
 * 避免列表/网格直接解码原始大图导致内存峰值与滚动掉帧。
 */
@Composable
fun PhotoThumbnail(
    path: String,
    thumbnailPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val sourceFile = remember(path) { AttachmentStore.resolveFile(path) }
    val initialModel = remember(path, thumbnailPath) {
        val storedThumb = thumbnailPath?.takeIf { it.isNotBlank() }?.let { raw ->
            if (File(raw).isAbsolute) File(raw) else File(AttachmentStore.getRootDir(), raw)
        }
        if (storedThumb != null && storedThumb.exists() && storedThumb.length() > 0L) storedThumb else sourceFile
    }
    var model by remember(path, thumbnailPath) { mutableStateOf<File?>(initialModel) }
    var failed by remember(path) { mutableStateOf(false) }

    LaunchedEffect(path, thumbnailPath) {
        if (!sourceFile.exists()) {
            failed = true
            return@LaunchedEffect
        }
        val thumb = withContext(Dispatchers.IO) {
            ThumbnailGenerator.ensureForAttachment(context, sourceFile, thumbnailPath)
        }
        if (thumb != null && thumb.exists()) {
            model = thumb
            failed = false
        }
    }

    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (!failed) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
        }
    }
}
