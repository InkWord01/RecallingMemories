package com.recallingmemories.ui.timeline

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.ui.component.MemoryCard

@Composable
fun MemoryRow(
    memory: Memory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MemoryCard(
        memory = memory,
        onClick = onClick,
        modifier = modifier
    )
}
