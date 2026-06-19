package com.recallingmemories.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LocationCluster(
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val memories: List<Memory>
)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository
) : ViewModel() {

    private val _clusters = MutableStateFlow<List<LocationCluster>>(emptyList())
    val clusters: StateFlow<List<LocationCluster>> = _clusters.asStateFlow()

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                val memories = entities.map { MemoryMapper.toDomain(it) }
                _clusters.value = clusterMemories(memories)
            }
        }
    }

    private fun clusterMemories(memories: List<Memory>): List<LocationCluster> {
        val buckets = mutableMapOf<String, MutableList<Memory>>()

        for (memory in memories) {
            val lat = memory.latitude ?: continue
            val lon = memory.longitude ?: continue
            val key = "${(lat * 10000).toLong()}_${(lon * 10000).toLong()}"
            buckets.getOrPut(key) { mutableListOf() }.add(memory)
        }

        return buckets.map { (_, items) ->
            val avgLat = items.mapNotNull { it.latitude }.average()
            val avgLon = items.mapNotNull { it.longitude }.average()
            val title = items.first().locationName
                ?: String.format("%.4f, %.4f", avgLat, avgLon)

            LocationCluster(
                latitude = avgLat,
                longitude = avgLon,
                title = title,
                memories = items.sortedByDescending { it.createdAt }
            )
        }.sortedByDescending { it.memories.size }
    }
}
