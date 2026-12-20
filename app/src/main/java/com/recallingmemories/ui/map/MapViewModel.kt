package com.recallingmemories.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.LocationClusterer
import com.recallingmemories.service.LocationService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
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

    /** 没有有效坐标的记忆（未标记地点或仅手动输入了地点文字）。 */
    private val _unlocatedMemories = MutableStateFlow<List<Memory>>(emptyList())
    val unlocatedMemories: StateFlow<List<Memory>> = _unlocatedMemories.asStateFlow()

    private val _currentLocation = MutableStateFlow<CurrentLocation?>(null)
    val currentLocation: StateFlow<CurrentLocation?> = _currentLocation.asStateFlow()

    private val _isLocationLoading = MutableStateFlow(false)
    val isLocationLoading: StateFlow<Boolean> = _isLocationLoading.asStateFlow()

    /** 正在补充地点的记忆 id（用于按钮 loading 态，避免重复提交）。 */
    private val _backfillingMemoryId = MutableStateFlow<String?>(null)
    val backfillingMemoryId: StateFlow<String?> = _backfillingMemoryId.asStateFlow()

    init {
        viewModelScope.launch {
            memoryRepository.getAllWithRelations().collect { entities ->
                // 映射与聚类放到 Default 线程，避免记忆数量多时阻塞主线程。
                val (clusters, unlocated) = withContext(Dispatchers.Default) {
                    val memories = entities.map { MemoryMapper.toDomain(it) }
                    val groups = LocationClusterer.cluster(memories).map { group ->
                        LocationCluster(
                            latitude = group.latitude,
                            longitude = group.longitude,
                            title = group.title,
                            memories = group.memories
                        )
                    }
                    groups to LocationClusterer.unlocated(memories)
                }
                _clusters.value = clusters
                _unlocatedMemories.value = unlocated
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

    /** 重命名一个地点聚合下的全部记忆，只改地点名称并保留坐标。 */
    fun renameLocation(
        cluster: LocationCluster,
        rawNewName: String,
        onResult: (success: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        val normalized = LocationClusterer.normalizeEditableName(rawNewName)
        if (normalized == null) {
            onResult(false, "地点名称不能为空")
            return
        }
        val ids = cluster.memories.map { it.id.toString() }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    memoryRepository.renameLocationForMemories(ids, normalized)
                }
                onResult(
                    true,
                    if (updated > 0) "已重命名为「$normalized」" else "地点名称未变化"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResult(false, "重命名失败，请重试")
            }
        }
    }

    /** 移除一个地点聚合下全部记忆的地点与坐标（不删除记忆本身）。 */
    fun removeLocation(
        cluster: LocationCluster,
        onResult: (success: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        val ids = cluster.memories.map { it.id.toString() }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    memoryRepository.clearLocationForMemories(ids)
                }
                onResult(true, "已移除「${cluster.title}」的 $updated 条记忆地点")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResult(false, "移除地点失败，请重试")
            }
        }
    }

    /**
     * 把一条无地点记忆补充到当前位置：重新获取一次当前位置，仅更新地点字段，
     * 不触碰人物、附件、标签等既有数据。
     */
    fun backfillWithCurrentLocation(
        memory: Memory,
        onResult: (success: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        if (_backfillingMemoryId.value != null) return
        val memoryId = memory.id.toString()
        _backfillingMemoryId.value = memoryId
        viewModelScope.launch {
            try {
                val location = locationService.requestCurrentLocation()
                if (location == null) {
                    onResult(false, "未获取到当前位置，请检查定位权限与定位开关")
                    return@launch
                }
                _currentLocation.value = CurrentLocation(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    address = location.name
                )
                if (memoryRepository.getByIdWithRelations(memoryId) == null) {
                    onResult(false, "这条记忆已不存在")
                    return@launch
                }
                val name = location.name?.trim()?.takeIf { it.isNotBlank() }
                memoryRepository.updateLocation(
                    id = memoryId,
                    locationName = name,
                    latitude = location.latitude,
                    longitude = location.longitude
                )
                val display = name ?: String.format(
                    Locale.CHINA,
                    "%.5f, %.5f",
                    location.latitude,
                    location.longitude
                )
                onResult(true, "已补录到当前位置：$display")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResult(false, "补录失败，请重试")
            } finally {
                if (_backfillingMemoryId.value == memoryId) {
                    _backfillingMemoryId.value = null
                }
            }
        }
    }
}