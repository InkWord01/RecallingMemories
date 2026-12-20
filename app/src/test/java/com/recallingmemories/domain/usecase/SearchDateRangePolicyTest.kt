package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.SearchDatePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SearchDateRangePolicyTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisOf(y: Int, m: Int, d: Int, h: Int = 12, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun allPresetReturnsNull() {
        assertNull(SearchDateRangePolicy.rangeFor(SearchDatePreset.ALL, millisOf(2026, 12, 20), zone))
    }

    @Test
    fun last7DaysCoversTodayAndPreviousSixDaysFromMidnight() {
        val now = millisOf(2026, 12, 20, 15, 30)
        val range = SearchDateRangePolicy.rangeFor(SearchDatePreset.LAST_7_DAYS, now, zone)!!
        assertEquals(millisOf(2026, 12, 14, 0, 0), range.start)
        assertEquals(millisOf(2026, 12, 20, 23, 59) + 59_999L, range.endInclusive)
    }

    @Test
    fun last30DaysCrossesMonthBoundary() {
        val now = millisOf(2026, 3, 1, 9, 0)
        val range = SearchDateRangePolicy.rangeFor(SearchDatePreset.LAST_30_DAYS, now, zone)!!
        assertEquals(millisOf(2026, 1, 31, 0, 0), range.start)
        assertTrue(range.contains(now))
    }

    @Test
    fun thisMonthStartsFirstDayAndEndsToday() {
        val now = millisOf(2026, 12, 20, 8, 15)
        val range = SearchDateRangePolicy.rangeFor(SearchDatePreset.THIS_MONTH, now, zone)!!
        assertEquals(millisOf(2026, 12, 1, 0, 0), range.start)
        assertEquals(millisOf(2026, 12, 20, 23, 59) + 59_999L, range.endInclusive)
        assertTrue(!range.contains(millisOf(2026, 11, 30, 23, 59)))

        val newYear = millisOf(2026, 1, 1, 0, 0)
        val newYearRange = SearchDateRangePolicy.rangeFor(SearchDatePreset.THIS_MONTH, newYear, zone)!!
        assertEquals(millisOf(2026, 1, 1, 0, 0), newYearRange.start)
    }

    @Test
    fun thisYearStartsJanuaryFirstAndEndsToday() {
        val now = millisOf(2026, 12, 20, 8, 15)
        val range = SearchDateRangePolicy.rangeFor(SearchDatePreset.THIS_YEAR, now, zone)!!
        assertEquals(millisOf(2026, 1, 1, 0, 0), range.start)
        assertEquals(millisOf(2026, 12, 20, 23, 59) + 59_999L, range.endInclusive)
        assertTrue(!range.contains(millisOf(2025, 12, 31, 23, 59)))
    }
}
