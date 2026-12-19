package com.recallingmemories.domain.usecase

import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import javax.inject.Inject

class SearchMemoriesUseCase @Inject constructor() {
    operator fun invoke(
        memories: List<Memory>,
        keyword: String = "",
        personIds: Set<String> = emptySet(),
        moodTag: String? = null,
        locationName: String? = null,
        requireAttachments: Boolean = false,
        requireLocation: Boolean = false,
        dateRange: ClosedRange<Long>? = null
    ): List<Memory> {
        val tokens = keyword.split("\\s+".toRegex()).filter { it.isNotBlank() }

        return memories.filter { memory ->
            if (tokens.isNotEmpty()) {
                val haystack = buildString {
                    append(memory.text)
                    memory.locationName?.let { append(" $it") }
                    memory.moodTag?.let { append(" $it") }
                    memory.tags.forEach { append(" $it") }
                    memory.people.forEach { append(" ${it.name}") }
                }
                if (!tokens.all { haystack.contains(it, ignoreCase = true) }) return@filter false
            }

            if (personIds.isNotEmpty()) {
                val memoryPeopleIds = memory.people.map { it.id.toString() }.toSet()
                if (!personIds.all { memoryPeopleIds.contains(it) }) return@filter false
            }

            moodTag?.let { if (memory.moodTag != it) return@filter false }
            locationName?.let { if (memory.locationName != it) return@filter false }

            if (requireAttachments && memory.attachments.isEmpty()) return@filter false
            if (requireLocation && memory.locationName.isNullOrBlank()) return@filter false

            dateRange?.let { range ->
                val time = memory.createdAt.time
                if (time !in range) return@filter false
            }

            true
        }.sortedByDescending { it.score(tokens) }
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
        }
        return score
    }
}
