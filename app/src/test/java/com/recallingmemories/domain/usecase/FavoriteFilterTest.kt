package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.SearchFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FavoriteFilterTest {

    @Test
    fun favoritesOnly_returnsOnlyFavoriteMemories() {
        val memories = listOf(
            Memory(id = UUID.randomUUID(), text = "a", isFavorite = true),
            Memory(id = UUID.randomUUID(), text = "b", isFavorite = false),
            Memory(id = UUID.randomUUID(), text = "c", isFavorite = true)
        )
        val result = SearchMemoriesUseCase()(
            memories = memories,
            favoritesOnly = true
        )
        assertEquals(setOf("a", "c"), result.map { it.text }.toSet())
        assertEquals(3, SearchMemoriesUseCase()(memories = memories).size)
    }

    @Test
    fun favoritesOnly_combinesWithOtherFilters() {
        val memories = listOf(
            Memory(id = UUID.randomUUID(), text = "a", isFavorite = true, tags = listOf("旅行")),
            Memory(id = UUID.randomUUID(), text = "b", isFavorite = true, tags = listOf("美食")),
            Memory(id = UUID.randomUUID(), text = "c", isFavorite = false, tags = listOf("旅行"))
        )
        val result = SearchMemoriesUseCase()(
            memories = memories,
            tags = setOf("旅行"),
            favoritesOnly = true
        )
        assertEquals(listOf("a"), result.map { it.text })
    }

    @Test
    fun activeCount_includesFavoritesOnly() {
        val filters = SearchFilters(favoritesOnly = true)
        assertEquals(1, filters.activeCount)
        assertTrue(filters.isActive)
        assertEquals(2, SearchFilters(favoritesOnly = true, requireAttachments = true).activeCount)
    }
}