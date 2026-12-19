package com.recallingmemories.domain.usecase

/**
 * 最近搜索关键词的纯计算策略：去空白、忽略大小写去重、最新置顶、最多保留 10 条。
 */
object SearchHistoryPolicy {
    const val MAX_RECENT = 10

    fun normalize(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun add(existing: List<String>, keyword: String, max: Int = MAX_RECENT): List<String> {
        val normalized = normalize(keyword)
        if (normalized.isBlank()) return existing
        val limit = max.coerceAtLeast(1)
        val result = mutableListOf(normalized)
        existing.forEach { raw ->
            val item = normalize(raw)
            if (item.isNotBlank() && result.none { it.equals(item, ignoreCase = true) }) {
                result.add(item)
            }
        }
        return result.take(limit)
    }

    fun remove(existing: List<String>, keyword: String): List<String> {
        val normalized = normalize(keyword)
        if (normalized.isBlank()) return existing
        return existing.filterNot { normalize(it).equals(normalized, ignoreCase = true) }
    }
}