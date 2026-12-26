package com.recallingmemories.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.MemoryCardPolicy
import com.recallingmemories.ui.theme.AppRadius
import com.recallingmemories.ui.theme.AppSpacing
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryCard(
    memory: Memory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = remember(memory) { MemoryCardPolicy.summarize(memory) }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val timeFormat = SimpleDateFormat("HH:mm", Locale.CHINA)
                Text(
                    text = timeFormat.format(memory.createdAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (summary.isFavorite) {
                        Icon(
                            imageVector = Icons.Outlined.Star,
                            contentDescription = "已收藏",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    summary.weatherText?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    summary.moodText?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (memory.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(AppSpacing.md))
                Text(
                    text = rememberMarkdownText(memory.text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (summary.hasMeta) {
                Spacer(modifier = Modifier.height(AppSpacing.md))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    summary.locationText?.let { location ->
                        InfoChip(
                            icon = Icons.Outlined.LocationOn,
                            text = location,
                            contentDescription = "地点"
                        )
                    }

                    summary.peopleText?.let { people ->
                        InfoChip(
                            icon = Icons.Outlined.People,
                            text = people,
                            contentDescription = "人物"
                        )
                    }

                    summary.musicText?.let { music ->
                        InfoChip(
                            icon = Icons.Outlined.MusicNote,
                            text = music,
                            contentDescription = "背景音乐"
                        )
                    }

                    summary.visibleTags.forEach { tag ->
                        InfoChip(
                            icon = Icons.AutoMirrored.Outlined.Label,
                            text = tag,
                            contentDescription = "标签"
                        )
                    }

                    summary.attachmentLabel?.let { label ->
                        InfoChip(
                            icon = Icons.Outlined.AttachFile,
                            text = label,
                            contentDescription = "附件"
                        )
                    }
                }
            }
        }
    }
}