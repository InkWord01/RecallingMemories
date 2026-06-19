package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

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

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.hsv(hue * 360f, 0.5f, 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
