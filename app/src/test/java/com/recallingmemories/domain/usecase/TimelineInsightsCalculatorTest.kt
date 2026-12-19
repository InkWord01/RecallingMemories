package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.UUID

class TimelineInsightsCalculatorTest {

    private fun millis(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun memory(
        date: LocalDate,
        hour: Int = 12,
        mood: String? = null,
        id: String = UUID.randomUUID().toString()
    ) = Memory(
        id = UUID.fromString(id),
        text = "测试记忆",
        createdAt = Date(millis(date, hour)),
        moodTag = mood
    )

    @Test
    fun moodScoreMapsPresetAndLegacyTags() {
        assertEquals(85, TimelineInsightsCalculator.moodScore("💡顿悟"))
        assertEquals(28, TimelineInsightsCalculator.moodScore("🌙怅然"))
        assertEquals(90, TimelineInsightsCalculator.moodScore("愉悦"))
        assertEquals(10, TimelineInsightsCalculator.moodScore("低落"))
        assertEquals(50, TimelineInsightsCalculator.moodScore("😌 平静"))
        assertNull(TimelineInsightsCalculator.moodScore("说不上来的感觉"))
        assertNull(TimelineInsightsCalculator.moodScore(null))
    }

    @Test
    fun dayCountsAndMoodAverageGroupByDayWithinMonth() {
        val day = LocalDate.of(2026, 12, 19)
        val otherMonth = LocalDate.of(2026, 11, 19)
        val firstId = "00000000-0000-0000-0000-000000000001"
        val secondId = "00000000-0000-0000-0000-000000000002"
        val memories = listOf(
            memory(day, hour = 9, mood = "愉悦", id = firstId),
            memory(day, hour = 20, mood = "平静", id = secondId),
            memory(day.plusDays(1), hour = 10, mood = "低落"),
            memory(otherMonth, hour = 10, mood = "愉悦")
        )

        val insights = TimelineInsightsCalculator.calculate(
            memories = memories,
            year = 2026,
            month = 12,
            today = day
        )

        assertEquals(mapOf(19 to 2, 20 to 1), insights.dayCounts)
        assertEquals(2, insights.monthMood.points.size)
        val point = insights.monthMood.points.first()
        assertEquals(18, point.slot)
        assertEquals(70, point.score) // (90 + 50) / 2
        assertEquals(2, point.count)
        assertEquals(secondId, point.memoryId)
        assertEquals(31, insights.monthMood.axisCount)
        assertEquals((90 + 50 + 10) / 3, insights.monthMood.averageScore)
        assertEquals(3, insights.monthMood.totalCount)
    }

    @Test
    fun weekMoodSeriesAggregatesByWeekAndPicksLatestMemory() {
        val base = LocalDate.of(2026, 12, 1)
        val latestId = "00000000-0000-0000-0000-000000000009"
        val memories = listOf(
            memory(base, hour = 8, mood = "低落"), // 第1周
            memory(base.plusDays(2), hour = 9, mood = "愉悦"), // 第1周
            memory(base.plusDays(9), hour = 18, mood = "平静"), // 第2周
            memory(base.plusDays(10), hour = 21, mood = "激动", id = latestId) // 第2周
        )

        val series = TimelineInsightsCalculator.weekMoodSeries(memories, 2026, 12)

        assertEquals((31 + 6) / 7, series.axisCount)
        assertEquals(2, series.points.size)
        assertEquals(0, series.points[0].slot)
        assertEquals((10 + 90) / 2, series.points[0].score)
        assertEquals("第1周", series.points[0].label)
        assertEquals(1, series.points[1].slot)
        assertEquals((50 + 92) / 2, series.points[1].score)
        assertEquals(latestId, series.points[1].memoryId)
        assertEquals(2, series.points[1].count)
    }

    @Test
    fun monthWithoutMoodTagsStillHasCalendarCountsAndEmptyMoodSeries() {
        val date = LocalDate.of(2026, 12, 19)
        val insights = TimelineInsightsCalculator.calculate(
            memories = listOf(memory(date, mood = null)),
            year = 2026,
            month = 12,
            today = date
        )

        assertEquals(mapOf(19 to 1), insights.dayCounts)
        assertEquals(0, insights.monthMood.points.size)
        assertNull(insights.monthMood.averageScore)
        assertEquals(0, insights.monthMood.totalCount)
    }

    @Test
    fun currentStreakAllowsYesterdayWhenTodayNotRecordedYet() {
        val today = LocalDate.of(2026, 12, 19)
        val active = setOf(
            today.minusDays(3),
            today.minusDays(2),
            today.minusDays(1)
        )

        assertEquals(3, TimelineInsightsCalculator.currentStreak(active, today))
        assertEquals(4, TimelineInsightsCalculator.currentStreak(active + today, today))
        assertEquals(0, TimelineInsightsCalculator.currentStreak(setOf(today.minusDays(2)), today))
    }

    @Test
    fun longestStreakSpansMonthBoundary() {
        val days = listOf(
            LocalDate.of(2026, 11, 29),
            LocalDate.of(2026, 11, 30),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 3),
            LocalDate.of(2026, 12, 4),
            LocalDate.of(2026, 12, 5)
        )

        assertEquals(3, TimelineInsightsCalculator.longestStreak(days))
        assertEquals(0, TimelineInsightsCalculator.longestStreak(emptyList()))
    }

    @Test
    fun yearHeatmapCountsOnlySelectedYearAndTotals() {
        val date = LocalDate.of(2026, 12, 19)
        val memories = listOf(
            memory(date, hour = 9),
            memory(date, hour = 10),
            memory(LocalDate.of(2026, 1, 1)),
            memory(LocalDate.of(2025, 12, 31))
        )

        val insights = TimelineInsightsCalculator.calculate(
            memories = memories,
            year = 2026,
            month = 12,
            today = date
        )

        assertEquals(2, insights.yearDayCounts.size)
        assertEquals(2, insights.yearDayCounts[date.toEpochDay()])
        assertEquals(1, insights.yearDayCounts[LocalDate.of(2026, 1, 1).toEpochDay()])
        assertEquals(3, insights.yearTotal)
        assertEquals(2, insights.yearActiveDays)
    }
}