package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHighlightPolicyTest {

    @Test
    fun matchRanges_highlightsAllWhitespaceTokensIgnoringCase() {
        val text = "今天和朋友去Java咖啡馆，下午天气真好"
        val ranges = SearchHighlightPolicy.matchRanges(text, "java  天气  朋友")
        assertEquals(listOf("Java", "天气", "朋友"), ranges.map { text.substring(it.first, it.last + 1) }.sorted())
        assertEquals(ranges.sortedBy { it.first }, ranges)
    }

    @Test
    fun matchRanges_prefersLongerOverlappingTokenAndSkipsOverlap() {
        val text = "Java 与 JavaScript"
        val ranges = SearchHighlightPolicy.matchRanges(text, "javascript java va")
        // 更长的 java / javascript 先匹配，内部短词 va 不重复高亮
        assertEquals(listOf(0..3, 7..16), ranges)
    }

    @Test
    fun matchRanges_returnsEmptyForBlankQueryOrNoMatch() {
        val text = "平凡的一天"
        assertTrue(SearchHighlightPolicy.matchRanges(text, "").isEmpty())
        assertTrue(SearchHighlightPolicy.matchRanges(text, "   ").isEmpty())
        assertTrue(SearchHighlightPolicy.matchRanges(text, "旅行").isEmpty())
        assertTrue(SearchHighlightPolicy.matchRanges("", "任何").isEmpty())
    }

    @Test
    fun matches_detectsKeywordInAnyField() {
        assertTrue(SearchHighlightPolicy.matches("标签：旅行", "旅行"))
        assertTrue(SearchHighlightPolicy.matches("小美", "小"))
        assertFalse(SearchHighlightPolicy.matches("小美", "小周"))
    }
}