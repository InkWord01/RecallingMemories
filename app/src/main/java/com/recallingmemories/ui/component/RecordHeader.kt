package com.recallingmemories.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.ui.theme.AppSpacing

@Composable
fun RecordHeader(
    modifier: Modifier = Modifier,
    onSearchClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    // 渲染在「更多」按钮处的附加内容（如下拉菜单），便于菜单锚定到该按钮。
    moreContent: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // 顶部 padding 收紧，使「拾忆」标题紧贴状态栏，避免与 Scaffold 的
            // 状态栏 inset 叠加后产生异常空白抬头。
            .padding(
                start = AppSpacing.lg,
                end = AppSpacing.md,
                top = AppSpacing.xs,
                bottom = AppSpacing.sm
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "拾忆",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onBackground
        )

        if (onSearchClick != null) {
            HeaderIconButton(
                onClick = onSearchClick,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "搜索",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            )
        }

        if (onSearchClick != null && (onMoreClick != null || moreContent != null)) {
            Spacer(modifier = Modifier.width(4.dp))
        }

        if (onMoreClick != null || moreContent != null) {
            Box {
                HeaderIconButton(
                    onClick = onMoreClick ?: {},
                    icon = {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "更多",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                )
                moreContent?.invoke()
            }
        }
    }
}

/**
 * 视觉 38dp，触控热区扩大到 48dp，满足移动端最小点击热区要求。
 */
@Composable
private fun HeaderIconButton(
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
            }
        }
    }
}