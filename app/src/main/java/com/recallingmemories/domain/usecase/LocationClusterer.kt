package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import java.util.Locale
import kotlin.math.roundToLong

/** 足迹地图上的一个地点聚合结果。 */
data class LocationGroup(
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val memories: List<Memory>
)

/**
 * 足迹地点聚类与无地点记忆提取的纯计算逻辑。
 *
 * - 有地点名称的记忆按“归一化名称”合并，即使多次选点坐标略有偏差也聚合到同一个地点；
 * - 没有地点名称但有坐标的记忆按 4 位小数精度坐标分桶；
 * - 纬度/经度缺失或非法的记忆归入“无地点记忆”，可在足迹页补充到当前位置。
 */
object LocationClusterer {
    private val NAME_SEPARATOR_REGEX = Regex("[\\s·•・]+")

    fun hasCoordinate(memory: Memory): Boolean {
        val lat = memory.latitude ?: return false
        val lon = memory.longitude ?: return false
        return lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
    }

    /** 无地点记忆按记录时间倒序返回。 */
    fun unlocated(memories: List<Memory>): List<Memory> =
        memories.filter { !hasCoordinate(it) }.sortedByDescending { it.createdAt }

    /** 在无地点记忆中按空白拆词搜索（全部词命中正文或原文字地点，忽略大小写）；空查询返回原列表。 */
    fun searchUnlocated(memories: List<Memory>, query: String): List<Memory> {
        val tokens = query.trim().lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return memories
        return memories.filter { memory ->
            val haystack = buildString {
                append(memory.text)
                memory.locationName?.let { append(" ").append(it) }
            }.lowercase(Locale.ROOT)
            tokens.all { haystack.contains(it) }
        }
    }

    /** 将带坐标的记忆聚合为地点列表，按记忆条数降序、地点名称升序排列。 */
    fun cluster(memories: List<Memory>): List<LocationGroup> {
        val buckets = mutableMapOf<String, MutableList<Memory>>()

        for (memory in memories) {
            if (!hasCoordinate(memory)) continue
            val lat = memory.latitude!!
            val lon = memory.longitude!!
            val name = memory.locationName?.trim()?.takeIf { it.isNotBlank() }
            val key = if (name != null) {
                "name:${normalizeName(name)}"
            } else {
                "coord:${(lat * 10000).roundToLong()}_${(lon * 10000).roundToLong()}"
            }
            buckets.getOrPut(key) { mutableListOf() }.add(memory)
        }

        return buckets.values.map { items ->
            val namedTitle = items.firstNotNullOfOrNull { memory ->
                memory.locationName?.trim()?.takeIf { it.isNotBlank() }
            }
            val avgLat = items.mapNotNull { it.latitude }.average()
            val avgLon = items.mapNotNull { it.longitude }.average()
            LocationGroup(
                latitude = avgLat,
                longitude = avgLon,
                title = namedTitle ?: String.format(Locale.CHINA, "%.4f, %.4f", avgLat, avgLon),
                memories = items.sortedByDescending { it.createdAt }
            )
        }.sortedWith(
            compareByDescending<LocationGroup> { it.memories.size }
                .thenBy { it.title }
        )
    }

    /** 地点名称归一化：忽略大小写、空白与常见间隔点，避免同一地点因写法差异拆成两个标记。 */
    fun normalizeName(name: String): String =
        name.trim().lowercase(Locale.ROOT).replace(NAME_SEPARATOR_REGEX, "")

    /**
     * 地点搜索匹配：空查询返回全部；否则按归一化后的名称做不区分大小写/空白/间隔点的包含匹配。
     */
    fun matchesQuery(title: String, query: String): Boolean {
        val normalizedQuery = normalizeName(query)
        return normalizedQuery.isEmpty() || normalizeName(title).contains(normalizedQuery)
    }

    /** 按地点名称筛选聚类结果，保持原有排序不变。 */
    fun search(groups: List<LocationGroup>, query: String): List<LocationGroup> =
        groups.filter { matchesQuery(it.title, query) }

    /** 地点重命名输入清洗：去除首尾空白、合并连续空白并折叠为一个空格，空名称返回 null。 */
    fun normalizeEditableName(raw: String): String? =
        raw.trim().replace(Regex("\\s+"), " ").takeIf { it.isNotEmpty() }
}