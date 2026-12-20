package com.recallingmemories.domain.model

import java.util.UUID

enum class SearchDatePreset(val label: String) {
    ALL("全部时间"),
    LAST_7_DAYS("近 7 天"),
    LAST_30_DAYS("近 30 天"),
    THIS_MONTH("本月"),
    THIS_YEAR("今年")
}

enum class SearchSortOrder(val label: String) {
    /** 关键词相关度，用于纯逻辑默认排序与已有调用方兼容。 */
    RELEVANCE("相关度"),
    NEWEST("最新优先"),
    FAVORITES_FIRST("收藏优先"),
    OLDEST("最早优先"),
    MOST_ATTACHMENTS("最多附件")
}

data class SearchFilters(
    val moodTags: Set<String> = emptySet(),
    val personIds: Set<String> = emptySet(),
    /** 标签筛选，同维度内 OR（任一标签命中），与心情/人物等其他维度 AND。 */
    val tags: Set<String> = emptySet(),
    val requireAttachments: Boolean = false,
    val requireLocation: Boolean = false,
    val favoritesOnly: Boolean = false,
    /** 天气 code 多选筛选（WeatherOptions.code），同维度内 OR，与其他维度 AND。 */
    val weatherCodes: Set<String> = emptySet(),
    val datePreset: SearchDatePreset = SearchDatePreset.ALL
) {
    /** 已选筛选数量：每个已选心情/人物/标签/天气各计 1 项，其余开关与时间范围各计 1 项。 */
    val activeCount: Int
        get() = moodTags.size + personIds.size + tags.size + weatherCodes.size + listOf(
            requireAttachments,
            requireLocation,
            favoritesOnly,
            datePreset != SearchDatePreset.ALL
        ).count { it }

    val isActive: Boolean get() = activeCount > 0
}

/** 保存的常用搜索条件，可一键恢复关键词、筛选与排序。 */
data class SavedSearch(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val keyword: String = "",
    val filters: SearchFilters = SearchFilters(),
    val sortOrder: SearchSortOrder = SearchSortOrder.NEWEST,
    val createdAt: Long = System.currentTimeMillis()
)