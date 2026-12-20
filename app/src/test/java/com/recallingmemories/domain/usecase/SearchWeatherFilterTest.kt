package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.SearchFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SearchWeatherFilterTest {

    private fun memory(label: String, weather: String?, favorite: Boolean = false) = Memory(
        id = UUID.randomUUID(),
        text = label,
        weatherIcon = weather,
        isFavorite = favorite
    )

    @Test
    fun weatherFilter_matchesAnySelectedCodeWithinSameDimension() {
        val memories = listOf(
            memory("sunny", "sunny"),
            memory("rain", "rain"),
            memory("snow", "snow"),
            memory("none", null)
        )
        val result = SearchMemoriesUseCase()(
            memories = memories,
            weatherCodes = setOf("sunny", "rain")
        )
        assertEquals(setOf("sunny", "rain"), result.map { it.text }.toSet())
    }

    @Test
    fun weatherFilter_combinesWithOtherDimensionsAndIgnoresUnknownCodes() {
        val memories = listOf(
            memory("a", "sunny", favorite = true),
            memory("b", "sunny", favorite = false),
            memory("c", "rain", favorite = true),
            memory("d", "legacy-unknown", favorite = true)
        )
        val result = SearchMemoriesUseCase()(
            memories = memories,
            weatherCodes = setOf(" SUNNY ", "unknown-code"),
            favoritesOnly = true
        )
        assertEquals(listOf("a"), result.map { it.text })
    }

    @Test
    fun activeCount_includesSelectedWeatherCodes() {
        val filters = SearchFilters(weatherCodes = setOf("sunny", "rain"))
        assertEquals(2, filters.activeCount)
        assertTrue(filters.isActive)
        assertFalse(SearchFilters().isActive)
        assertEquals(2, SearchFilters(weatherCodes = setOf("sunny"), tags = setOf("旅行")).activeCount)
    }
}