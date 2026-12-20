package com.recallingmemories.domain.usecase

/**
 * 搜索结果关键词高亮的纯文本匹配逻辑：
 * 与搜索一致按空白拆分为多个关键词，大小写不敏感，重叠区间优先保留更长的关键词。
 */
object SearchHighlightPolicy {

    fun tokens(query: String): List<String> {
        return query.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    fun matches(text: String, query: String): Boolean = matchRanges(text, query).isNotEmpty()

    /** 返回 text 中所有命中关键词的非重叠区间（左闭右闭），按起点升序。 */
    fun matchRanges(text: String, query: String): List<IntRange> {
        if (text.isEmpty()) return emptyList()
        val tokens = tokens(query).sortedByDescending { it.length }
        if (tokens.isEmpty()) return emptyList()
        val ranges = mutableListOf<IntRange>()
        for (token in tokens) {
            var start = 0
            while (start <= text.length - token.length) {
                val idx = text.indexOf(token, start, ignoreCase = true)
                if (idx < 0) break
                val candidate = idx until (idx + token.length)
                if (ranges.none { it.overlaps(candidate) }) {
                    ranges.add(candidate)
                }
                start = idx + token.length
            }
        }
        return ranges.sortedBy { it.first }
    }

    private fun IntRange.overlaps(other: IntRange): Boolean =
        first <= other.last && other.first <= last
}