package com.recallingmemories.service

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.SearchMemoriesUseCase
import javax.inject.Inject
import javax.inject.Singleton

/** 兼容旧入口：统一委托给 [SearchMemoriesUseCase]，避免两份逻辑逐渐不一致。 */
@Singleton
class MemorySearch @Inject constructor() {
    private val delegate = SearchMemoriesUseCase()

    fun filter(
        memories: List<Memory>,
        keyword: String = "",
        personIds: Set<String> = emptySet(),
        moodTag: String? = null,
        locationName: String? = null,
        requireAttachments: Boolean = false,
        dateRange: ClosedRange<Long>? = null
    ): List<Memory> = delegate(
        memories = memories,
        keyword = keyword,
        personIds = personIds,
        moodTag = moodTag,
        locationName = locationName,
        requireAttachments = requireAttachments,
        dateRange = dateRange
    )
}