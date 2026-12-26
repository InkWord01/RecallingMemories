package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.recallingmemories.service.AttachmentStore
import java.io.File

/**
 * 圆形头像：优先显示 [imagePath] 或 [thumbnailData] 指向的图片，无图则用姓名首字 + 哈希色块。
 *
 * imagePath 可为绝对路径或相对 AttachmentStore 根目录的文件名。
 */
@Composable
fun AvatarView(
    name: String,
    imagePath: String? = null,
    thumbnailData: ByteArray? = null,
    modifier: Modifier = Modifier
) {
    val initial = name.firstOrNull()?.toString() ?: "?"
    val hue = (name.hashCode() % 360).toFloat().let {
        if (it < 0) it + 360f else it
    } / 360f

    // 解析头像文件（Coil 异步加载，避免主线程磁盘 IO）。thumbnailData 优先（内存字节）。
    val imageModel = remember(imagePath, thumbnailData) {
        when {
            thumbnailData != null -> thumbnailData
            !imagePath.isNullOrBlank() -> runCatching {
                val f = if (File(imagePath).isAbsolute) File(imagePath) else File(AttachmentStore.getRootDir(), imagePath)
                if (f.exists()) f else null
            }.getOrNull()
            else -> null
        }
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.hsv(hue * 360f, 0.36f, 0.62f)),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = initial,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
