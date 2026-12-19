package com.recallingmemories.service

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.usecase.OnThisDayUseCase
import javax.inject.Inject
import javax.inject.Singleton

/** 兼容旧入口：统一委托给 [OnThisDayUseCase]，避免匹配规则重复维护。 */
@Singleton
class OnThisDayMatcher @Inject constructor() {
    private val delegate = OnThisDayUseCase()

    fun match(
        memories: List<Memory>,
        targetDate: Long = System.currentTimeMillis()
    ): List<Memory> = delegate(memories, targetDate)
}