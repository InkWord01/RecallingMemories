package com.recallingmemories.ui.timeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.service.AttachmentStore
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryDetailScreen(
    memoryId: String,
    onBackClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    viewModel: MemoryDetailViewModel = hiltViewModel()
) {
    var memory by remember { mutableStateOf<Memory?>(null) }

    LaunchedEffect(memoryId) {
        viewModel.loadMemory(memoryId)
    }

    LaunchedEffect(Unit) {
        viewModel.memory.collect { mem ->
            memory = mem
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    memory?.let {
                        val sdf = SimpleDateFormat("M 月 d 日 · HH:mm", Locale.CHINA)
                        Text(sdf.format(it.createdAt))
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = onShareClick) {
                        Icon(Icons.Default.Share, contentDescription = "分享")
                    }
                }
            )
        }
    ) { innerPadding ->
        memory?.let { mem ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Mood + date header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    mem.moodTag?.let {
                        Text(text = it, style = MaterialTheme.typography.displayMedium)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val dateFormat = SimpleDateFormat("yyyy 年 M 月 d 日 EEEE", Locale.CHINA)
                Text(
                    text = dateFormat.format(mem.createdAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                mem.locationName?.let { location ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Row {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = location,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Text content
                if (mem.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = mem.text,
                        style = MaterialTheme.typography.titleLarge,
                        lineHeight = MaterialTheme.typography.titleLarge.lineHeight
                    )
                }

                // Media gallery
                if (mem.attachments.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    mem.attachments.forEach { attachment ->
                        val imageData = AttachmentStore.loadData(attachment.path)
                        imageData?.let { data ->
                            AsyncImage(
                                model = data,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // People
                if (mem.people.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "和谁在一起",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        mem.people.forEach { person ->
                            Column {
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .width(64.dp)
                                ) {
                                    // Avatar placeholder
                                }
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}
