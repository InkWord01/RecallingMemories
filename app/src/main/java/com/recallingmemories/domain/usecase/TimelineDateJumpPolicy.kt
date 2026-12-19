package com.recallingmemories.domain.usecase

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * 时光页“按日期快速跳转”的日期换算策略。
 * Material3 DatePicker 的 selectedDateMillis 始终表示 UTC 零点，
 * 因此这里统一按 UTC 日期的年月日做转换，避免设备时区导致选中的月份偏移。
 */
object TimelineDateJumpPolicy {
    const val EARLIEST_YEAR = 1970

    fun toUtcDateMillis(year: Int, month: Int, dayOfMonth: Int = 1): Long =
        LocalDate.of(year, month, dayOfMonth)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    fun fromUtcDateMillis(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    /** 不允许选择未来日期（未来月份没有记忆且会打乱翻月边界）。 */
    fun isSelectableDate(utcMillis: Long, today: LocalDate): Boolean =
        !fromUtcDateMillis(utcMillis).isAfter(today)

    /** 选择日期后落到该日期所在年月；若误选未来日期则回退到今天。 */
    fun targetMonth(utcMillis: Long, today: LocalDate): Pair<Int, Int> {
        val picked = fromUtcDateMillis(utcMillis)
        val safe = if (picked.isAfter(today)) today else picked
        return safe.year to safe.monthValue
    }
}
