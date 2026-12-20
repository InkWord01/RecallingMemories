package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 「我的」页回忆概览数据。 */
data class ProfileMemorySummary(
    val totalCount: Int = 0,
    val favoriteCount: Int = 0,
    val currentMonthCount: Int = 0,
    val currentYearCount: Int = 0,
    val activeDays: Int = 0,
    val longestStreak: Int = 0
)

/** 计算全部记忆的累计、本月/今年、活跃天数与最长连续记录天数，供我的页概览与月报入口使用。 */
object ProfileSummaryPolicy {

    fun calculate(
        memories: List<Memory>,
        today: LocalDate = LocalDate.now()
    ): ProfileMemorySummary {
        if (memories.isEmpty()) return ProfileMemorySummary()
        val dates = memories.map { toLocalDate(it.createdAt.time) }
        return ProfileMemorySummary(
            totalCount = memories.size,
            favoriteCount = memories.count { it.isFavorite },
            currentMonthCount = dates.count {
                it.year == today.year && it.monthValue == today.monthValue
            },
            currentYearCount = dates.count { it.year == today.year },
            activeDays = dates.distinct().size,
            longestStreak = TimelineInsightsCalculator.longestStreak(dates)
        )
    }

    private fun toLocalDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
}