package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TimelineDateJumpPolicyTest {

    @Test
    fun toAndFromUtcMillis_roundTripWithoutTimeZoneShift() {
        val millis = TimelineDateJumpPolicy.toUtcDateMillis(2024, 3, 1)
        val date = TimelineDateJumpPolicy.fromUtcDateMillis(millis)
        assertEquals(LocalDate.of(2024, 3, 1), date)
        // UTC 零点在不同时区本地时间可能落在前后一天，但按 UTC 转换仍应保持原日期。
        assertEquals(1709251200000L, millis)
    }

    @Test
    fun isSelectableDate_blocksFutureAndAllowsTodayOrPast() {
        val today = LocalDate.of(2026, 12, 20)
        assertTrue(TimelineDateJumpPolicy.isSelectableDate(TimelineDateJumpPolicy.toUtcDateMillis(2020, 1, 1), today))
        assertTrue(TimelineDateJumpPolicy.isSelectableDate(TimelineDateJumpPolicy.toUtcDateMillis(2026, 12, 20), today))
        assertFalse(TimelineDateJumpPolicy.isSelectableDate(TimelineDateJumpPolicy.toUtcDateMillis(2026, 12, 21), today))
        assertFalse(TimelineDateJumpPolicy.isSelectableDate(TimelineDateJumpPolicy.toUtcDateMillis(2027, 1, 1), today))
    }

    @Test
    fun targetMonth_clampsFutureSelectionToToday() {
        val today = LocalDate.of(2026, 12, 20)
        val past = TimelineDateJumpPolicy.toUtcDateMillis(2021, 7, 15)
        assertEquals(2021 to 7, TimelineDateJumpPolicy.targetMonth(past, today))
        val future = TimelineDateJumpPolicy.toUtcDateMillis(2027, 2, 1)
        assertEquals(2026 to 12, TimelineDateJumpPolicy.targetMonth(future, today))
    }
}
