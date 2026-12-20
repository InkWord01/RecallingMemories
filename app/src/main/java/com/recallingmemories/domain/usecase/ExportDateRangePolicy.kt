package com.recallingmemories.domain.usecase

import java.time.LocalDate
import java.time.ZoneOffset

enum class ExportDateRangePreset(val label: String) {
    THIS_MONTH("本月"),
    THIS_YEAR("今年")
}

/** 导出日期范围快捷预设：返回本地日历闭区间，并转换为 DatePicker 使用的 UTC 零点毫秒。 */
object ExportDateRangePolicy {

    fun rangeFor(preset: ExportDateRangePreset, today: LocalDate = LocalDate.now()): ClosedRange<LocalDate> =
        when (preset) {
            ExportDateRangePreset.THIS_MONTH -> {
                val start = today.withDayOfMonth(1)
                start..today.withDayOfMonth(today.lengthOfMonth())
            }

            ExportDateRangePreset.THIS_YEAR -> {
                LocalDate.of(today.year, 1, 1)..LocalDate.of(today.year, 12, 31)
            }
        }

    fun toUtcDatePickerMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}