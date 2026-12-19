package com.recallingmemories.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.service.LocationService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class LocationCluster(
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val memories: List<Memory>
)

data class CurrentLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String?
)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val locationService: LocationService
) : ViewModel() {

    private val _clusters = MutableStateFlow<List<LocationCluster>>(emptyList())
    val clusters: StateFlow<List<LocationCluster>> = _clusters.asStateFlow()

    private val _currentLocation = MutableStateFlow<CurrentLocation?>(null)
    val currentLocation: StateFlow<CurrentLocation?> = _currentLocation.asStateFlow()

    private val _isLocationLoading = MutableStateFlow(false)
    val isLocationLoading: StateFlow<Boolean> = _isLocationLoading.asStateFlow()

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                // 映射与聚类放到 Default 线程，避免记忆数量多时阻塞主线程。
                val clusters = withContext(Dispatchers.Default) {
                    val memories = entities.map { MemoryMapper.toDomain(it) }
                    clusterMemories(memories)
                }
                _clusters.value = clusters
            }
        }
        fetchCurrentLocation()
    }

    fun fetchCurrentLocation() {
        if (_isLocationLoading.value) return
        viewModelScope.launch {
            _isLocationLoading.value = true
            try {
                // requestCurrentLocation 已优先返回高德 POI/地址，仅在缺失时用 Geocoder 兜底。
                val location = locationService.requestCurrentLocation()
                if (location != null) {
                    _currentLocation.value = CurrentLocation(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        address = location.name
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                _isLocationLoading.value = false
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