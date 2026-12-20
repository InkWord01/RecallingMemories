package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class ProfileSummaryPolicyTest {

    private fun memory(date: LocalDate, favorite: Boolean = false): Memory =
        Memory(
            createdAt = Date(
                date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            ),
            isFavorite = favorite
        )

    @Test
    fun calculate_emptyMemoriesReturnsZeros() {
        assertEquals(
            ProfileMemorySummary(),
            ProfileSummaryPolicy.calculate(emptyList(), LocalDate.of(2026, 12, 20))
        )
    }

    @Test
    fun calculate_countsMonthYearFavoritesActiveDaysAndLongestStreak() {
        val today = LocalDate.of(2026, 12, 20)
        val memories = listOf(
            memory(LocalDate.of(2025, 12, 31)),
            memory(LocalDate.of(2026, 1, 1), favorite = true),
            memory(LocalDate.of(2026, 11, 30), favorite = true),
            memory(LocalDate.of(2026, 12, 19)),
            memory(LocalDate.of(2026, 12, 20)),
            memory(LocalDate.of(2026, 12, 20))
        )

        val summary = ProfileSummaryPolicy.calculate(memories, today)

        assertEquals(6, summary.totalCount)
        assertEquals(2, summary.favoriteCount)
        assertEquals(3, summary.currentMonthCount)
        assertEquals(5, summary.currentYearCount)
        assertEquals(5, summary.activeDays)
        assertEquals(2, summary.longestStreak)
    }
}