package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.SearchDatePreset
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 搜索日期预设到时间戳区间的纯计算，便于单测覆盖跨日/跨年边界。 */
object SearchDateRangePolicy {
    fun rangeFor(
        preset: SearchDatePreset,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): ClosedRange<Long>? {
        if (preset == SearchDatePreset.ALL) return null
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val startDate = when (preset) {
            SearchDatePreset.LAST_7_DAYS -> today.minusDays(6)
            SearchDatePreset.LAST_30_DAYS -> today.minusDays(29)
            SearchDatePreset.THIS_MONTH -> today.withDayOfMonth(1)
            SearchDatePreset.THIS_YEAR -> LocalDate.of(today.year, 1, 1)
            SearchDatePreset.ALL -> today
        }
        val start = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.atTime(23, 59, 59, 999_000_000)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        return start..end
    }
}
