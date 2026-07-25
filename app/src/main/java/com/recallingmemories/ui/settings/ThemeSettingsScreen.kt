package com.recallingmemories.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.ui.theme.AppTheme
import com.recallingmemories.ui.theme.ThemeManager

data class ThemePreview(
    val theme: AppTheme,
    val colors: List<Color>,
    val emoji: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsScreen(
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentTheme by ThemeManager.currentTheme.collectAsState()

    val themePreviews = listOf(
        ThemePreview(AppTheme.FRESH, listOf(Color(0xFF6C9CFF), Color(0xFFFAFBFE), Color(0xFFE8F0FF)), "🌿"),
        ThemePreview(AppTheme.WARM, listOf(Color(0xFFFF8C5A), Color(0xFFFFF9F0), Color(0xFFFFF0E6)), "☀️"),
        ThemePreview(AppTheme.SAKURA, listOf(Color(0xFFFF87A8), Color(0xFFFFF8FA), Color(0xFFFFE8EF)), "🌸"),
        ThemePreview(AppTheme.MINT, listOf(Color(0xFF4ECDC4), Color(0xFFF5FBF8), Color(0xFFE0F7F5)), "🍃"),
        ThemePreview(AppTheme.NIGHT, listOf(Color(0xFF7B8CFF), Color(0xFF1A1C2C), Color(0xFF303555)), "🌙"),
        ThemePreview(AppTheme.GLACIER, listOf(Color(0xFF5B9FE6), Color(0xFFF0F6FF), Color(0xFFE0EEFF)), "❄️"),
        ThemePreview(AppTheme.CHOCO, listOf(Color(0xFFC8956C), Color(0xFFFDF5EB), Color(0xFFFCEEE0)), "🍫"),
        ThemePreview(AppTheme.SUNSET, listOf(Color(0xFFFF7043), Color(0xFFFFF8F5), Color(0xFFFFE8DE)), "🌅"),
        ThemePreview(AppTheme.NIGHT_GOLD, listOf(Color(0xFFD4A053), Color(0xFF12110F), Color(0xFF1C1A16)), "✨")
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("主题设置") },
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
                .padding(16.dp)
        ) {
            Text(
                text = "选择你喜欢的主题",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "当前主题: ${currentTheme.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(themePreviews) { preview ->
                    ThemeCard(
                        preview = preview,
                        isSelected = currentTheme == preview.theme,
                        onClick = {
                            ThemeManager.setTheme(context, preview.theme)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(
    preview: ThemePreview,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(preview.colors[1])
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, preview.colors[0], RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(preview.colors[2]),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = preview.emoji,
                fontSize = 24.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = preview.theme.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = preview.colors[0]
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = preview.theme.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (isSelected) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(preview.colors[0]),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "已选择",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}