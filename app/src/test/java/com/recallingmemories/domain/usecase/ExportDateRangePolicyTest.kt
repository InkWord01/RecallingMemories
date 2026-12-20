package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class ExportDateRangePolicyTest {

    @Test
    fun rangeFor_thisMonthHandlesNormalAndLeapMonths() {
        val normal = ExportDateRangePolicy.rangeFor(
            ExportDateRangePreset.THIS_MONTH,
            LocalDate.of(2026, 12, 20)
        )
        assertEquals(LocalDate.of(2026, 12, 1), normal.start)
        assertEquals(LocalDate.of(2026, 12, 31), normal.endInclusive)

        val leap = ExportDateRangePolicy.rangeFor(
            ExportDateRangePreset.THIS_MONTH,
            LocalDate.of(2024, 2, 10)
        )
        assertEquals(LocalDate.of(2024, 2, 1), leap.start)
        assertEquals(LocalDate.of(2024, 2, 29), leap.endInclusive)
    }

    @Test
    fun rangeFor_thisYearAndUtcPickerMillisRoundTrip() {
        val range = ExportDateRangePolicy.rangeFor(
            ExportDateRangePreset.THIS_YEAR,
            LocalDate.of(2026, 12, 20)
        )
        assertEquals(LocalDate.of(2026, 1, 1), range.start)
        assertEquals(LocalDate.of(2026, 12, 31), range.endInclusive)

        val startMillis = ExportDateRangePolicy.toUtcDatePickerMillis(range.start)
        val endMillis = ExportDateRangePolicy.toUtcDatePickerMillis(range.endInclusive)
        assertEquals(
            LocalDate.of(2026, 1, 1),
            Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
        )
        assertEquals(
            LocalDate.of(2026, 12, 31),
            Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
        )
        assertEquals(0, startMillis % 86_400_000L)
        assertEquals(0, endMillis % 86_400_000L)
    }
}