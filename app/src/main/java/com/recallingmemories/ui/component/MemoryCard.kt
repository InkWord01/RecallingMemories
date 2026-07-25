package com.recallingmemories.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.ui.theme.AppElevation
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
    ElevatedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = AppElevation.card)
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

                memory.moodTag?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (memory.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(AppSpacing.md))
                Text(
                    text = memory.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val hasMeta = memory.locationName != null ||
                memory.people.isNotEmpty() ||
                memory.tags.isNotEmpty() ||
                memory.attachments.isNotEmpty()

            if (hasMeta) {
                Spacer(modifier = Modifier.height(AppSpacing.md))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    memory.locationName?.let { location ->
                        InfoChip(
                            icon = Icons.Default.LocationOn,
                            text = location,
                            contentDescription = "地点"
                        )
                    }

                    if (memory.people.isNotEmpty()) {
                        val names = memory.people.take(3).joinToString("、") { it.name }
                        val suffix = if (memory.people.size > 3) "等${memory.people.size}人" else ""
                        InfoChip(
                            icon = Icons.Default.People,
                            text = names + suffix,
                            contentDescription = "人物"
                        )
                    }

                    memory.tags.take(3).forEach { tag ->
                        InfoChip(
                            icon = Icons.AutoMirrored.Filled.Label,
                            text = tag,
                            contentDescription = "标签"
                        )
                    }

                    if (memory.attachments.isNotEmpty()) {
                        InfoChip(
                            icon = Icons.Default.AttachFile,
                            text = "${memory.attachments.size} 个附件",
                            contentDescription = "附件"
                        )
                    }
                }
            }
        }
    }
}
