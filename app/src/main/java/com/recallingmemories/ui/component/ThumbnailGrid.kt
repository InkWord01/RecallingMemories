package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.service.AttachmentStore

@Composable
fun ThumbnailGrid(
    attachments: List<Attachment>,
    modifier: Modifier = Modifier,
    onThumbnailClick: ((Attachment) -> Unit)? = null
) {
    val columns = when {
        attachments.isEmpty() -> 1
        attachments.size == 1 -> 1
        attachments.size <= 4 -> 2
        else -> 3
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(attachments.take(9)) { attachment ->
            ThumbnailItem(
                attachment = attachment,
                onClick = { onThumbnailClick?.invoke(attachment) }
            )
        }
    }
}

@Composable
private fun ThumbnailItem(
    attachment: Attachment,
    onClick: () -> Unit
) {
    var imageData by remember { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(attachment.id) {
        imageData = AttachmentStore.loadData(attachment.path)
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        imageData?.let { data ->
            AsyncImage(
                model = data,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        if (attachment.kind == Attachment.Kind.VIDEO) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "视频",
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
