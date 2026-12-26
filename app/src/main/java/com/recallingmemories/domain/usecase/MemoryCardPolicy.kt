package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.WeatherOptions

/** 时光页记忆卡片的展示摘要：统一清洗空白、限制标签/人物数量并忽略未知天气码。 */
data class MemoryCardSummary(
    val weatherText: String? = null,
    val moodText: String? = null,
    val musicText: String? = null,
    val isFavorite: Boolean = false,
    val locationText: String? = null,
    val peopleText: String? = null,
    val visibleTags: List<String> = emptyList(),
    val attachmentLabel: String? = null
) {
    val hasMeta: Boolean
        get() = locationText != null ||
            peopleText != null ||
            musicText != null ||
            visibleTags.isNotEmpty() ||
            attachmentLabel != null
}

object MemoryCardPolicy {
    fun summarize(memory: Memory, maxTags: Int = 3, maxPeople: Int = 3): MemoryCardSummary {
        val names = memory.people
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val peopleText = if (names.isEmpty()) {
            null
        } else {
            val suffix = if (names.size > maxPeople) "等${names.size}人" else ""
            names.take(maxPeople).joinToString("、") + suffix
        }
        return MemoryCardSummary(
            weatherText = WeatherOptions.displayText(memory.weatherIcon),
            moodText = memory.moodTag?.trim()?.takeIf { it.isNotEmpty() },
            musicText = memory.music?.let { music ->
                listOf(music.title.trim(), music.artist.trim())
                    .filter { it.isNotEmpty() }
                    .joinToString(" - ")
                    .takeIf { it.isNotEmpty() }
            },
            isFavorite = memory.isFavorite,
            locationText = memory.locationName?.trim()?.takeIf { it.isNotEmpty() },
            peopleText = peopleText,
            visibleTags = memory.tags
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(maxTags),
            attachmentLabel = if (memory.attachments.isNotEmpty()) {
                "${memory.attachments.size} 个附件"
            } else {
                null
            }
        )
    }
}