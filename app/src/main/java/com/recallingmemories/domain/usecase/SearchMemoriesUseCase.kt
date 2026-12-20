package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.SearchSortOrder
import com.recallingmemories.domain.model.WeatherOptions
import javax.inject.Inject

class SearchMemoriesUseCase @Inject constructor() {
    operator fun invoke(
        memories: List<Memory>,
        keyword: String = "",
        personIds: Set<String> = emptySet(),
        moodTag: String? = null,
        moodTags: Set<String> = emptySet(),
        tags: Set<String> = emptySet(),
        locationName: String? = null,
        requireAttachments: Boolean = false,
        requireLocation: Boolean = false,
        favoritesOnly: Boolean = false,
        weatherCodes: Set<String> = emptySet(),
        dateRange: ClosedRange<Long>? = null,
        sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE
    ): List<Memory> {
        val tokens = keyword.split("\\s+".toRegex()).filter { it.isNotBlank() }
        val selectedMoods = buildSet {
            moodTag?.takeIf { it.isNotBlank() }?.let { add(it) }
            addAll(moodTags.filter { it.isNotBlank() })
        }

        val selectedTags = tags.filter { it.isNotBlank() }.toSet()
        val selectedWeatherCodes = weatherCodes.mapNotNull { WeatherOptions.fromCode(it)?.code }.toSet()

        // 同维度内 OR（多个心情/多个人物/多个标签任一命中），不同维度之间 AND（逐项过滤）。
        val filtered = memories.filter { memory ->
            if (tokens.isNotEmpty()) {
                val haystack = buildString {
                    append(memory.text)
                    memory.locationName?.let { append(" $it") }
                    memory.moodTag?.let { append(" $it") }
                    WeatherOptions.fromCode(memory.weatherIcon)?.let { append(" ${it.label}") }
                    memory.tags.forEach { append(" $it") }
                    memory.people.forEach { append(" ${it.name}") }
                }
                if (!tokens.all { haystack.contains(it, ignoreCase = true) }) return@filter false
            }

            if (personIds.isNotEmpty()) {
                val memoryPeopleIds = memory.people.map { it.id.toString() }.toSet()
                if (personIds.none { it in memoryPeopleIds }) return@filter false
            }

            if (selectedMoods.isNotEmpty() && memory.moodTag !in selectedMoods) return@filter false
            if (selectedTags.isNotEmpty() && memory.tags.none { it in selectedTags }) return@filter false
            locationName?.let { if (memory.locationName != it) return@filter false }

            if (requireAttachments && memory.attachments.isEmpty()) return@filter false
            if (requireLocation && memory.locationName.isNullOrBlank()) return@filter false
            if (favoritesOnly && !memory.isFavorite) return@filter false
            if (selectedWeatherCodes.isNotEmpty()) {
                val memoryWeatherCode = WeatherOptions.fromCode(memory.weatherIcon)?.code
                if (memoryWeatherCode !in selectedWeatherCodes) return@filter false
            }

            dateRange?.let { range ->
                val time = memory.createdAt.time
                if (time !in range) return@filter false
            }

            true
        }

        return when (sortOrder) {
            SearchSortOrder.RELEVANCE -> filtered.sortedWith(
                compareByDescending<Memory> { it.score(tokens) }
                    .thenByDescending { it.createdAt.time }
            )
            SearchSortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt.time }
            SearchSortOrder.FAVORITES_FIRST -> filtered.sortedWith(
                compareByDescending<Memory> { it.isFavorite }
                    .thenByDescending { it.createdAt.time }
            )
            SearchSortOrder.OLDEST -> filtered.sortedBy { it.createdAt.time }
            SearchSortOrder.MOST_ATTACHMENTS -> filtered.sortedWith(
                compareByDescending<Memory> { it.attachments.size }
                    .thenByDescending { it.createdAt.time }
            )
        }
    }

    private fun Memory.score(tokens: List<String>): Int {
        if (tokens.isEmpty()) return 0
        var score = 0
        for (token in tokens) {
            if (text.contains(token, ignoreCase = true)) score += 5
            if (locationName?.contains(token, ignoreCase = true) == true) score += 3
            if (tags.any { it.contains(token, ignoreCase = true) }) score += 4
            if (people.any { it.name.contains(token, ignoreCase = true) }) score += 4
            if (moodTag?.contains(token, ignoreCase = true) == true) score += 2
            if (WeatherOptions.fromCode(weatherIcon)?.label?.contains(token, ignoreCase = true) == true) {
                score += 2
            }
        }
        return score
    }
}