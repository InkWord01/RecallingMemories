package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.SearchDatePreset
import com.recallingmemories.domain.model.SearchFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHistoryPolicyTest {

    @Test
    fun addKeepsNewestFirstAndCapsAtTen() {
        var history = emptyList<String>()
        (1..12).forEach { index ->
            history = SearchHistoryPolicy.add(history, "关键词$index")
        }

        assertEquals(10, history.size)
        assertEquals("关键词12", history.first())
        assertEquals(listOf("关键词12", "关键词11", "关键词10"), history.take(3))
        assertEquals("关键词3", history.last())
    }

    @Test
    fun addDeduplicatesIgnoringCaseAndMovesExistingToFront() {
        val history = listOf("Beach", "旅行", "海边")

        val updated = SearchHistoryPolicy.add(history, "  beach  ")

        assertEquals(listOf("beach", "旅行", "海边"), updated)
    }

    @Test
    fun addIgnoresBlankAndRemoveDeletesMatchingKeyword() {
        val history = listOf("海边", "旅行", "工作")

        assertEquals(history, SearchHistoryPolicy.add(history, "   "))
        assertEquals(listOf("海边", "工作"), SearchHistoryPolicy.remove(history, "旅行"))
        assertEquals(emptyList<String>(), SearchHistoryPolicy.remove(listOf("海边"), "海边"))
        assertEquals(history, SearchHistoryPolicy.remove(history, "不存在"))
    }

    @Test
    fun filtersActiveCountCountsEachSelectedMoodAndPerson() {
        val filters = SearchFilters(
            moodTags = setOf("平静", "激动"),
            personIds = setOf("person-1"),
            requireAttachments = true,
            datePreset = SearchDatePreset.LAST_7_DAYS
        )

        assertEquals(5, filters.activeCount)
        assertTrue(filters.isActive)
        assertEquals(0, SearchFilters().activeCount)
    }
}