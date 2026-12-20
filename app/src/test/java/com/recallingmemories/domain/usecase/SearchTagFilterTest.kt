package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.SearchFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SearchTagFilterTest {

    private fun memory(
        label: String,
        tags: List<String> = emptyList(),
        mood: String? = null,
        people: List<Person> = emptyList()
    ) = Memory(
        id = UUID.randomUUID(),
        text = label,
        tags = tags,
        moodTag = mood,
        people = people
    )

    @Test
    fun tagFilter_matchesAnySelectedTagWithinSameDimension() {
        val memories = listOf(
            memory("a", tags = listOf("旅行", "朋友")),
            memory("b", tags = listOf("美食")),
            memory("c", tags = listOf("工作"))
        )
        val result = SearchMemoriesUseCase()(
            memories = memories,
            tags = setOf("旅行", "美食")
        )
        assertEquals(setOf("a", "b"), result.map { it.text }.toSet())
    }

    @Test
    fun tagFilter_combinesWithMoodAndPersonUsingAnd() {
        val alice = Person(name = "小美")
        val memories = listOf(
            memory("a", tags = listOf("旅行"), mood = "开心", people = listOf(alice)),
            memory("b", tags = listOf("旅行"), mood = "平静", people = listOf(alice)),
            memory("c", tags = listOf("旅行"), mood = "开心"),
            memory("d", tags = listOf("美食"), mood = "开心", people = listOf(alice))
        )
        val result = SearchMemoriesUseCase()(
            memories = memories,
            tags = setOf("旅行"),
            moodTags = setOf("开心"),
            personIds = setOf(alice.id.toString())
        )
        assertEquals(listOf("a"), result.map { it.text })
    }

    @Test
    fun blankSelectedTags_doNotFilterMemories() {
        val memories = listOf(
            memory("a", tags = listOf("旅行")),
            memory("b", tags = emptyList())
        )
        val result = SearchMemoriesUseCase()(
            memories = memories,
            tags = setOf("", "   ")
        )
        assertEquals(setOf("a", "b"), result.map { it.text }.toSet())
    }

    @Test
    fun activeCount_includesSelectedTags() {
        val filters = SearchFilters(tags = setOf("旅行", "朋友"))
        assertEquals(2, filters.activeCount)
        assertTrue(filters.isActive)
        assertFalse(SearchFilters().isActive)
    }
}