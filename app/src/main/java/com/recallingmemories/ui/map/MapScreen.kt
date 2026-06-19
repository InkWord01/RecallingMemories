package com.recallingmemories.ui.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onMemoryClick: (String) -> Unit = {},
    viewModel: MapViewModel = hiltViewModel()
) {
    val clusters by viewModel.clusters.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("足迹") },
                actions = {
                    IconButton(onClick = { /* TODO: Recenter */ }) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "聚焦所有足迹"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (clusters.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "还没有足迹",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "记录时给个定位，这里就会浮出旅程的地图。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Map view placeholder - would integrate with Google Maps or AMap
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("地图视图 - 需要集成高德或 Google Maps SDK")
            }
        }
    }
}
